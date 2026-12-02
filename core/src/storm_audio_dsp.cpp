#include "storm_internal.hpp"
#include <algorithm>
#include <cstring>

namespace storm {

namespace {

inline float hermite4(float y0, float y1, float y2, float y3, float mu) {
    const float mu2 = mu * mu;
    const float a0 = -0.5f * y0 + 1.5f * y1 - 1.5f * y2 + 0.5f * y3;
    const float a1 = y0 - 2.5f * y1 + 2.0f * y2 - 0.5f * y3;
    const float a2 = -0.5f * y0 + 0.5f * y2;
    return ((a0 * mu + a1) * mu2 + a2 * mu + y1);
}

inline int16_t fast_clamp_s16(float v) {
    if (v >= 32767.0f) return 32767;
    if (v <= -32768.0f) return -32768;
    return static_cast<int16_t>(v + (v >= 0.0f ? 0.5f : -0.5f));
}

} // namespace

void AudioDsp::reset() {
    hp_prev_in_l = hp_prev_in_r = 0.0f;
    hp_prev_out_l = hp_prev_out_r = 0.0f;
    dc_acc_l = dc_acc_r = 0.0f;
    for (int i = 0; i < 4; ++i) {
        hist_l[i] = 0.0f;
        hist_r[i] = 0.0f;
    }
    frac_pos = 0.0f;
    buffer_fill_ratio = 0.5f;
    ring_read = 0;
    ring_write = 0;
    ring_count = 0;
}

void AudioDsp::ensure_capacity() {
    constexpr size_t needed = kRingCapFrames * 2u;
    if (out_ring.size() != needed) {
        out_ring.assign(needed, 0);
        ring_read = 0;
        ring_write = 0;
        ring_count = 0;
    }
}

void AudioDsp::push_source_frames(const int16_t* src_interleaved, int src_frames,
                                  double src_rate, const StormGrafxAudioConfig& cfg) {
    if (!src_interleaved || src_frames <= 0) return;

    const double dst_rate = (cfg.target_sample_rate > 0) ? static_cast<double>(cfg.target_sample_rate) : 48000.0;
    double drc_adj = 1.0;
    if (cfg.dynamic_rate_control) {
        const double max_skew = std::clamp(static_cast<double>(cfg.drc_max_skew), 0.0, 0.05);
        const double err = static_cast<double>(buffer_fill_ratio) - 0.5;
        drc_adj = 1.0 + err * 2.0 * max_skew;
    }
    const float step = static_cast<float>((src_rate * drc_adj) / dst_rate);
    const float master = std::clamp(cfg.master_volume, 0.0f, 2.0f);
    const int hp_mode = cfg.highpass_mode;
    const int interp_mode = cfg.interp_mode;
    const float hp_alpha = (hp_mode == STORM_AUDIO_HIGHPASS_ACCURATE) ? 0.9958f : 0.9992f;
    const float one_minus_hp = 1.0f - hp_alpha;

    ensure_capacity();
    int16_t* const ring = out_ring.data();

    for (int i = 0; i < src_frames; ++i) {
        float sl = static_cast<float>(src_interleaved[i * 2 + 0]) * master;
        float sr = static_cast<float>(src_interleaved[i * 2 + 1]) * master;

        if (hp_mode == STORM_AUDIO_HIGHPASS_ACCURATE) {
            float out_l = sl - hp_prev_in_l + hp_alpha * hp_prev_out_l;
            float out_r = sr - hp_prev_in_r + hp_alpha * hp_prev_out_r;
            hp_prev_in_l = sl;
            hp_prev_in_r = sr;
            hp_prev_out_l = out_l;
            hp_prev_out_r = out_r;
            sl = out_l;
            sr = out_r;
        } else if (hp_mode == STORM_AUDIO_HIGHPASS_REMOVE_DC) {
            dc_acc_l = dc_acc_l * hp_alpha + sl * one_minus_hp;
            dc_acc_r = dc_acc_r * hp_alpha + sr * one_minus_hp;
            sl -= dc_acc_l;
            sr -= dc_acc_r;
        }

        hist_l[0] = hist_l[1]; hist_l[1] = hist_l[2]; hist_l[2] = hist_l[3]; hist_l[3] = sl;
        hist_r[0] = hist_r[1]; hist_r[1] = hist_r[2]; hist_r[2] = hist_r[3]; hist_r[3] = sr;

        while (frac_pos < 1.0f) {
            float out_l = hist_l[2];
            float out_r = hist_r[2];
            if (interp_mode == STORM_AUDIO_INTERP_LINEAR) {
                out_l = hist_l[1] + (hist_l[2] - hist_l[1]) * frac_pos;
                out_r = hist_r[1] + (hist_r[2] - hist_r[1]) * frac_pos;
            } else if (interp_mode == STORM_AUDIO_INTERP_HERMITE) {
                out_l = hermite4(hist_l[0], hist_l[1], hist_l[2], hist_l[3], frac_pos);
                out_r = hermite4(hist_r[0], hist_r[1], hist_r[2], hist_r[3], frac_pos);
            }

            ring[ring_write * 2 + 0] = fast_clamp_s16(out_l);
            ring[ring_write * 2 + 1] = fast_clamp_s16(out_r);
            ring_write = (ring_write + 1u) & kRingMask;
            if (ring_count < kRingCapFrames) {
                ++ring_count;
            } else {
                ring_read = (ring_read + 1u) & kRingMask;
            }
            frac_pos += step;
        }
        frac_pos -= 1.0f;
    }
}

int AudioDsp::read_frames(int16_t* dst_interleaved, int max_frames) {
    if (!dst_interleaved || max_frames <= 0 || out_ring.empty() || ring_count == 0) return 0;
    const size_t to_read = std::min(static_cast<size_t>(max_frames), ring_count);
    const size_t first_chunk = std::min(to_read, kRingCapFrames - ring_read);
    std::memcpy(dst_interleaved, out_ring.data() + ring_read * 2u, first_chunk * 2u * sizeof(int16_t));
    if (to_read > first_chunk) {
        const size_t second_chunk = to_read - first_chunk;
        std::memcpy(dst_interleaved + first_chunk * 2u, out_ring.data(), second_chunk * 2u * sizeof(int16_t));
    }
    ring_read = (ring_read + to_read) & kRingMask;
    ring_count -= to_read;
    return static_cast<int>(to_read);
}

} // namespace storm
