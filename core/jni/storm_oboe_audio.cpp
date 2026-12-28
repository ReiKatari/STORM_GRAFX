#ifdef ANDROID

#include <oboe/Oboe.h>
#include <oboe/OboeExtensions.h>
#include <sys/system_properties.h>
#include "storm_grafx_core.h"
#include "storm_internal.hpp"
#include "StormAudioStereoPanorama.hpp"
#include <algorithm>
#include <atomic>
#include <cctype>
#include <mutex>
#include <string>
#include <vector>

namespace storm {

namespace {

inline bool contains_icase(const std::string& hay, const char* needle) {
    if (!needle || !*needle) return false;
    std::string h = hay;
    for (char& ch : h) ch = static_cast<char>(std::tolower(static_cast<unsigned char>(ch)));
    std::string n(needle);
    for (char& ch : n) ch = static_cast<char>(std::tolower(static_cast<unsigned char>(ch)));
    return h.find(n) != std::string::npos;
}

inline std::string read_sys_prop(const char* name) {
    char buf[PROP_VALUE_MAX + 1] = {};
    const int len = __system_property_get(name, buf);
    return (len > 0) ? std::string(buf, static_cast<size_t>(len)) : std::string();
}

inline void detect_device_audio_quirks(bool& out_is_mtk, bool& out_is_low_end_or_mali) {
    const std::string hw = read_sys_prop("ro.hardware");
    const std::string board = read_sys_prop("ro.board.platform");
    const std::string soc = read_sys_prop("ro.soc.manufacturer");
    const std::string gpu = read_sys_prop("ro.hardware.egl");
    const std::string merged = hw + " " + board + " " + soc + " " + gpu;
    out_is_mtk = contains_icase(merged, "mt") || contains_icase(merged, "mediatek") || contains_icase(merged, "helio") || contains_icase(merged, "dimensity");
    out_is_low_end_or_mali = out_is_mtk || contains_icase(merged, "mali") || contains_icase(merged, "exynos");
}

} // namespace

class OboeAudioEngine : public oboe::AudioStreamDataCallback, public oboe::AudioStreamErrorCallback {
public:
    bool start(StormGrafxContext* ctx, int sample_rate = 48000, int latency_ms = 40) {
        std::lock_guard<std::mutex> lock(mu_);
        stop_locked();
        ctx_.store(ctx, std::memory_order_release);
        sample_rate_ = (sample_rate > 0) ? std::clamp(sample_rate, 22050, 96000) : 48000;
        latency_ms_ = (latency_ms > 0) ? std::clamp(latency_ms, 4, 200) : 40;
        return open_and_start_locked();
    }

    void stop() {
        std::lock_guard<std::mutex> lock(mu_);
        stop_locked();
    }

    void set_paused(bool paused) {
        paused_.store(paused, std::memory_order_release);
    }

    std::atomic<int32_t> pending_buf_frames_{0};

    void apply_pending_buffer_size_non_rt() {
        const int32_t req = pending_buf_frames_.exchange(0, std::memory_order_acq_rel);
        if (req <= 0) return;
        std::unique_lock<std::mutex> lock(mu_, std::try_to_lock);
        if (!lock.owns_lock() || !stream_ || !running_.load(std::memory_order_acquire)) {
            pending_buf_frames_.store(req, std::memory_order_release);
            return;
        }
        auto res = stream_->setBufferSizeInFrames(req);
        if (res) {
            current_buf_frames_ = res.value();
        }
    }

    oboe::DataCallbackResult onAudioReady(oboe::AudioStream* stream, void* audioData, int32_t numFrames) override {
        (void)stream;
        auto* dst = static_cast<int16_t*>(audioData);
        StormGrafxContext* ctx = ctx_.load(std::memory_order_acquire);
        if (!running_.load(std::memory_order_acquire) || paused_.load(std::memory_order_acquire) || !ctx) {
            std::fill_n(dst, numFrames * 2, int16_t(0));
            return oboe::DataCallbackResult::Continue;
        }
        /* Lock-free SPSC read, queue query, and DRC feedback: zero mutex on RT audio thread */
        int got = storm_grafx_read_audio(ctx, dst, numFrames);
        if (got < numFrames) {
            std::fill(dst + got * 2, dst + numFrames * 2, int16_t(0));
        }
        const int queued = storm_grafx_get_audio_queued_frames(ctx);
        const int target_frames = std::max<int>(
            target_queue_frames_.load(std::memory_order_relaxed), numFrames * 2);
        const float fill_ratio = std::clamp(
            static_cast<float>(queued) / static_cast<float>(target_frames * 2), 0.0f, 1.0f);
        storm_grafx_set_audio_buffer_level(ctx, fill_ratio);
        if (stream && ((callback_tick_++ & 15u) == 0u)) {
            auto xr = stream->getXRunCount();
            if (xr) {
                const int32_t safe_frames = underrun_guard_.update_and_compute_frames(
                    latency_ms_,
                    actual_rate_,
                    frames_per_burst_,
                    is_low_end_or_mali_,
                    xr.value()
                );
                const int32_t target = std::clamp(safe_frames, frames_per_burst_ * 2, buffer_cap_);
                if (target != current_buf_frames_) {
                    pending_buf_frames_.store(target, std::memory_order_release);
                    current_buf_frames_ = target;
                }
            }
        }
        return oboe::DataCallbackResult::Continue;
    }

