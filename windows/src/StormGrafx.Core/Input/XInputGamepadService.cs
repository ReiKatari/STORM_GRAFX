// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Runtime.InteropServices;
using StormGrafx.Core.Native;

namespace StormGrafx.Core.Input;

public readonly record struct XInputRawState(
    bool Connected,
    ushort Buttons,
    float LeftTrigger,
    float RightTrigger,
    float Lx,
    float Ly,
    float Rx,
    float Ry
);

/// <summary>
/// NativeAOT-compatible XInput gamepad reader and force-feedback driver mapping Xbox / XInput
/// controller 0 to STORM GRAFX button masks and cartridge rumble motors.
/// </summary>
public sealed unsafe class XInputGamepadService
{
    private const int Deadzone = 8000;

    private const ushort XINPUT_GAMEPAD_DPAD_UP = 0x0001;
    private const ushort XINPUT_GAMEPAD_DPAD_DOWN = 0x0002;
    private const ushort XINPUT_GAMEPAD_DPAD_LEFT = 0x0004;
    private const ushort XINPUT_GAMEPAD_DPAD_RIGHT = 0x0008;
    private const ushort XINPUT_GAMEPAD_START = 0x0010;
    private const ushort XINPUT_GAMEPAD_BACK = 0x0020;
    private const ushort XINPUT_GAMEPAD_LEFT_THUMB = 0x0040;
    private const ushort XINPUT_GAMEPAD_RIGHT_THUMB = 0x0080;
    private const ushort XINPUT_GAMEPAD_LEFT_SHOULDER = 0x0100;
    private const ushort XINPUT_GAMEPAD_RIGHT_SHOULDER = 0x0200;
    private const ushort XINPUT_GAMEPAD_A = 0x1000;
    private const ushort XINPUT_GAMEPAD_B = 0x2000;
    private const ushort XINPUT_GAMEPAD_X = 0x4000;
    private const ushort XINPUT_GAMEPAD_Y = 0x8000;

