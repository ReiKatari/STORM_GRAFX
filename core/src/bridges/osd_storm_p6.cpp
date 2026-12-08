#include "osd.h"
#include "common.h"
#include "vsurface.h"
#include "p6vxcommon.h"

#include <algorithm>
#include <cctype>
#include <chrono>
#include <cstdio>
#include <cstring>
#include <filesystem>
#include <mutex>
#include <queue>
#include <vector>

#ifdef _WIN32
  #ifndef WIN32_LEAN_AND_MEAN
  #define WIN32_LEAN_AND_MEAN
  #endif
  #include <windows.h>
#endif

namespace fs = std::filesystem;

/* Shared headless output state consumed by storm_pc6001_bridge.cpp */
namespace storm_p6_osd {
    P6VPATH g_config_path;
    std::mutex g_mutex;
    std::vector<uint32_t> g_framebuffer;
    int g_fb_width = 320;
    int g_fb_height = 240;
    std::vector<int16_t> g_audio_samples;
    std::queue<Event> g_events;
    auto g_start_tp = std::chrono::steady_clock::now();
}

struct StormP6Window {
    int width = 320;
    int height = 240;
};

void TiltScreen(TiltDirection) {}
void UpdateTilt() {}
void HandleQuitSignal() {}

bool OSD_Init() { return true; }
bool OSD_Init_Sub() { return true; }
void OSD_Quit() {}
void OSD_Quit_Sub() {}
bool OSD_IsWorking() { return false; }

PCKEYsym OSD_ConvertKeyCode(int scode) {
    return static_cast<PCKEYsym>(scode);
}

const P6VPATH& OSD_GetConfigPath() {
    if (storm_p6_osd::g_config_path.empty()) {
        std::error_code ec;
        fs::path sys_tmp = fs::temp_directory_path(ec);
        if (ec || sys_tmp.empty()) {
            sys_tmp = fs::current_path(ec);
        }
        storm_p6_osd::g_config_path = sys_tmp / "storm_p6_tmp";
        fs::create_directories(storm_p6_osd::g_config_path, ec);
    }
    return storm_p6_osd::g_config_path;
}

void OSD_AddDelimiter(P6VPATH& p) {
    std::string s = P6VPATH2STR(p);
    if (!s.empty() && s.back() != '/' && s.back() != '\\') {
        s.push_back('/');
        p = STR2P6VPATH(s);
    }
}

void OSD_DelDelimiter(P6VPATH& p) {
    std::string s = P6VPATH2STR(p);
    while (s.size() > 1 && (s.back() == '/' || s.back() == '\\')) {
        s.pop_back();
    }
    p = STR2P6VPATH(s);
}

void OSD_RelativePath(P6VPATH&) {}

void OSD_AbsolutePath(P6VPATH& p) {
    std::error_code ec;
    fs::path abs = fs::weakly_canonical(p, ec);
    if (!ec) p = abs;
}

void OSD_AddPath(P6VPATH& out, const P6VPATH& a, const P6VPATH& b) {
    out = a / b;
}

const std::string OSD_GetFolderNamePart(const P6VPATH& p) {
    return p.parent_path().u8string();
}

const std::string OSD_GetFileNamePart(const P6VPATH& p) {
    return p.filename().u8string();
}

const std::string OSD_GetFileNameExt(const P6VPATH& p) {
    std::string ext = p.extension().u8string();
    if (!ext.empty() && ext[0] == '.') ext.erase(0, 1);
    return ext;
}

bool OSD_ChangeFileNameExt(P6VPATH& p, const std::string& ext) {
    std::string e = ext;
    if (!e.empty() && e[0] != '.') e = "." + e;
    p.replace_extension(fs::u8path(e));
    return true;
}

FILE* OSD_Fopen(const P6VPATH& path, const std::string& mode) {
#ifdef _WIN32
    std::wstring wm(mode.begin(), mode.end());
    return _wfopen(path.wstring().c_str(), wm.c_str());
#else
    return std::fopen(path.u8string().c_str(), mode.c_str());
#endif
}