    void onErrorAfterClose(oboe::AudioStream* stream, oboe::Result error) override {
        (void)stream;
        (void)error;
        std::lock_guard<std::mutex> lock(mu_);
        if (!running_.load(std::memory_order_acquire) || !ctx_.load(std::memory_order_acquire)) {
            return;
        }
        stream_.reset();
        open_and_start_locked();
    }

private:
    bool open_and_start_locked() {
        bool is_mtk = false;
        detect_device_audio_quirks(is_mtk, is_low_end_or_mali_);
        if (is_mtk) {
            oboe::OboeExtensions::setMMapEnabled(false);
        }
        underrun_guard_ = {};
        callback_tick_ = 0;

        auto try_open = [&](oboe::AudioApi api, oboe::PerformanceMode perf) -> bool {
            oboe::AudioStreamBuilder builder;
            builder.setDirection(oboe::Direction::Output)
                   ->setAudioApi(api)
                   ->setPerformanceMode(perf)
                   ->setSharingMode(oboe::SharingMode::Shared)
                   ->setFormat(oboe::AudioFormat::I16)
                   ->setChannelCount(oboe::ChannelCount::Stereo)
                   ->setSampleRate(sample_rate_)
                   ->setDataCallback(this)
                   ->setErrorCallback(this);
            oboe::Result res = builder.openStream(stream_);
            if (res != oboe::Result::OK || !stream_) {
                return false;
            }
            const int actual_rate = (stream_->getSampleRate() > 0) ? stream_->getSampleRate() : sample_rate_;
            const int32_t burst = std::max<int32_t>(stream_->getFramesPerBurst(), 64);
            const int32_t cap = std::max<int32_t>(stream_->getBufferCapacityInFrames(), burst * 2);
            actual_rate_ = actual_rate;
            frames_per_burst_ = burst;
            buffer_cap_ = cap;
            const int32_t safe_frames = storm::audio::storm_compute_safe_oboe_buffer_frames(
                latency_ms_, actual_rate, burst, is_low_end_or_mali_, 0);
            const int32_t buf_frames = std::clamp(safe_frames, std::min(burst * 2, cap), cap);
            auto sz_res = stream_->setBufferSizeInFrames(buf_frames);
            current_buf_frames_ = sz_res ? sz_res.value() : buf_frames;
            target_queue_frames_.store(std::max<int>(buf_frames, burst * 2), std::memory_order_release);

            if (StormGrafxContext* ctx = ctx_.load(std::memory_order_acquire)) {
                storm::sync_audio_sample_rate(ctx, actual_rate);
            }

            res = stream_->requestStart();
            if (res != oboe::Result::OK) {
                stream_->close();
                stream_.reset();
                return false;
            }
            return true;
        };

        bool opened = try_open(oboe::AudioApi::Unspecified, oboe::PerformanceMode::LowLatency);
        if (!opened) {
            opened = try_open(oboe::AudioApi::Unspecified, oboe::PerformanceMode::None);
        }
        if (!opened) {
            // AAudio -> OpenSLES fallback for MTK / Android TV boxes
            opened = try_open(oboe::AudioApi::OpenSLES, oboe::PerformanceMode::LowLatency);
        }
        if (!opened) {
            opened = try_open(oboe::AudioApi::OpenSLES, oboe::PerformanceMode::None);
        }
        if (!opened) {
            return false;
        }
        paused_.store(false, std::memory_order_release);
        running_.store(true, std::memory_order_release);
        return true;
    }

    void stop_locked() {
        running_.store(false, std::memory_order_release);
        ctx_.store(nullptr, std::memory_order_release);
        if (stream_) {
            stream_->stop();
            stream_->close();
            stream_.reset();
        }
    }

    std::mutex mu_;
    std::shared_ptr<oboe::AudioStream> stream_;
    std::atomic<StormGrafxContext*> ctx_{nullptr};
    int sample_rate_ = 48000;
    int latency_ms_ = 40;
    int actual_rate_ = 48000;
    int32_t frames_per_burst_ = 192;
    int32_t buffer_cap_ = 4096;
    int32_t current_buf_frames_ = 0;
    bool is_low_end_or_mali_ = false;
    uint32_t callback_tick_ = 0;
    storm::audio::StormOboeUnderrunGuard underrun_guard_;
    std::atomic<int> target_queue_frames_{2048};
    std::atomic<bool> running_{false};
    std::atomic<bool> paused_{false};
};

static OboeAudioEngine g_oboe;

bool android_audio_start(StormGrafxContext* ctx) { return g_oboe.start(ctx, 48000, 40); }
bool android_audio_start_config(StormGrafxContext* ctx, int sample_rate, int latency_ms) {
    return g_oboe.start(ctx, sample_rate, latency_ms);
}
void android_audio_stop() { g_oboe.stop(); }
void android_audio_pause(bool paused) { g_oboe.set_paused(paused); }
void android_audio_poll_xrun_recovery() { g_oboe.apply_pending_buffer_size_non_rt(); }

} // namespace storm

#endif // ANDROID
