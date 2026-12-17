#ifdef ANDROID

#include <oboe/Oboe.h>
#include "storm_grafx_core.h"
#include "storm_internal.hpp"
#include <algorithm>
#include <atomic>
#include <mutex>
#include <vector>

namespace storm {

class OboeAudioEngine : public oboe::AudioStreamDataCallback, public oboe::AudioStreamErrorCallback {
public:
    bool start(StormGrafxContext* ctx, int sample_rate = 48000, int latency_ms = 40) {
        std::lock_guard<std::mutex> lock(mu_);
        stop_locked();
        ctx_.store(ctx, std::memory_order_release);
        sample_rate_ = (sample_rate > 0) ? std::clamp(sample_rate, 22050, 96000) : 48000;
        latency_ms_ = (latency_ms > 0) ? std::clamp(latency_ms, 10, 200) : 40;
        return open_and_start_locked();
    }

    void stop() {
        std::lock_guard<std::mutex> lock(mu_);
        stop_locked();
    }

    void set_paused(bool paused) {
        paused_.store(paused, std::memory_order_release);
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
        oboe::AudioStreamBuilder builder;
        builder.setDirection(oboe::Direction::Output)
               ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
               ->setSharingMode(oboe::SharingMode::Shared)
               ->setFormat(oboe::AudioFormat::I16)
               ->setChannelCount(oboe::ChannelCount::Stereo)
               ->setSampleRate(sample_rate_)
               ->setDataCallback(this)
               ->setErrorCallback(this);

        oboe::Result res = builder.openStream(stream_);
        if (res != oboe::Result::OK || !stream_) {
            builder.setPerformanceMode(oboe::PerformanceMode::None);
            res = builder.openStream(stream_);
            if (res != oboe::Result::OK || !stream_) return false;
        }

        const int actual_rate = (stream_->getSampleRate() > 0) ? stream_->getSampleRate() : sample_rate_;
        const int32_t burst = std::max<int32_t>(stream_->getFramesPerBurst(), 64);
        const int32_t cap = std::max<int32_t>(stream_->getBufferCapacityInFrames(), burst * 2);
        const int32_t desired_frames = (actual_rate * latency_ms_) / 1000;
        const int32_t buf_frames = std::clamp(desired_frames, burst * 2, cap);
        stream_->setBufferSizeInFrames(buf_frames);
        target_queue_frames_.store(std::max<int>(desired_frames, burst * 2), std::memory_order_release);

        if (StormGrafxContext* ctx = ctx_.load(std::memory_order_acquire)) {
            storm::sync_audio_sample_rate(ctx, actual_rate);
        }

        res = stream_->requestStart();
        if (res != oboe::Result::OK) {
            stream_->close();
            stream_.reset();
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

} // namespace storm

#endif // ANDROID