bool OSD_FSopen(std::fstream& fs_obj, const P6VPATH& path, const std::ios_base::openmode mode) {
    fs_obj.open(path, mode);
    return fs_obj.is_open();
}

bool OSD_CreateFolder(const P6VPATH& p) {
    std::error_code ec;
    return fs::create_directories(p, ec) || fs::exists(p, ec);
}

bool OSD_FileExist(const P6VPATH& p) {
    std::error_code ec;
    return fs::exists(p, ec) && fs::is_regular_file(p, ec);
}

DWORD OSD_GetFileSize(const P6VPATH& p) {
    std::error_code ec;
    auto sz = fs::file_size(p, ec);
    return ec ? 0u : static_cast<DWORD>(sz);
}

bool OSD_FileReadOnly(const P6VPATH&) { return false; }

bool OSD_FileRename(const P6VPATH& a, const P6VPATH& b) {
    std::error_code ec;
    fs::rename(a, b, ec);
    return !ec;
}

bool OSD_FileDelete(const P6VPATH& p) {
    std::error_code ec;
    return fs::remove(p, ec);
}

bool OSD_FindFile(const P6VPATH& dir, const P6VPATH& pattern, std::vector<P6VPATH>& out, size_t max_cnt) {
    std::error_code ec;
    if (!fs::exists(dir, ec) || !fs::is_directory(dir, ec)) return false;
    std::string pat = pattern.filename().u8string();
    for (char& c : pat) c = static_cast<char>(std::tolower(static_cast<unsigned char>(c)));

    for (const auto& entry : fs::directory_iterator(dir, ec)) {
        if (!entry.is_regular_file(ec)) continue;
        std::string fn = entry.path().filename().u8string();
        std::string fn_l = fn;
        for (char& c : fn_l) c = static_cast<char>(std::tolower(static_cast<unsigned char>(c)));
        if (pat == "*" || pat == "*.*" || fn_l == pat) {
            out.push_back(entry.path());
            if (max_cnt > 0 && out.size() >= max_cnt) break;
        }
    }
    return !out.empty();
}

bool OSD_FolderDiaog(HWINDOW, P6VPATH&) { return false; }
bool OSD_FileSelect(HWINDOW, FileDlg, P6VPATH&, P6VPATH&) { return false; }
int OSD_Message(HWINDOW, const std::string&, const std::string&, int) { return OSDR_OK; }
void OSD_SetKeyRepeat(int) {}

int OSD_GetJoyNum() { return 0; }
const std::string OSD_GetJoyName(int) { return {}; }
bool OSD_OpenedJoy(HJOYINFO) { return false; }
HJOYINFO OSD_OpenJoy(int) { return nullptr; }
void OSD_CloseJoy(HJOYINFO) {}
int OSD_GetJoyNumAxes(HJOYINFO) { return 0; }
int OSD_GetJoyNumButtons(HJOYINFO) { return 0; }
int OSD_GetJoyAxis(HJOYINFO, int) { return 0; }
bool OSD_GetJoyButton(HJOYINFO, int) { return false; }

bool OSD_OpenAudio(void*, CBF_SND, int, int) { return true; }
void OSD_CloseAudio() {}
void OSD_StartAudio() {}
void OSD_StopAudio() {}
bool OSD_AudioPlaying() { return true; }

#ifdef NOCALLBACK
int OSD_GetQueuedAudioSamples() {
    std::lock_guard<std::mutex> lk(storm_p6_osd::g_mutex);
    return static_cast<int>(storm_p6_osd::g_audio_samples.size() / 2);
}

