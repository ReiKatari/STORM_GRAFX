// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

namespace StormGrafx.Core.Audio;

/// <summary>
/// Per-stream filter state for the aggressive clip-free Dual-Stage Stereo Panorama DSP (E319).
/// 1:1 port of core/include/StormAudioStereoPanorama.hpp.
/// Zero heap allocations per frame.
/// </summary>
public struct StormStereoPanoramaState
{
    public const int DelayBufferSize = 512;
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
    public float CachedSrHz;
    public float CachedAlphaBass;
    public float CachedAlphaMidHp;
    public int CachedDelaySamples;
    public int CachedDelayLongSamples;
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
        EnsureCoefficients(SampleRateHz);
    }

    public void EnsureCoefficients(float safeSr)
    {
        if (CachedSrHz <= 0f || MathF.Abs(safeSr - CachedSrHz) > 1f)
        {
            CachedSrHz = safeSr;
            CachedAlphaBass = 1f - MathF.Exp(-6.2831853f * 125f / safeSr);
            CachedAlphaMidHp = 1f - MathF.Exp(-6.2831853f * 150f / safeSr);
            int shortD = (int)MathF.Round(86f * safeSr / 48000f);
            int longD = (int)MathF.Round(211f * safeSr / 48000f);
            CachedDelaySamples = Math.Clamp(shortD, 8, 220);
            CachedDelayLongSamples = Math.Clamp(longD, 16, 480);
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
/// Dual-Stage Stereo Panorama DSP (E319):
/// - level 0: bit-exact passthrough
/// - level 1..12: concave perceptual curve (pow(t, 0.68)), Stage 1 M/S widener (1.52x..3.80x)
///   with ~125 Hz mono-bass anchor, Stage 2 dual-tap Haas decorrelator (HP &gt;150 Hz, 86/211 sample
///   delays @48kHz, 2-stage all-pass 0.65/-0.54, anti-phase long tap), soft-knee limiter above 0.85.
/// </summary>
public static class StormStereoPanoramaDsp
{
    private static float PerceptualCurve(int level0To12)
        => level0To12 <= 0 ? 0f : MathF.Pow(Math.Min(level0To12, 12) / 12f, 0.68f);

    public static float Width(int level0To12)
        => level0To12 <= 0 ? 1.0f : 1.0f + 2.80f * PerceptualCurve(level0To12);

    public static float PseudoGain(int level0To12)
        => level0To12 <= 0 ? 0.0f : 0.96f * PerceptualCurve(level0To12);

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
        state.EnsureCoefficients(safeSr);
        float[] delayBuf = state.DelayBuf!;

        int clamped = Math.Min(level0To12, 12);
        float e = PerceptualCurve(clamped);
        float width = 1.0f + 2.80f * e;
        float pseudoGain = 0.96f * e;
        float midScale = 1.0f - 0.08f * e;
        float bassSideScale = 1.0f - 0.45f * e;
        float alphaBass = state.CachedAlphaBass;
        float alphaMidHp = state.CachedAlphaMidHp;
        int delayShort = state.CachedDelaySamples;
        int delayLong = state.CachedDelayLongSamples;

        if (!state.Initialized)
        {
            float l0 = interleavedLr[0] / 32768f;
            float r0 = interleavedLr[1] / 32768f;
            state.LpSide = 0.5f * (l0 - r0);
            state.LpMid = 0.5f * (l0 + r0);
            state.Initialized = true;
        }

        const float kAp1 = 0.65f;
        const float kAp2 = -0.54f;
        const uint bufSz = (uint)StormStereoPanoramaState.DelayBufferSize;
        const uint mask = (uint)StormStereoPanoramaState.DelayBufferMask;

        for (int i = 0; i < frameCount; i++)
        {
            int idx = i * 2;
            float l = interleavedLr[idx] / 32768f;
            float r = interleavedLr[idx + 1] / 32768f;

            float mid = 0.5f * (l + r);
            float side = 0.5f * (l - r);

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

            state.LpMid += alphaMidHp * (mid - state.LpMid);
            float midHigh = mid - state.LpMid;

            uint wpos = state.DelayPos;
            uint rposShort = (wpos + bufSz - (uint)delayShort) & mask;
            uint rposLong = (wpos + bufSz - (uint)delayLong) & mask;
            float delayedShort = delayBuf[rposShort];
            float delayedLong = delayBuf[rposLong];
            delayBuf[wpos] = midHigh;
            state.DelayPos = (wpos + 1u) & mask;

            float ap1Out = -kAp1 * delayedShort + state.Ap1X + kAp1 * state.Ap1Y;
            state.Ap1X = delayedShort;
            state.Ap1Y = ap1Out;

            float ap2Out = -kAp2 * ap1Out + state.Ap2X + kAp2 * state.Ap2Y;
            state.Ap2X = ap1Out;
            state.Ap2Y = ap2Out;

            float decorr = 0.72f * ap2Out - 0.42f * delayedLong;
            float midOut = mid * midScale;
            float totalSide = widenedSide + decorr * pseudoGain;
            interleavedLr[idx] = FloatToS16(SoftSaturate(midOut + totalSide));
            interleavedLr[idx + 1] = FloatToS16(SoftSaturate(midOut - totalSide));
        }
    }
}
