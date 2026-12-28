#include "storm_internal.hpp"
#include "StormAudioStereoPanorama.hpp"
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

AudioDsp::AudioDsp() {
    /* Allocate ring buffer once so lock-free SPSC consumer never sees reallocation. */
    out_ring.assign(kRingCapFrames * 2u, 0);
    ensure_capacity();
}

void AudioDsp::reset() {
    hp_prev_in_l = hp_prev_in_r = 0.0f;
    hp_prev_out_l = hp_prev_out_r = 0.0f;
    dc_acc_l = dc_acc_r = 0.0f;
    for (int i = 0; i < 4; ++i) {
        hist_l[i] = 0.0f;
        hist_r[i] = 0.0f;
    }
    frac_pos = 0.0f;
    buffer_fill_ratio.store(-1.0f, std::memory_order_relaxed);
    ff_mult.store(1.0f, std::memory_order_relaxed);
    ff_mute.store(false, std::memory_order_relaxed);
    rewind_active.store(false, std::memory_order_relaxed);
    gain_cur = 1.0f;
    last_use_wsola = false;
    panorama_state.reset();
    clear_ring();
    reset_wsola();
}

void AudioDsp::clear_ring() {
    /* Lock-free SPSC flush: producer marks current write cursor as flush watermark;
       consumer catches up on its next read without producer writing ring_read. */
    const uint64_t w = ring_write.load(std::memory_order_relaxed);
    flush_to_pos.store(w, std::memory_order_release);
    reset_wsola();
}

void AudioDsp::flush_on_ff_exit() {
    reset_wsola();
    clear_ring();
}

void AudioDsp::set_stereo_panorama(int level_0_to_12) {
    stereo_panorama_level.store(std::clamp(level_0_to_12, 0, 12), std::memory_order_release);
}

size_t AudioDsp::trim_ring_buffer(uint64_t& r, uint64_t w) {
    if (w <= r) return 0u;
    const size_t queued = static_cast<size_t>(std::min<uint64_t>(w - r, kRingCapFrames));
    if (queued <= kMaxBufferedFrames) {
        return 0u;
    }
    return storm::audio::storm_trim_ring_overrun(
        queued,
        48000,
        96,
        48,
        [&](size_t drop) {
            r += static_cast<uint64_t>(drop);
            ring_read.store(r, std::memory_order_release);
        }
    );
}

void AudioDsp::reset_wsola() {
    wsola_primed = false;
    wsola_in_count = 0;
    if (!wsola_ola.empty()) std::fill(wsola_ola.begin(), wsola_ola.end(), 0.0f);
    if (!wsola_ref.empty()) std::fill(wsola_ref.begin(), wsola_ref.end(), 0.0f);
}

float AudioDsp::compute_gain_target() const {
    if (rewind_active.load(std::memory_order_relaxed) ||
        ff_mute.load(std::memory_order_relaxed)) {
        return 0.0f;
    }
    const float ff = ff_mult.load(std::memory_order_relaxed);
    return (ff > 6.05f) ? 0.45f : 1.0f;
}

void AudioDsp::set_ff_multiplier(float mult) {
    if (!std::isfinite(mult)) mult = 1.0f;
    if (mult <= 0.0f) mult = 16.0f;
    const float clamped = std::clamp(mult, 0.25f, 16.0f);
    const float prev = ff_mult.exchange(clamped, std::memory_order_acq_rel);
    if (prev > 1.03f && clamped >= 0.97f && clamped <= 1.03f) {
        flush_on_ff_exit();
    }
}

void AudioDsp::set_ff_mute(bool mute) {
    const bool prev = ff_mute.exchange(mute, std::memory_order_acq_rel);
    if (mute && !prev) {
        clear_ring();
    }
}

void AudioDsp::set_rewind_active(bool active) {
    const bool prev = rewind_active.exchange(active, std::memory_order_acq_rel);
    if (prev == active) return;
    gain_cur = 0.0f;
    clear_ring();
}

void AudioDsp::set_buffer_fill_ratio(float ratio) {
    buffer_fill_ratio.store(std::clamp(ratio, 0.0f, 1.0f), std::memory_order_relaxed);
}