void OSD_WriteAudioStream(BYTE* stream, int len) {
    if (!stream || len <= 0) return;
    std::lock_guard<std::mutex> lk(storm_p6_osd::g_mutex);
    /* sound.cpp passes mono sample count (stream.size()) rather than byte length */
    const int count = len;
    const auto* src = reinterpret_cast<const int16_t*>(stream);
    for (int i = 0; i < count; ++i) {
        storm_p6_osd::g_audio_samples.push_back(src[i]);
        storm_p6_osd::g_audio_samples.push_back(src[i]);
    }
}
#endif

bool OSD_LoadWAV(const P6VPATH&, BYTE**, DWORD*, int*) { return false; }
void OSD_FreeWAV(BYTE* p) { delete[] p; }
void OSD_LockAudio() {}
void OSD_UnlockAudio() {}

void OSD_Delay(DWORD ms) { (void)ms; }

DWORD OSD_GetTicks() {
    auto now = std::chrono::steady_clock::now();
    return static_cast<DWORD>(std::chrono::duration_cast<std::chrono::milliseconds>(now - storm_p6_osd::g_start_tp).count());
}

TIMERID OSD_AddTimer(DWORD, CBF_TMR, void*) { return 1; }
bool OSD_DelTimer(TIMERID) { return true; }

bool OSD_CreateWindow(HWINDOW* out_w, const int w, const int h, const int, const int, const bool, const bool, const int) {
    auto* win = new StormP6Window();
    win->width = std::max(1, w);
    win->height = std::max(1, h);
    if (out_w) *out_w = win;
    std::lock_guard<std::mutex> lk(storm_p6_osd::g_mutex);
    storm_p6_osd::g_fb_width = win->width;
    storm_p6_osd::g_fb_height = win->height;
    storm_p6_osd::g_framebuffer.assign(static_cast<size_t>(win->width) * win->height, 0xFF000000u);
    return true;
}

void OSD_DestroyWindow(HWINDOW hw) {
    delete reinterpret_cast<StormP6Window*>(hw);
}

int OSD_GetWindowWidth(HWINDOW hw) {
    auto* w = reinterpret_cast<StormP6Window*>(hw);
    return w ? w->width : 320;
}

int OSD_GetWindowHeight(HWINDOW hw) {
    auto* w = reinterpret_cast<StormP6Window*>(hw);
    return w ? w->height : 240;
}

bool OSD_IsFullScreen(HWINDOW) { return false; }
bool OSD_IsFiltering(HWINDOW) { return false; }
void OSD_SetWindowResizable(HWINDOW, bool) {}
void OSD_ClearWindow(HWINDOW hw) {
    auto* w = reinterpret_cast<StormP6Window*>(hw);
    if (!w) return;
    std::lock_guard<std::mutex> lk(storm_p6_osd::g_mutex);
    storm_p6_osd::g_framebuffer.assign(static_cast<size_t>(w->width) * w->height, 0xFF000000u);
}

void OSD_RenderWindow(HWINDOW) {}

void OSD_BlitToWindow(HWINDOW hw, VSurface* src, const int x, const int y) {
    if (!src) return;
    VRect dr;
    dr.x = x; dr.y = y;
    dr.w = src->Width(); dr.h = src->Height();
    OSD_BlitToWindowEx(hw, src, &dr, false);
}

