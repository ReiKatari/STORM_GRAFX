// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

namespace StormGrafx.Core.Audio;

/// <summary>
/// Per-stream filter state for the Dual-Stage Stereo Panorama DSP (E308).
/// 1:1 port of core/include/StormAudioStereoPanorama.hpp.
/// Zero heap allocations per frame.
/// </summary>
public struct StormStereoPanoramaState
{
    public const int DelayBufferSize = 64;
    public const int DelayBufferMask = DelayBufferSize - 1;

    public float LpSide;
    public float LpMid;
    public float Ap1X;
    public float Ap1Y;
    public float Ap2X;
    public float Ap2Y;
    public float[]? DelayBuf;
    public uint DelayPos;
    public float SampleRateHz;
    public bool Initialized;

    public void EnsureBuffer()
    {
        if (DelayBuf == null || DelayBuf.Length != DelayBufferSize)
        {
            DelayBuf = new float[DelayBufferSize];
        }
        if (SampleRateHz <= 8000f || SampleRateHz > 384000f)
        {
            SampleRateHz = 48000f;
        }
    }

    public void Reset()
    {
        LpSide = 0f;
        LpMid = 0f;
        Ap1X = 0f;
        Ap1Y = 0f;
        Ap2X = 0f;
        Ap2Y = 0f;
        if (DelayBuf != null)
        {
            Array.Clear(DelayBuf, 0, DelayBuf.Length);
        }
        DelayPos = 0;
        Initialized = false;
    }

    public void SetSampleRate(float srHz)
    {
        float clamped = (srHz > 8000f && srHz <= 384000f) ? srHz : 48000f;
        if (MathF.Abs(clamped - SampleRateHz) > 1f)
        {
            SampleRateHz = clamped;
            Reset();
        }
    }
}

/// <summary>
/// Dual-Stage Stereo Panorama DSP (E308):
/// - level 0: bit-exact passthrough
/// - level 1..12: Stage 1 M/S widener (1.14x..2.68x) with ~140 Hz mono-bass anchor
///              + Stage 2 mono-compatible pseudo-stereo decorrelator (HP &gt;220 Hz, 12-sample delay @48kHz,
///                2-stage all-pass 0.62/-0.51, +x/-x side injection)
///              + soft-knee tanh limiter above 0.85 (-1.4 dBFS).
/// </summary>
public static class StormStereoPanoramaDsp
{
    public static float Width(int level0To12)
        => level0To12 <= 0 ? 1.0f : 1.0f + Math.Min(level0To12, 12) * 0.14f;

    public static float PseudoGain(int level0To12)
        => level0To12 <= 0 ? 0.0f : Math.Min(level0To12, 12) * 0.045f;

    private static float SoftSaturate(float x)
    {
        float absX = MathF.Abs(x);
        if (absX <= 0.85f) return x;
        float sign = x < 0f ? -1f : 1f;
        float excess = (absX - 0.85f) / 0.15f;
        float compressed = 0.85f + 0.15f * MathF.Tanh(excess);
        return sign * MathF.Min(compressed, 0.9999f);
    }

    private static short FloatToS16(float x)
    {
        float clamped = Math.Clamp(x, -1f, 1f);
        int rounded = (int)MathF.Round(clamped * 32767f);
        if (rounded > 32767) return 32767;
        if (rounded < -32767) return -32767;
        return (short)rounded;
    }

    private static int DelaySamples(float sampleRateHz)
    {
        int rounded = (int)MathF.Round(12f * (sampleRateHz / 48000f));
        return Math.Clamp(rounded, 4, StormStereoPanoramaState.DelayBufferSize - 4);
    }

    public static void ApplyInPlaceS16(
        Span<short> interleavedLr,
        int frameCount,
        int level0To12,
        ref StormStereoPanoramaState state,
        float sampleRateHz = 48000f,
        bool monoBassAnchor = true)
    {
        if (frameCount <= 0 || level0To12 <= 0 || interleavedLr.Length < frameCount * 2)
        {
            return;
        }

        state.EnsureBuffer();
        state.SetSampleRate(sampleRateHz);
        float safeSr = state.SampleRateHz;
        float[] delayBuf = state.DelayBuf!;

        int clamped = Math.Min(level0To12, 12);
        float width = Width(clamped);
        float pseudoGain = PseudoGain(clamped);
        float alphaBass = 1f - MathF.Exp(-6.2831853f * 140f / safeSr);
        float alphaMidHp = 1f - MathF.Exp(-6.2831853f * 220f / safeSr);
        float bassSideScale = 1f - 0.30f * (clamped / 12f);
        int delaySamples = DelaySamples(safeSr);

        if (!state.Initialized)
        {
            float l0 = interleavedLr[0] / 32768f;
            float r0 = interleavedLr[1] / 32768f;
            state.LpSide = 0.5f * (l0 - r0);
            state.LpMid = 0.5f * (l0 + r0);
            state.Initialized = true;
        }

        const float kAp1 = 0.62f;
        const float kAp2 = -0.51f;

        for (int i = 0; i < frameCount; i++)
        {
            int idx = i * 2;
            float l = interleavedLr[idx] / 32768f;
            float r = interleavedLr[idx + 1] / 32768f;

            float mid = 0.5f * (l + r);
            float side = 0.5f * (l - r);

            // Stage 1: M/S widener with ~140 Hz mono-bass anchor
            float widenedSide;
            if (monoBassAnchor)
            {
                state.LpSide += alphaBass * (side - state.LpSide);
                float highSide = side - state.LpSide;
                widenedSide = state.LpSide * bassSideScale + highSide * width;
            }
            else
            {
                widenedSide = side * width;
            }

            // Stage 2: mono-compatible pseudo-stereo decorrelator (HP >220 Hz + delay + 2-stage all-pass)
            state.LpMid += alphaMidHp * (mid - state.LpMid);
            float midHigh = mid - state.LpMid;

            uint wpos = state.DelayPos;
            uint rpos = (wpos + (uint)StormStereoPanoramaState.DelayBufferSize - (uint)delaySamples) & (uint)StormStereoPanoramaState.DelayBufferMask;
            float delayed = delayBuf[rpos];
            delayBuf[wpos] = midHigh;
            state.DelayPos = (wpos + 1u) & (uint)StormStereoPanoramaState.DelayBufferMask;

            float ap1Out = -kAp1 * delayed + state.Ap1X + kAp1 * state.Ap1Y;
            state.Ap1X = delayed;
            state.Ap1Y = ap1Out;

            float ap2Out = -kAp2 * ap1Out + state.Ap2X + kAp2 * state.Ap2Y;
            state.Ap2X = ap1Out;
            state.Ap2Y = ap2Out;

            float totalSide = widenedSide + ap2Out * pseudoGain;
            interleavedLr[idx] = FloatToS16(SoftSaturate(mid + totalSide));
            interleavedLr[idx + 1] = FloatToS16(SoftSaturate(mid - totalSide));
        }
    }
}