int AudioDsp::queued_frames() const {
    const uint64_t w = ring_write.load(std::memory_order_acquire);
    const uint64_t r = ring_read.load(std::memory_order_acquire);
    const uint64_t fl = flush_to_pos.load(std::memory_order_acquire);
    const uint64_t eff_r = (fl > r) ? fl : r;
    if (w <= eff_r) return 0;
    const uint64_t diff = w - eff_r;
    return static_cast<int>(std::min<uint64_t>(diff, kRingCapFrames));
}

void AudioDsp::ensure_capacity() {
    if (out_ring.size() != kRingCapFrames * 2u) {
        out_ring.assign(kRingCapFrames * 2u, 0);
        ring_read.store(0, std::memory_order_relaxed);
        ring_write.store(0, std::memory_order_relaxed);
        flush_to_pos.store(0, std::memory_order_relaxed);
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

void AudioDsp::emit_ring_frame(float l, float r, float gain_target) {
    if (gain_cur < gain_target) {
        gain_cur = std::min(gain_target, gain_cur + kGainStep);
    } else if (gain_cur > gain_target) {
        gain_cur = std::max(gain_target, gain_cur - kGainStep);
    }
    if (gain_cur <= 0.0f && gain_target <= 0.0f) {
        return;
    }
    const uint64_t w = ring_write.load(std::memory_order_relaxed);
    const uint64_t r_cur = ring_read.load(std::memory_order_acquire);
    const uint64_t fl = flush_to_pos.load(std::memory_order_relaxed);
    const uint64_t eff_r = (fl > r_cur) ? fl : r_cur;
    if (w >= eff_r && (w - eff_r) >= kRingCapFrames) {
        /* Ring full: drop newest sample rather than mutating consumer's ring_read */
        return;
    }
    int16_t* const ring = out_ring.data();
    const size_t slot = static_cast<size_t>(w & kRingMask) * 2u;
    ring[slot + 0u] = fast_clamp_s16(l * gain_cur);
    ring[slot + 1u] = fast_clamp_s16(r * gain_cur);
    ring_write.store(w + 1u, std::memory_order_release);
}

void AudioDsp::process_wsola(float speed_in, float gain_target) {
    if (wsola_in.size() < kWsolaInCap * 2u || wsola_hann.size() < kWsolaWinFrames ||
        wsola_ola.size() < kWsolaOverlap * 2u || wsola_ref.size() < kWsolaOverlap * 2u) {
        return;
    }
    wsola_in_count = std::min(wsola_in_count, kWsolaInCap);

    const float speed = std::clamp(speed_in, 0.25f, 8.0f);
    const size_t ha = std::max<size_t>(
        16u,
        static_cast<size_t>(std::lround(static_cast<double>(kWsolaOverlap) * static_cast<double>(speed))));

    if (!wsola_primed) {
        if (wsola_in_count < kWsolaWinFrames + kWsolaOverlap) {
            return;
        }
        for (size_t i = 0; i < kWsolaOverlap; ++i) {
            emit_ring_frame(wsola_in[i * 2u + 0u], wsola_in[i * 2u + 1u], gain_target);
            const float w_fall = wsola_hann[kWsolaOverlap + i];
            const size_t ref_idx = kWsolaOverlap + i;
            wsola_ola[i * 2u + 0u] = wsola_in[ref_idx * 2u + 0u] * w_fall;
            wsola_ola[i * 2u + 1u] = wsola_in[ref_idx * 2u + 1u] * w_fall;
            wsola_ref[i * 2u + 0u] = wsola_in[ref_idx * 2u + 0u];
            wsola_ref[i * 2u + 1u] = wsola_in[ref_idx * 2u + 1u];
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
        const ptrdiff_t min_off = -static_cast<ptrdiff_t>(std::min(base, kWsolaSearch));
        const size_t room_after_base = (wsola_in_count >= base + kWsolaWinFrames)
            ? (wsola_in_count - (base + kWsolaWinFrames))
            : 0u;
        const ptrdiff_t max_off = static_cast<ptrdiff_t>(std::min(room_after_base, kWsolaSearch));
        if (min_off > max_off) break;

        ptrdiff_t best_off = 0;
        if (best_off < min_off || best_off > max_off) best_off = min_off;
        double best_score = -1.0e30;

        auto corr_score = [&](ptrdiff_t off) -> double {
            const size_t cand = static_cast<size_t>(static_cast<ptrdiff_t>(base) + off);
            if (cand + kWsolaWinFrames > wsola_in_count) return -1.0e30;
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

        for (ptrdiff_t off = min_off; off <= max_off; off += 4) {
            const double sc = corr_score(off);
            if (sc > best_score) {
                best_score = sc;
                best_off = off;
            }
        }
        const ptrdiff_t refine_lo = std::max(min_off, best_off - 3);
        const ptrdiff_t refine_hi = std::min(max_off, best_off + 3);
        for (ptrdiff_t off = refine_lo; off <= refine_hi; ++off) {
            const double sc = corr_score(off);
            if (sc > best_score) {
                best_score = sc;
                best_off = off;
            }
        }

        const size_t best_pos = static_cast<size_t>(static_cast<ptrdiff_t>(base) + best_off);
        if (best_pos + kWsolaWinFrames > wsola_in_count) break;

        for (size_t i = 0; i < kWsolaOverlap; ++i) {
            const float w_rise = wsola_hann[i];
            const float out_l = wsola_ola[i * 2u + 0u] + wsola_in[(best_pos + i) * 2u + 0u] * w_rise;
            const float out_r = wsola_ola[i * 2u + 1u] + wsola_in[(best_pos + i) * 2u + 1u] * w_rise;
            emit_ring_frame(out_l, out_r, gain_target);
        }
        for (size_t i = 0; i < kWsolaOverlap; ++i) {
            const float w_fall = wsola_hann[kWsolaOverlap + i];
            const size_t src_idx = best_pos + kWsolaOverlap + i;
            wsola_ola[i * 2u + 0u] = wsola_in[src_idx * 2u + 0u] * w_fall;
            wsola_ola[i * 2u + 1u] = wsola_in[src_idx * 2u + 1u] * w_fall;
            wsola_ref[i * 2u + 0u] = wsola_in[src_idx * 2u + 0u];
            wsola_ref[i * 2u + 1u] = wsola_in[src_idx * 2u + 1u];
        }

        /* Strictly bounded advance so > 2x (3x/4x) never underflows or overruns memmove */
        const size_t max_adv = (wsola_in_count > kWsolaSearch) ? (wsola_in_count - kWsolaSearch) : 0u;
        const size_t adv = std::min(ha, max_adv);
        if (adv == 0 || adv > wsola_in_count) break;
        const size_t rem = wsola_in_count - adv;
        if (rem > 0) {
            std::memmove(wsola_in.data(), wsola_in.data() + adv * 2u, rem * 2u * sizeof(float));
        }
        wsola_in_count = rem;
    }
}

void AudioDsp::push_source_frames(const int16_t* src_interleaved, int src_frames,
                                  double src_rate, const StormGrafxAudioConfig& cfg) {
    if (!src_interleaved || src_frames <= 0) return;
    if (rewind_active.load(std::memory_order_acquire)) return;

    const float cur_ff = ff_mult.load(std::memory_order_relaxed);
    const bool cur_mute = ff_mute.load(std::memory_order_relaxed);
    const float gain_target = compute_gain_target();

    const double dst_rate = (cfg.target_sample_rate > 0) ? static_cast<double>(cfg.target_sample_rate) : 48000.0;
    panorama_sample_rate_hz.store(static_cast<float>(dst_rate), std::memory_order_relaxed);
    double drc_adj = 1.0;
    if (cfg.dynamic_rate_control && cur_ff <= 1.03f) {
        const double max_skew = std::clamp(static_cast<double>(cfg.drc_max_skew), 0.0, 0.05);
        const float ext = buffer_fill_ratio.load(std::memory_order_relaxed);
        double fill_ratio;
        if (ext >= 0.0f) {
            fill_ratio = static_cast<double>(ext);
        } else {
            const double drc_span = std::max(1024.0, dst_rate * 0.064);
            fill_ratio = std::clamp(static_cast<double>(queued_frames()) / drc_span, 0.0, 1.0);
        }
        const double err = fill_ratio - 0.5;
        drc_adj = 1.0 + err * 2.0 * max_skew;
    }
    const double safe_src_rate = (src_rate > 1000.0 && src_rate < 400000.0) ? src_rate : dst_rate;
    const float step = std::clamp(static_cast<float>((safe_src_rate * drc_adj) / dst_rate), 0.05f, 16.0f);
    const float master = std::clamp(cfg.master_volume, 0.0f, 2.0f);
    const int hp_mode = cfg.highpass_mode;
    const int interp_mode = cfg.interp_mode;
    const float hp_alpha = (hp_mode == STORM_AUDIO_HIGHPASS_ACCURATE) ? 0.9958f : 0.9992f;
    const float one_minus_hp = 1.0f - hp_alpha;

    ensure_capacity();
    if (cur_ff > 6.05f && !cur_mute && queued_frames() >= static_cast<int>(kMaxBufferedFrames)) {
        return;
    }
    const bool use_wsola = ((cur_ff <= 0.97f || cur_ff >= 1.03f) && !cur_mute);
    const bool ff_muted = cur_mute;

    if (use_wsola != last_use_wsola) {
        reset_wsola();
        last_use_wsola = use_wsola;
    }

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
                    emit_ring_frame(out_l, out_r, gain_target);
                }
            } else if (use_wsola) {
                if (wsola_in_count >= kWsolaInCap) {
                    const size_t desired_drop = kWsolaInCap / 2u;
                    const size_t drop = std::min(desired_drop, wsola_in_count);
                    const size_t rem = wsola_in_count - drop;
                    if (rem > 0) {
                        std::memmove(wsola_in.data(), wsola_in.data() + drop * 2u, rem * 2u * sizeof(float));
                    }
                    wsola_in_count = rem;
                }
                wsola_in[wsola_in_count * 2u + 0u] = out_l;
                wsola_in[wsola_in_count * 2u + 1u] = out_r;
                ++wsola_in_count;
            } else {
                emit_ring_frame(out_l, out_r, gain_target);
            }
            frac_pos += step;
        }
        frac_pos -= 1.0f;
    }

    if (use_wsola) {
        process_wsola(cur_ff, gain_target);
    }
}