void OSD_BlitToWindowEx(HWINDOW hw, VSurface* src, const VRect* drect, const bool) {
    if (!src) return;
    auto* win = reinterpret_cast<StormP6Window*>(hw);
    const int dst_w = win ? win->width : std::max(1, src->Width());
    const int dst_h = win ? win->height : std::max(1, src->Height());
    const int src_w = src->Width();
    const int src_h = src->Height();
    const int src_pitch = src->Pitch();
    const auto& px = src->GetPixels();
    if (src_w <= 0 || src_h <= 0 || px.empty()) return;

    const int dx0 = drect ? drect->x : 0;
    const int dy0 = drect ? drect->y : 0;
    const int dw = (drect && drect->w > 0) ? drect->w : src_w;
    const int dh = (drect && drect->h > 0) ? drect->h : src_h;

    std::lock_guard<std::mutex> lk(storm_p6_osd::g_mutex);
    storm_p6_osd::g_fb_width = dst_w;
    storm_p6_osd::g_fb_height = dst_h;
    if (storm_p6_osd::g_framebuffer.size() != static_cast<size_t>(dst_w) * dst_h) {
        storm_p6_osd::g_framebuffer.assign(static_cast<size_t>(dst_w) * dst_h, 0xFF000000u);
    }

    for (int row = 0; row < dh; ++row) {
        int ty = dy0 + row;
        if (ty < 0 || ty >= dst_h) continue;
        int sy = (row * src_h) / dh;
        const BYTE* srow = px.data() + static_cast<size_t>(sy) * src_pitch;
        uint32_t* drow = storm_p6_osd::g_framebuffer.data() + static_cast<size_t>(ty) * dst_w;
        for (int col = 0; col < dw; ++col) {
            int tx = dx0 + col;
            if (tx < 0 || tx >= dst_w) continue;
            int sx = (col * src_w) / dw;
            DWORD argb = VSurface::GetColor(srow[sx]);
            /* Convert 0xAARRGGBB -> RGBA8888 LE (0xAABBGGRR) */
            uint8_t r = static_cast<uint8_t>((argb >> 16) & 0xFFu);
            uint8_t g = static_cast<uint8_t>((argb >> 8) & 0xFFu);
            uint8_t b = static_cast<uint8_t>(argb & 0xFFu);
            drow[tx] = (0xFFu << 24) | (static_cast<uint32_t>(b) << 16) |
                       (static_cast<uint32_t>(g) << 8) | static_cast<uint32_t>(r);
        }
    }
}

bool OSD_GetWindowImage(HWINDOW, std::vector<BYTE>&, VRect*, PixelFMT) { return false; }
void OSD_SetIcon(HWINDOW, int) {}
void OSD_SetWindowCaption(HWINDOW, const std::string&) {}
void OSD_ShowCursor(bool) {}
void* OSD_GetWindowHandle(HWINDOW hw) { return hw; }
int OSD_ConfigDialog(HWINDOW) { return 0; }
void OSD_VersionDialog(HWINDOW, int) {}

void OSD_FlushEvents() {
    std::lock_guard<std::mutex> lk(storm_p6_osd::g_mutex);
    while (!storm_p6_osd::g_events.empty()) storm_p6_osd::g_events.pop();
}

bool OSD_GetEvent(Event* ev) {
    std::lock_guard<std::mutex> lk(storm_p6_osd::g_mutex);
    if (storm_p6_osd::g_events.empty()) return false;
    if (ev) *ev = storm_p6_osd::g_events.front();
    storm_p6_osd::g_events.pop();
    return true;
}

bool OSD_PushEvent(EventType t, ...) {
    Event ev{};
    ev.type = t;
    return OSD_PushEvent(ev);
}

bool OSD_PushEvent(const Event& ev) {
    std::lock_guard<std::mutex> lk(storm_p6_osd::g_mutex);
    if (storm_p6_osd::g_events.size() < 256) {
        storm_p6_osd::g_events.push(ev);
    }
    return true;
}

bool OSD_HasEvent(EventType t) {
    (void)t;
    return false;
}

bool OSD_EventState(EventType, EventState) { return true; }
bool OSD_CreateFont(const P6VPATH&, const P6VPATH&, int) { return false; }
bool OSD_SJIStoUTF8(std::string&) { return true; }
bool OSD_UTF8toSJIS(std::string&) { return true; }

// GearGrafx headless global symbol expected by geargrafx_core
bool g_mcp_stdio_mode = false;

// PC6001VX Qt GUI stubs for headless build
bool SaveImgData(const std::filesystem::path&, unsigned char*, int, int, int, struct VRect*) { return false; }
class VSurface* LoadImg(const std::filesystem::path&) { return nullptr; }
#include "p6el.h"
void EL6::ShowPopupMenu(int, int) {}
