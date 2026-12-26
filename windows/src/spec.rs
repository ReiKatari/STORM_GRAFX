// Generated per emulator by the STORM Rust migration generator.
// Do not put secrets or personal tokens in this file.

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
#[allow(dead_code)]
pub enum AbiKind {
    Standard,
    Saturn,
    Spectrum,
    Windos,
    StormDs,
    Libretro3ds,
}

#[derive(Debug, Clone, Copy)]
#[allow(dead_code)]
pub struct EmulatorSpec {
    pub abi_kind: AbiKind,
    pub app_name: &'static str,
    pub slug: &'static str,
    pub gh_repo: &'static str,
    pub sgw_slug: &'static str,
    pub dll_name: &'static str,
    pub companion_dlls: &'static [&'static str],
    pub symbol_prefix: &'static str,
    pub platforms: &'static [&'static str],
    pub sgw_platform_ids: &'static [u32],
    pub libretro_systems: &'static [&'static str],
    pub rom_extensions: &'static [&'static str],
    pub has_dual_screen: bool,
    pub has_touch: bool,
    pub has_lightgun: bool,
    pub has_mic: bool,
    pub has_nfc: bool,
    pub has_disc_swap: bool,
    pub has_rumble: bool,
    pub has_vmu: bool,
    pub has_keyboard: bool,
    pub has_12key: bool,
    pub has_turbo: bool,
    pub has_lid_close: bool,
    pub default_aspect: &'static str,
    pub buttons_spec_json: &'static str,
}

pub const APP_NAME: &str = "STORM GRAFX";
pub const SLUG: &str = "GRAFX";
pub const GH_REPO: &str = "STORM_GRAFX";
pub const SGW_SLUG: &str = "STORM_GRAFX";

pub const SPEC: EmulatorSpec = EmulatorSpec {
    abi_kind: AbiKind::Standard,
    app_name: "STORM GRAFX",
    slug: "GRAFX",
    gh_repo: "STORM_GRAFX",
    sgw_slug: "STORM_GRAFX",
    dll_name: "storm_grafx_core.dll",
    companion_dlls: &["storm_engine_pce.dll", "storm_engine_pcfx.dll", "storm_engine_np2.dll", "storm_engine_q88.dll"],
    symbol_prefix: "storm_grafx",
    platforms: &["PC Engine", "TurboGrafx-16", "SuperGrafx", "PC Engine CD", "PC-FX", "PC-88", "PC-98", "PC-6001"],
    sgw_platform_ids: &[170, 648, 171, 172, 177, 173, 746, 174, 175, 176, 745],
    libretro_systems: &["NEC_-_PC_Engine_-_TurboGrafx_16", "NEC_-_PC_Engine_CD_-_TurboGrafx-CD", "NEC_-_PC_Engine_SuperGrafx", "NEC_-_PC-FX", "NEC_-_PC-88", "NEC_-_PC-98"],
    rom_extensions: &["pce", "sgx", "cue", "chd", "m3u", "iso", "d88", "t88", "hdi", "fdi", "nfd", "zip", "7z"],
    has_dual_screen: false,
    has_touch: false,
    has_lightgun: false,
    has_mic: false,
    has_nfc: false,
    has_disc_swap: true,
    has_rumble: false,
    has_vmu: false,
    has_keyboard: true,
    has_12key: false,
    has_turbo: true,
    has_lid_close: false,
    default_aspect: "4:3",
    buttons_spec_json: r#"{"short_name": "GRAFX", "buttons": ["UP", "DOWN", "LEFT", "RIGHT", "SELECT", "START", "A", "B", "X", "Y", "L", "R"], "has_turbo": true, "has_keypad": false, "has_dual_screen": false, "has_vmu": false}"#,
};