int AudioDsp::read_frames(int16_t* dst_interleaved, int max_frames) {
    if (!dst_interleaved || max_frames <= 0 || out_ring.size() < kRingCapFrames * 2u) return 0;

    uint64_t r = ring_read.load(std::memory_order_relaxed);
    const uint64_t fl = flush_to_pos.load(std::memory_order_acquire);
    if (fl > r) {
        r = fl;
        ring_read.store(r, std::memory_order_release);
    }
    const uint64_t w = ring_write.load(std::memory_order_acquire);
    if (w <= r) return 0;
    trim_ring_buffer(r, w);
    if (w <= r) return 0;

    const uint64_t avail = std::min<uint64_t>(w - r, kRingCapFrames);
    const size_t to_read = static_cast<size_t>(std::min<uint64_t>(static_cast<uint64_t>(max_frames), avail));
    if (to_read == 0) return 0;

    const size_t r_idx = static_cast<size_t>(r & kRingMask);
    const size_t first_chunk = std::min(to_read, kRingCapFrames - r_idx);
    std::memcpy(dst_interleaved, out_ring.data() + r_idx * 2u, first_chunk * 2u * sizeof(int16_t));
    if (to_read > first_chunk) {
        const size_t second_chunk = to_read - first_chunk;
        std::memcpy(dst_interleaved + first_chunk * 2u, out_ring.data(), second_chunk * 2u * sizeof(int16_t));
    }
    ring_read.store(r + to_read, std::memory_order_release);
    const int pano_level = stereo_panorama_level.load(std::memory_order_acquire);
    const float pano_sr = panorama_sample_rate_hz.load(std::memory_order_relaxed);
    panorama_state.set_sample_rate(pano_sr);
    if (pano_level > 0) {
        storm::audio::storm_apply_stereo_panorama_s16(
            dst_interleaved,
            to_read,
            pano_level,
            panorama_state,
            pano_sr,
            true
        );
    }
    return static_cast<int>(to_read);
}

} // namespace storm