    [StructLayout(LayoutKind.Sequential)]
    private struct XINPUT_GAMEPAD
    {
        public ushort wButtons;
        public byte bLeftTrigger;
        public byte bRightTrigger;
        public short sThumbLX;
        public short sThumbLY;
        public short sThumbRX;
        public short sThumbRY;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct XINPUT_STATE
    {
        public uint dwPacketNumber;
        public XINPUT_GAMEPAD Gamepad;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct XINPUT_VIBRATION
    {
        public ushort wLeftMotorSpeed;
        public ushort wRightMotorSpeed;
    }

    private readonly delegate* unmanaged[Stdcall]<uint, XINPUT_STATE*, uint> _xInputGetState;
    private readonly delegate* unmanaged[Stdcall]<uint, XINPUT_VIBRATION*, uint> _xInputSetState;
    private ushort _lastMotor0;
    private ushort _lastMotor1;

    public bool IsSupported => _xInputGetState != null;
    public bool IsConnected { get; private set; }
    public bool IsPlayer2Connected { get; private set; }

    public bool IsPlayerConnected(uint userIndex)
    {
        if (_xInputGetState == null)
        {
            if (userIndex == 0) IsConnected = false;
            else if (userIndex == 1) IsPlayer2Connected = false;
            return false;
        }

        XINPUT_STATE state = default;
        bool ok = _xInputGetState(userIndex, &state) == 0;
        if (userIndex == 0) IsConnected = ok;
        else if (userIndex == 1) IsPlayer2Connected = ok;
        return ok;
    }

    public XInputGamepadService()
    {
        if (!OperatingSystem.IsWindows()) return;

        nint lib = nint.Zero;
        if (!NativeLibrary.TryLoad("xinput1_4.dll", out lib) &&
            !NativeLibrary.TryLoad("xinput9_1_0.dll", out lib) &&
            !NativeLibrary.TryLoad("xinput1_3.dll", out lib))
        {
            return;
        }

        if (NativeLibrary.TryGetExport(lib, "XInputGetState", out nint getProc))
        {
            _xInputGetState = (delegate* unmanaged[Stdcall]<uint, XINPUT_STATE*, uint>)getProc;
        }

        if (NativeLibrary.TryGetExport(lib, "XInputSetState", out nint setProc))
        {
            _xInputSetState = (delegate* unmanaged[Stdcall]<uint, XINPUT_VIBRATION*, uint>)setProc;
        }
    }

    /// <summary>
    /// Reads XInput player 0 state and returns active-high STORM_KEY_* button bits.
    /// </summary>
    public uint PollButtonMask(out float thumbX, out float thumbY)
    {
        thumbX = 0f;
        thumbY = 0f;
        if (_xInputGetState == null)
        {
            IsConnected = false;
            return 0;
        }

        XINPUT_STATE state = default;
        if (_xInputGetState(0, &state) != 0)
        {
            IsConnected = false;
            return 0;
        }

        IsConnected = true;
        thumbX = Math.Clamp(state.Gamepad.sThumbLX / 32767f, -1f, 1f);
        thumbY = Math.Clamp(state.Gamepad.sThumbLY / 32767f, -1f, 1f);
        return BuildButtonMask(in state.Gamepad);
    }

    /// <summary>
    /// Reads full XInput player 0 digital mask, deadzone-scaled left/right analog sticks, and R3 press state.
    /// </summary>
    public bool PollRawState(out XInputRawState snapshot)
    {
        if (_xInputGetState == null)
        {
            IsConnected = false;
            snapshot = default;
            return false;
        }
        XINPUT_STATE state = default;
        if (_xInputGetState(0, &state) != 0)
        {
            IsConnected = false;
            snapshot = default;
            return false;
        }
        IsConnected = true;
        snapshot = ToRawState(in state.Gamepad);
        return true;
    }

    private static XInputRawState ToRawState(in XINPUT_GAMEPAD gp) => new(
        Connected: true,
        Buttons: gp.wButtons,
        LeftTrigger: gp.bLeftTrigger / 255f,
        RightTrigger: gp.bRightTrigger / 255f,
        Lx: Math.Clamp(gp.sThumbLX / 32767f, -1f, 1f),
        Ly: Math.Clamp(gp.sThumbLY / 32767f, -1f, 1f),
        Rx: Math.Clamp(gp.sThumbRX / 32767f, -1f, 1f),
        Ry: Math.Clamp(gp.sThumbRY / 32767f, -1f, 1f)
    );

    public uint PollGamepadState(out float lx, out float ly, out float rx, out float ry, out bool r3Pressed, int deadzonePercent = 20)
        => PollGamepadState(out _, out lx, out ly, out rx, out ry, out r3Pressed, deadzonePercent, null);

    public uint PollGamepadState(
        out XInputRawState rawState,
        out float lx,
        out float ly,
        out float rx,
        out float ry,
        out bool r3Pressed,
        int deadzonePercent = 20,
        IReadOnlySet<string>? suppressedTokens = null)
        => PollPlayerGamepadState(0, out rawState, out lx, out ly, out rx, out ry, out r3Pressed, deadzonePercent, suppressedTokens);

    public uint PollPlayerGamepadState(
        uint userIndex,
        out XInputRawState rawState,
        out float lx,
        out float ly,
        out float rx,
        out float ry,
        out bool r3Pressed,
        int deadzonePercent = 20,
        IReadOnlySet<string>? suppressedTokens = null,
        IReadOnlyDictionary<string, string>? padButtonBindings = null)
    {
        lx = 0f;
        ly = 0f;
        rx = 0f;
        ry = 0f;
        r3Pressed = false;
        rawState = default;

        if (_xInputGetState == null)
        {
            if (userIndex == 0) IsConnected = false;
            else if (userIndex == 1) IsPlayer2Connected = false;
            return 0;
        }

        XINPUT_STATE state = default;
        if (_xInputGetState(userIndex, &state) != 0)
        {
            if (userIndex == 0) IsConnected = false;
            else if (userIndex == 1) IsPlayer2Connected = false;
            return 0;
        }

        if (userIndex == 0) IsConnected = true;
        else if (userIndex == 1) IsPlayer2Connected = true;
        rawState = ToRawState(in state.Gamepad);
        float dz = Math.Clamp(deadzonePercent, 5, 50) / 100f;
        ApplyRadialAxialDeadzone(state.Gamepad.sThumbLX, state.Gamepad.sThumbLY, dz, out lx, out ly);
        ApplyRadialAxialDeadzone(state.Gamepad.sThumbRX, state.Gamepad.sThumbRY, dz, out rx, out ry);
        r3Pressed = (state.Gamepad.wButtons & XINPUT_GAMEPAD_RIGHT_THUMB) != 0;
        return BuildButtonMask(in state.Gamepad, in rawState, dz, suppressedTokens, padButtonBindings);
    }

    public static readonly string[] AllTokens =
    [
        "A", "B", "X", "Y",
        "LB", "RB", "L3", "R3",
        "BACK", "START",
        "DPAD_UP", "DPAD_DOWN", "DPAD_LEFT", "DPAD_RIGHT",
        "LT", "RT",
        "LS_LEFT", "LS_RIGHT", "LS_UP", "LS_DOWN",
        "RS_LEFT", "RS_RIGHT", "RS_UP", "RS_DOWN",
    ];

    public static bool IsTokenActive(in XInputRawState state, string? token, float axisThreshold = 0.45f)
    {
        if (!state.Connected || string.IsNullOrWhiteSpace(token)) return false;
        return token.Trim().ToUpperInvariant() switch
        {
            "A" => (state.Buttons & XINPUT_GAMEPAD_A) != 0,
            "B" => (state.Buttons & XINPUT_GAMEPAD_B) != 0,
            "X" => (state.Buttons & XINPUT_GAMEPAD_X) != 0,
            "Y" => (state.Buttons & XINPUT_GAMEPAD_Y) != 0,
            "LB" => (state.Buttons & XINPUT_GAMEPAD_LEFT_SHOULDER) != 0,
            "RB" => (state.Buttons & XINPUT_GAMEPAD_RIGHT_SHOULDER) != 0,
            "L3" => (state.Buttons & XINPUT_GAMEPAD_LEFT_THUMB) != 0,
            "R3" => (state.Buttons & XINPUT_GAMEPAD_RIGHT_THUMB) != 0,
            "BACK" => (state.Buttons & XINPUT_GAMEPAD_BACK) != 0,
            "START" => (state.Buttons & XINPUT_GAMEPAD_START) != 0,
            "DPAD_UP" => (state.Buttons & XINPUT_GAMEPAD_DPAD_UP) != 0,
            "DPAD_DOWN" => (state.Buttons & XINPUT_GAMEPAD_DPAD_DOWN) != 0,
            "DPAD_LEFT" => (state.Buttons & XINPUT_GAMEPAD_DPAD_LEFT) != 0,
            "DPAD_RIGHT" => (state.Buttons & XINPUT_GAMEPAD_DPAD_RIGHT) != 0,
            "LT" => state.LeftTrigger >= axisThreshold,
            "RT" => state.RightTrigger >= axisThreshold,
            "LS_LEFT" => state.Lx <= -axisThreshold,
            "LS_RIGHT" => state.Lx >= axisThreshold,
            "LS_UP" => state.Ly >= axisThreshold,
            "LS_DOWN" => state.Ly <= -axisThreshold,
            "RS_LEFT" => state.Rx <= -axisThreshold,
            "RS_RIGHT" => state.Rx >= axisThreshold,
            "RS_UP" => state.Ry >= axisThreshold,
            "RS_DOWN" => state.Ry <= -axisThreshold,
            _ => false,
        };
    }

    public static string? DetectTriggeredToken(in XInputRawState current, in XInputRawState previous)
    {
        if (!current.Connected) return null;
        foreach (string tok in AllTokens)
        {
            bool isAxis = tok is "LT" or "RT" or "LS_LEFT" or "LS_RIGHT" or "LS_UP" or "LS_DOWN" or "RS_LEFT" or "RS_RIGHT" or "RS_UP" or "RS_DOWN";
            float pressThresh = isAxis ? 0.50f : 0.45f;
            bool nowDown = IsTokenActive(in current, tok, pressThresh);
            bool prevDown = IsTokenActive(in previous, tok, 0.30f);
            if (nowDown && !prevDown) return tok;
        }
        return null;
    }

    public static string FormatTokenLabel(string? token)
    {
        if (string.IsNullOrWhiteSpace(token)) return "-";
        return token.Trim().ToUpperInvariant() switch
        {
            "RS_RIGHT" => "RS ->",
            "RS_LEFT" => "RS <-",
            "RS_UP" => "RS Up",
            "RS_DOWN" => "RS Down",
            "LS_RIGHT" => "LS ->",
            "LS_LEFT" => "LS <-",
            "LS_UP" => "LS Up",
            "LS_DOWN" => "LS Down",
            "DPAD_UP" => "D-Pad Up",
            "DPAD_DOWN" => "D-Pad Down",
            "DPAD_LEFT" => "D-Pad <-",
            "DPAD_RIGHT" => "D-Pad ->",
            "BACK" => "Back",
            "START" => "Start",
            _ => token.Trim().ToUpperInvariant(),
        };
    }


    private static void ApplyRadialAxialDeadzone(short rawX, short rawY, float deadzone01, out float outX, out float outY)
    {
        float nx = Math.Clamp(rawX / 32767f, -1f, 1f);
        float ny = Math.Clamp(rawY / 32767f, -1f, 1f);
        float mag = MathF.Sqrt(nx * nx + ny * ny);
        if (mag <= deadzone01 || mag < 1e-5f)
        {
            outX = 0f;
            outY = 0f;
            return;
        }

        float scaledMag = Math.Clamp((mag - deadzone01) / Math.Max(0.001f, 1f - deadzone01), 0f, 1f);
        float scale = scaledMag / mag;
        float ax = Math.Clamp(nx * scale, -1f, 1f);
        float ay = Math.Clamp(ny * scale, -1f, 1f);

        float axialSnap = deadzone01 * 0.18f;
        outX = MathF.Abs(ax) < axialSnap ? 0f : ax;
        outY = MathF.Abs(ay) < axialSnap ? 0f : ay;
    }

    private static uint BuildButtonMask(
        in XINPUT_GAMEPAD gp,
        in XInputRawState rawState,
        float deadzone01,
        IReadOnlySet<string>? suppressedTokens,
        IReadOnlyDictionary<string, string>? padButtonBindings)
    {
        bool Sup(string tok) => suppressedTokens != null && suppressedTokens.Contains(tok);
        uint mask = 0;

        if (padButtonBindings == null || padButtonBindings.Count == 0)
        {
            return BuildDefaultButtonMask(in gp, deadzone01, suppressedTokens);
        }

        var rs = rawState;
        void ApplyBinding(string actionKey, StormKeyMask keyBit)
        {
            if (!padButtonBindings.TryGetValue(actionKey, out string? tok) || string.IsNullOrWhiteSpace(tok))
                return;
            string t = tok.Trim().ToUpperInvariant();
            if (Sup(t)) return;
            float thresh = Math.Clamp(deadzone01, 0.05f, 0.50f);
            if (IsTokenActive(in rs, t, Math.Max(0.35f, thresh)))
            {
                mask |= (uint)keyBit;
            }
        }

        ApplyBinding("Up", StormKeyMask.Up);
        ApplyBinding("Down", StormKeyMask.Down);
        ApplyBinding("Left", StormKeyMask.Left);
        ApplyBinding("Right", StormKeyMask.Right);
        ApplyBinding("ButtonI", StormKeyMask.ButtonI);
        ApplyBinding("ButtonII", StormKeyMask.ButtonII);
        ApplyBinding("ButtonIII", StormKeyMask.ButtonIII);
        ApplyBinding("ButtonIV", StormKeyMask.ButtonIV);
        ApplyBinding("ButtonV", StormKeyMask.ButtonV);
        ApplyBinding("ButtonVI", StormKeyMask.ButtonVI);
        ApplyBinding("Run", StormKeyMask.Run);
        ApplyBinding("Select", StormKeyMask.Select);

        // Always allow left analog stick to mirror D-Pad with player deadzone unless suppressed
        short stickDz = (short)Math.Clamp(deadzone01 * 32767f, 1600f, 20000f);
        if (gp.sThumbLX > stickDz && !Sup("LS_RIGHT")) mask |= (uint)StormKeyMask.Right;
        if (gp.sThumbLX < -stickDz && !Sup("LS_LEFT")) mask |= (uint)StormKeyMask.Left;
        if (gp.sThumbLY > stickDz && !Sup("LS_UP")) mask |= (uint)StormKeyMask.Up;
        if (gp.sThumbLY < -stickDz && !Sup("LS_DOWN")) mask |= (uint)StormKeyMask.Down;

        return mask;
    }

    private static uint BuildDefaultButtonMask(
        in XINPUT_GAMEPAD gp,
        float deadzone01,
        IReadOnlySet<string>? suppressedTokens = null)
    {
        bool Sup(string tok) => suppressedTokens != null && suppressedTokens.Contains(tok);
        ushort b = gp.wButtons;
        uint mask = 0;

        // NEC 6-button Avenue Pad / FX-PAD layout: B -> I, A -> II, X -> III, Y -> IV, LB/LT -> V, RB/RT -> VI
        if ((b & XINPUT_GAMEPAD_B) != 0 && !Sup("B")) mask |= (uint)StormKeyMask.ButtonI;
        if ((b & XINPUT_GAMEPAD_A) != 0 && !Sup("A")) mask |= (uint)StormKeyMask.ButtonII;
        if ((b & XINPUT_GAMEPAD_X) != 0 && !Sup("X")) mask |= (uint)StormKeyMask.ButtonIII;
        if ((b & XINPUT_GAMEPAD_Y) != 0 && !Sup("Y")) mask |= (uint)StormKeyMask.ButtonIV;
        if (((b & XINPUT_GAMEPAD_LEFT_SHOULDER) != 0 && !Sup("LB")) || (gp.bLeftTrigger > 80 && !Sup("LT"))) mask |= (uint)StormKeyMask.ButtonV;
        if (((b & XINPUT_GAMEPAD_RIGHT_SHOULDER) != 0 && !Sup("RB")) || (gp.bRightTrigger > 80 && !Sup("RT"))) mask |= (uint)StormKeyMask.ButtonVI;
        if ((b & XINPUT_GAMEPAD_BACK) != 0 && !Sup("BACK")) mask |= (uint)StormKeyMask.Select;
        if ((b & XINPUT_GAMEPAD_START) != 0 && !Sup("START")) mask |= (uint)StormKeyMask.Run;

        short stickDz = (short)Math.Clamp(deadzone01 * 32767f, 1600f, 20000f);
        if (((b & XINPUT_GAMEPAD_DPAD_RIGHT) != 0 && !Sup("DPAD_RIGHT")) || (gp.sThumbLX > stickDz && !Sup("LS_RIGHT"))) mask |= (uint)StormKeyMask.Right;
        if (((b & XINPUT_GAMEPAD_DPAD_LEFT) != 0 && !Sup("DPAD_LEFT")) || (gp.sThumbLX < -stickDz && !Sup("LS_LEFT"))) mask |= (uint)StormKeyMask.Left;
        if (((b & XINPUT_GAMEPAD_DPAD_UP) != 0 && !Sup("DPAD_UP")) || (gp.sThumbLY > stickDz && !Sup("LS_UP"))) mask |= (uint)StormKeyMask.Up;
        if (((b & XINPUT_GAMEPAD_DPAD_DOWN) != 0 && !Sup("DPAD_DOWN")) || (gp.sThumbLY < -stickDz && !Sup("LS_DOWN"))) mask |= (uint)StormKeyMask.Down;

        return mask;
    }

    private static uint BuildButtonMask(in XINPUT_GAMEPAD gp, IReadOnlySet<string>? suppressedTokens = null)
        => BuildDefaultButtonMask(in gp, Deadzone / 32767f, suppressedTokens);

    public void SetRumble(float intensity0To1, uint userIndex = 0)
    {
        if (_xInputSetState == null) return;
        ushort motor = (ushort)Math.Clamp((int)(Math.Clamp(intensity0To1, 0f, 1f) * 65535f), 0, 65535);
        if (userIndex == 0 && motor == _lastMotor0) return;
        if (userIndex == 1 && motor == _lastMotor1) return;
        if (userIndex == 0) _lastMotor0 = motor;
        else if (userIndex == 1) _lastMotor1 = motor;

        var vib = new XINPUT_VIBRATION
        {
            wLeftMotorSpeed = motor,
            wRightMotorSpeed = (ushort)(motor * 3 / 4)
        };
        _xInputSetState(userIndex, &vib);
    }

    public void StopRumble()
    {
        SetRumble(0f, 0);
        SetRumble(0f, 1);
    }
}
