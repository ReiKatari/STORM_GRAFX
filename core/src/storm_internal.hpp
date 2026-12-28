#ifndef STORM_INTERNAL_HPP
#define STORM_INTERNAL_HPP

#include "storm_grafx_core.h"
#include "StormAudioStereoPanorama.hpp"
#include "storm_netplay_transport.hpp"
#include <atomic>
#include <cstddef>
#include <cstdint>
#include <mutex>
#include <string>
#include <vector>

namespace storm {

struct VideoPostProcessor {
    std::vector<uint32_t> prev_frame;
    std::vector<uint32_t> work_frame;
    int prev_w = 0;
    int prev_h = 0;

    /* Cached integer Q8 color transform matrix (3x3 + bias per channel) */
    int cached_cc_mode = -1;
    int cached_platform = -1;
    bool color_identity = true;
    int32_t mat[3][3] = {};
    int32_t bias[3] = {};

    void reset();
    void update_color_cache(int mode, int platform);
    void process_frame(const uint32_t* src_rgba, int w, int h,
                       int color_correction_mode,
                       int ghosting_pct,
                       int video_filter,
                       int platform,
                       uint32_t* dst, int dst_stride_px, int pixel_format);
};

struct AudioDsp {
    static constexpr size_t kRingCapFrames = 65536u; /* Power of 2 for O(1) bitmask wrap */
    static constexpr size_t kRingMask = kRingCapFrames - 1u;
    static constexpr size_t kMaxBufferedFrames = 4608u; /* 96 ms high-watermark at 48 kHz */
    static constexpr size_t kWsolaWinFrames = 960u;  /* 20 ms at 48 kHz */
    static constexpr size_t kWsolaOverlap = 480u;    /* 10 ms at 48 kHz */
    static constexpr size_t kWsolaSearch = 192u;     /* +/- 4 ms correlation search */
    static constexpr size_t kWsolaInCap = 16384u;

    AudioDsp();

    /* Producer-only DSP filter state */
    float hp_prev_in_l = 0.0f;
    float hp_prev_in_r = 0.0f;
    float hp_prev_out_l = 0.0f;
    float hp_prev_out_r = 0.0f;
    float dc_acc_l = 0.0f;
    float dc_acc_r = 0.0f;

    float hist_l[4] = {0.0f, 0.0f, 0.0f, 0.0f};
    float hist_r[4] = {0.0f, 0.0f, 0.0f, 0.0f};
    float frac_pos = 0.0f;
    float gain_cur = 1.0f;
    bool wsola_primed = false;
    bool last_use_wsola = false;

    std::vector<float> wsola_hann;
    std::vector<float> wsola_in;
    size_t wsola_in_count = 0;
    std::vector<float> wsola_ola;
    std::vector<float> wsola_ref;

    /* Lock-free cross-thread controls */
    std::atomic<float> buffer_fill_ratio{-1.0f};
    std::atomic<float> ff_mult{1.0f};
    std::atomic<bool> ff_mute{false};
    std::atomic<bool> rewind_active{false};
    std::atomic<int> stereo_panorama_level{0};
    std::atomic<float> panorama_sample_rate_hz{48000.0f};
    storm::audio::StormStereoPanoramaState panorama_state;

    /* Lock-free SPSC ring buffer (allocated once in constructor, never resized) */
    std::vector<int16_t> out_ring;
    alignas(64) std::atomic<uint64_t> ring_read{0};
    alignas(64) std::atomic<uint64_t> ring_write{0};
    alignas(64) std::atomic<uint64_t> flush_to_pos{0};

    void reset();
    void clear_ring();
    void flush_on_ff_exit();
    void reset_wsola();
    void set_ff_multiplier(float mult);
    void set_ff_mute(bool mute);
    void set_rewind_active(bool active);
    void set_stereo_panorama(int level_0_to_12);
    size_t trim_ring_buffer(uint64_t& r, uint64_t w);
    void set_buffer_fill_ratio(float ratio);
    int queued_frames() const;
    void ensure_capacity();
    void push_source_frames(const int16_t* src_interleaved, int src_frames,
                            double src_rate, const StormGrafxAudioConfig& cfg);
    int read_frames(int16_t* dst_interleaved, int max_frames);

private:
    float compute_gain_target() const;
    void emit_ring_frame(float l, float r, float gain_target);
    void process_wsola(float speed, float gain_target);
};

class RewindRingBuffer {
public:
    static constexpr size_t kSegmentSize = 64;
    static constexpr uint32_t kLastDeltaFlag = 1u << 31;

