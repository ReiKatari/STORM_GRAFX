#include "storm_internal.hpp"
#include <algorithm>
#include <cmath>
#include <cstring>

namespace storm {

namespace {

constexpr float kPi = 3.14159265358979323846f;
constexpr float kGainStep = 1.0f / 384.0f; /* ~8 ms smooth ramp at 48 kHz */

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
    ff_mult = 1.0f;
    ff_mute = false;
    rewind_active = false;
    gain_cur = 1.0f;
    gain_target = 1.0f;
    clear_ring();
    reset_wsola();
}

void AudioDsp::clear_ring() {
    ring_read = 0;
    ring_write = 0;
    ring_count = 0;
    reset_wsola();
}

void AudioDsp::reset_wsola() {
    wsola_primed = false;
    wsola_in_count = 0;
    if (!wsola_ola.empty()) std::fill(wsola_ola.begin(), wsola_ola.end(), 0.0f);
    if (!wsola_ref.empty()) std::fill(wsola_ref.begin(), wsola_ref.end(), 0.0f);
}

void AudioDsp::update_gain_target() {
    if (rewind_active || ff_mute || ff_mult > 4.0f) {
        gain_target = 0.0f;
    } else {
        gain_target = 1.0f;
    }
}

void AudioDsp::set_ff_multiplier(float mult) {
    const float clamped = std::clamp(mult, 0.25f, 8.0f);
    const bool was_wsola = (ff_mult > 1.03f && ff_mult <= 4.0f && !ff_mute && !rewind_active);
    ff_mult = clamped;
    update_gain_target();
    const bool now_wsola = (ff_mult > 1.03f && ff_mult <= 4.0f && !ff_mute && !rewind_active);
    if (was_wsola != now_wsola) {
        reset_wsola();
    }
}

void AudioDsp::set_ff_mute(bool mute) {
    ff_mute = mute;
    update_gain_target();
    if (ff_mute) {
        reset_wsola();
    }
}

void AudioDsp::set_rewind_active(bool active) {
    if (rewind_active == active) return;
    rewind_active = active;
    update_gain_target();
    if (active) {
        gain_cur = 0.0f;
        clear_ring();
    } else {
        /* Smooth fade-in on resume after rewind */
        gain_cur = 0.0f;
        clear_ring();
    }
}

void AudioDsp::ensure_capacity() {
    constexpr size_t needed = kRingCapFrames * 2u;
    if (out_ring.size() != needed) {
        out_ring.assign(needed, 0);
        ring_read = 0;
        ring_write = 0;
        ring_count = 0;
    }
    if (wsola_hann.size() != kWsolaWinFrames) {
        wsola_hann.resize(kWsolaWinFrames);
        for (size_t i = 0; i < kWsolaWinFrames; ++i) {
            const float s = std::sin(kPi * (static_cast<float>(i) + 0.5f) / static_cast<float>(kWsolaWinFrames));
            wsola_hann[i] = s * s; /* Exact COLA: w[i] + w[i + kWsolaOverlap] == 1.0 */
        }
    }
    if (wsola_in.size() != kWsolaInCap * 2u) {
        wsola_in.assign(kWsolaInCap * 2u, 0.0f);
        wsola_in_count = 0;
    }
    if (wsola_ola.size() != kWsolaOverlap * 2u) {
        wsola_ola.assign(kWsolaOverlap * 2u, 0.0f);
    }
    if (wsola_ref.size() != kWsolaOverlap * 2u) {
        wsola_ref.assign(kWsolaOverlap * 2u, 0.0f);
    }
}

void AudioDsp::emit_ring_frame(float l, float r) {
    if (gain_cur < gain_target) {
        gain_cur = std::min(gain_target, gain_cur + kGainStep);
    } else if (gain_cur > gain_target) {
        gain_cur = std::max(gain_target, gain_cur - kGainStep);
    }
    if (gain_cur <= 0.0f && gain_target <= 0.0f) {
        return;
    }
    int16_t* const ring = out_ring.data();
    ring[ring_write * 2u + 0u] = fast_clamp_s16(l * gain_cur);
    ring[ring_write * 2u + 1u] = fast_clamp_s16(r * gain_cur);
    ring_write = (ring_write + 1u) & kRingMask;
    if (ring_count < kRingCapFrames) {
        ++ring_count;
    } else {
        ring_read = (ring_read + 1u) & kRingMask;
    }
}

void AudioDsp::process_wsola() {
    const float speed = std::clamp(ff_mult, 1.03f, 4.0f);
    const size_t ha = std::max<size_t>(kWsolaOverlap, static_cast<size_t>(std::lround(static_cast<double>(kWsolaOverlap) * speed)));

    if (!wsola_primed) {
        if (wsola_in_count < kWsolaWinFrames + kWsolaOverlap) {
            return;
        }
        for (size_t i = 0; i < kWsolaOverlap; ++i) {
            emit_ring_frame(wsola_in[i * 2u + 0u], wsola_in[i * 2u + 1u]);
            const float w_fall = wsola_hann[kWsolaOverlap + i];
            wsola_ola[i * 2u + 0u] = wsola_in[(kWsolaOverlap + i) * 2u + 0u] * w_fall;
            wsola_ola[i * 2u + 1u] = wsola_in[(kWsolaOverlap + i) * 2u + 1u] * w_fall;
            wsola_ref[i * 2u + 0u] = wsola_in[(kWsolaOverlap + i) * 2u + 0u];
            wsola_ref[i * 2u + 1u] = wsola_in[(kWsolaOverlap + i) * 2u + 1u];
        }
        const size_t consume = std::min(ha, wsola_in_count);
        const size_t rem = wsola_in_count - consume;
        if (rem > 0) {
            std::memmove(wsola_in.data(), wsola_in.data() + consume * 2u, rem * 2u * sizeof(float));
        }
        wsola_in_count = rem;
        wsola_primed = true;
    }

    const size_t need_frames = kWsolaWinFrames + kWsolaSearch * 2u;
    while (wsola_in_count >= need_frames) {
        const size_t base = kWsolaSearch;
        ptrdiff_t best_off = 0;
        double best_score = -1.0e30;

        auto corr_score = [&](ptrdiff_t off) -> double {
            const size_t cand = static_cast<size_t>(static_cast<ptrdiff_t>(base) + off);
            double dot = 0.0;
            double energy = 1.0;
            for (size_t i = 0; i < kWsolaOverlap; i += 4u) {
                const float rl = wsola_ref[i * 2u + 0u];
                const float rr = wsola_ref[i * 2u + 1u];
                const float cl = wsola_in[(cand + i) * 2u + 0u];
                const float cr = wsola_in[(cand + i) * 2u + 1u];
                const float rm = rl + rr;
                const float cm = cl + cr;
                dot += static_cast<double>(rm) * static_cast<double>(cm);
                energy += static_cast<double>(cm) * static_cast<double>(cm);
            }
            return dot / std::sqrt(energy);
        };

        const ptrdiff_t search_lim = static_cast<ptrdiff_t>(kWsolaSearch);
        for (ptrdiff_t off = -search_lim; off <= search_lim; off += 4) {
            const double sc = corr_score(off);
            if (sc > best_score) {
                best_score = sc;
                best_off = off;
            }
        }
        const ptrdiff_t refine_lo = std::max(-search_lim, best_off - 3);
        const ptrdiff_t refine_hi = std::min(search_lim, best_off + 3);
        for (ptrdiff_t off = refine_lo; off <= refine_hi; ++off) {
            const double sc = corr_score(off);
            if (sc > best_score) {
                best_score = sc;
                best_off = off;
            }
        }

        const size_t best_pos = static_cast<size_t>(static_cast<ptrdiff_t>(base) + best_off);
        for (size_t i = 0; i < kWsolaOverlap; ++i) {
            const float w_rise = wsola_hann[i];
            const float out_l = wsola_ola[i * 2u + 0u] + wsola_in[(best_pos + i) * 2u + 0u] * w_rise;
            const float out_r = wsola_ola[i * 2u + 1u] + wsola_in[(best_pos + i) * 2u + 1u] * w_rise;
            emit_ring_frame(out_l, out_r);
        }
        for (size_t i = 0; i < kWsolaOverlap; ++i) {
            const float w_fall = wsola_hann[kWsolaOverlap + i];
            const size_t src_idx = best_pos + kWsolaOverlap + i;
            wsola_ola[i * 2u + 0u] = wsola_in[src_idx * 2u + 0u] * w_fall;
            wsola_ola[i * 2u + 1u] = wsola_in[src_idx * 2u + 1u] * w_fall;
            wsola_ref[i * 2u + 0u] = wsola_in[src_idx * 2u + 0u];
            wsola_ref[i * 2u + 1u] = wsola_in[src_idx * 2u + 1u];
        }

        const size_t adv = std::min(ha, wsola_in_count - kWsolaSearch);
        if (adv == 0) break;
        const size_t rem = wsola_in_count - adv;
        std::memmove(wsola_in.data(), wsola_in.data() + adv * 2u, rem * 2u * sizeof(float));
        wsola_in_count = rem;
    }
}

void AudioDsp::push_source_frames(const int16_t* src_interleaved, int src_frames,
                                  double src_rate, const StormGrafxAudioConfig& cfg) {
    if (!src_interleaved || src_frames <= 0) return;
    if (rewind_active) return;

    const double dst_rate = (cfg.target_sample_rate > 0) ? static_cast<double>(cfg.target_sample_rate) : 48000.0;
    double drc_adj = 1.0;
    if (cfg.dynamic_rate_control && ff_mult <= 1.03f) {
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
    const bool use_wsola = (ff_mult > 1.03f && ff_mult <= 4.0f && !ff_mute);
    const bool ff_muted = (ff_mute || ff_mult > 4.0f);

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

            if (ff_muted) {
                if (gain_cur > 0.0f) {
                    emit_ring_frame(out_l, out_r);
                }
            } else if (use_wsola) {
                if (wsola_in_count >= kWsolaInCap) {
                    const size_t drop = kWsolaInCap / 2u;
                    const size_t rem = wsola_in_count - drop;
                    std::memmove(wsola_in.data(), wsola_in.data() + drop * 2u, rem * 2u * sizeof(float));
                    wsola_in_count = rem;
                }
                wsola_in[wsola_in_count * 2u + 0u] = out_l;
                wsola_in[wsola_in_count * 2u + 1u] = out_r;
                ++wsola_in_count;
            } else {
                emit_ring_frame(out_l, out_r);
            }
            frac_pos += step;
        }
        frac_pos -= 1.0f;
    }

    if (use_wsola) {
        process_wsola();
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