    struct DeltaSegment {
        uint32_t offset_and_flag = 0;
        uint64_t data[kSegmentSize / 8] = {};
    };

    void configure(bool enabled, int buffer_mb, int interval);
    void reset();
    bool should_capture_frame();
    bool will_capture_next() const { return enabled_ && (frame_divider_ + 1 >= interval_); }
    void push_state(const uint8_t* state, size_t size);
    bool pop_state(std::vector<uint8_t>& out_state);
    int available_frames() const { return frame_count_; }
    bool enabled() const { return enabled_; }
    int interval() const { return interval_; }

private:
    bool more_deltas(uint32_t idx) const;

    bool enabled_ = false;
    int interval_ = 1;
    int frame_divider_ = 0;
    size_t capacity_deltas_ = 0;
    std::vector<DeltaSegment> deltas_;
    std::vector<uint8_t> last_state_;
    std::vector<uint8_t> scratch_aligned_;
    bool has_first_ = false;
    size_t write_idx_ = 0;
    size_t delta_count_ = 0;
    int frame_count_ = 0;
};

uint32_t calc_crc32(const uint8_t* data, size_t size);
bool apply_soft_patch(const uint8_t* rom, size_t rom_size,
                      const uint8_t* patch, size_t patch_size,
                      std::vector<uint8_t>& out_rom);

void upscale_nearest_rgba(const uint32_t* src, int sw, int sh, int scale, uint32_t* dst, int dst_stride_px, bool use_simd);
void upscale_rgba_frame(const uint32_t* src, int sw, int sh,
                        int scale, int mode,
                        std::vector<uint32_t>& out, int& out_w, int& out_h);

class MemSearchSession {
public:
    struct Candidate {
        uint32_t offset = 0;
        uint32_t last_val = 0;
    };

    void reset(int region, int value_size, const uint8_t* mem, size_t mem_len);
    int filter(int op, uint32_t target, const uint8_t* mem, size_t mem_len);
    int get_results(uint32_t* out_addrs, uint32_t* out_vals, int max_count,
                    const uint8_t* mem, size_t mem_len) const;
    int region() const { return region_; }
    int value_size() const { return value_size_; }
    int count() const { return static_cast<int>(candidates_.size()); }
    bool initialized() const { return initialized_; }

private:
    int region_ = STORM_MEM_WRAM;
    int value_size_ = 1;
    bool initialized_ = false;
    std::vector<uint8_t> prev_snapshot_;
    std::vector<Candidate> candidates_;
};

struct NormalizedCheatLine {
    std::string code;
    int format = 0; /* 0=auto, 1=Raw, 2=PCE */
    uint32_t addr = 0;
    uint32_t val = 0;
    uint8_t cmp = 0;
    bool has_cmp = false;
};

std::vector<NormalizedCheatLine> parse_and_normalize_cheat_lines(const char* raw_code, int platform);

struct StormRaState;
StormRaState* ra_create();
void ra_destroy(StormRaState* st);
void ra_do_frame(StormRaState* st, StormGrafxContext* ctx);

StormRaState* ra_state_from_ctx(const StormGrafxContext* ctx);
std::recursive_mutex& core_mutex_from_ctx(const StormGrafxContext* ctx);
bool is_hardcore_from_ctx(const StormGrafxContext* ctx);
uint32_t ra_peek_core_memory(const StormGrafxContext* ctx, uint32_t address, uint8_t* buffer, uint32_t num_bytes);
void sync_audio_sample_rate(StormGrafxContext* ctx, int actual_sample_rate);

} // namespace storm

#endif // STORM_INTERNAL_HPP
