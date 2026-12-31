/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

#define LOG_TAG "vibrator.a10s"

#include "Vibrator.h"

#include <android-base/file.h>
#include <android-base/logging.h>

#include <chrono>
#include <string>
#include <thread>

namespace aidl::android::hardware::vibrator {

static constexpr const char* kEnable = "/sys/class/timed_output/vibrator/enable";

// Times in ms. The motor needs about 20 ms to be felt at all (Samsung's service uses 20 for
// a click), so the short ones start there.
static constexpr int kTickMs = 20;
static constexpr int kClickMs = 25;
static constexpr int kHeavyClickMs = 40;

static ndk::ScopedAStatus unsupported() {
    return ndk::ScopedAStatus::fromExceptionCode(EX_UNSUPPORTED_OPERATION);
}

static ndk::ScopedAStatus run(int32_t ms) {
    if (!::android::base::WriteStringToFile(std::to_string(ms), kEnable)) {
        PLOG(ERROR) << "could not write " << ms << " to " << kEnable;
        return ndk::ScopedAStatus::fromExceptionCode(EX_SERVICE_SPECIFIC);
    }
    return ndk::ScopedAStatus::ok();
}

// The framework waits for this before it starts the next step of a pattern
static void notifyAfter(int32_t ms, const std::shared_ptr<IVibratorCallback>& callback) {
    if (callback == nullptr) return;
    std::thread([ms, callback] {
        std::this_thread::sleep_for(std::chrono::milliseconds(ms));
        if (!callback->onComplete().isOk()) LOG(WARNING) << "onComplete failed";
    }).detach();
}

ndk::ScopedAStatus Vibrator::getCapabilities(int32_t* _aidl_return) {
    *_aidl_return = IVibrator::CAP_ON_CALLBACK | IVibrator::CAP_PERFORM_CALLBACK;
    return ndk::ScopedAStatus::ok();
}

ndk::ScopedAStatus Vibrator::off() {
    return run(0);
}

ndk::ScopedAStatus Vibrator::on(int32_t timeoutMs,
                                const std::shared_ptr<IVibratorCallback>& callback) {
    if (timeoutMs < 0) return ndk::ScopedAStatus::fromExceptionCode(EX_ILLEGAL_ARGUMENT);
    ndk::ScopedAStatus status = run(timeoutMs);
    if (status.isOk()) notifyAfter(timeoutMs, callback);
    return status;
}

ndk::ScopedAStatus Vibrator::perform(Effect effect, EffectStrength strength,
                                     const std::shared_ptr<IVibratorCallback>& callback,
                                     int32_t* _aidl_return) {
    int32_t ms;
    switch (effect) {
        case Effect::TICK:
        case Effect::TEXTURE_TICK:
            ms = kTickMs;
            break;
        case Effect::CLICK:
            ms = kClickMs;
            break;
        case Effect::HEAVY_CLICK:
            ms = kHeavyClickMs;
            break;
        default:
            // the framework falls back to a pattern of its own
            return unsupported();
    }
    switch (strength) {
        case EffectStrength::LIGHT:
            break;
        case EffectStrength::MEDIUM:
            ms += 5;
            break;
        case EffectStrength::STRONG:
            ms += 10;
            break;
        default:
            return unsupported();
    }

    ndk::ScopedAStatus status = on(ms, callback);
    if (status.isOk()) *_aidl_return = ms;
    return status;
}

ndk::ScopedAStatus Vibrator::getSupportedEffects(std::vector<Effect>* _aidl_return) {
    *_aidl_return = {Effect::CLICK, Effect::TICK, Effect::TEXTURE_TICK, Effect::HEAVY_CLICK};
    return ndk::ScopedAStatus::ok();
}

ndk::ScopedAStatus Vibrator::setAmplitude(float /*amplitude*/) {
    return unsupported();
}

ndk::ScopedAStatus Vibrator::setExternalControl(bool /*enabled*/) {
    return unsupported();
}

ndk::ScopedAStatus Vibrator::getCompositionDelayMax(int32_t* /*_aidl_return*/) {
    return unsupported();
}

ndk::ScopedAStatus Vibrator::getCompositionSizeMax(int32_t* /*_aidl_return*/) {
    return unsupported();
}

ndk::ScopedAStatus Vibrator::getSupportedPrimitives(
        std::vector<CompositePrimitive>* /*_aidl_return*/) {
    return unsupported();
}

ndk::ScopedAStatus Vibrator::getPrimitiveDuration(
        CompositePrimitive /*primitive*/, int32_t* /*_aidl_return*/) {
    return unsupported();
}

ndk::ScopedAStatus Vibrator::compose(
        const std::vector<CompositeEffect>& /*composite*/,
        const std::shared_ptr<IVibratorCallback>& /*callback*/) {
    return unsupported();
}

ndk::ScopedAStatus Vibrator::getSupportedAlwaysOnEffects(std::vector<Effect>* /*_aidl_return*/) {
    return unsupported();
}

ndk::ScopedAStatus Vibrator::alwaysOnEnable(
        int32_t /*id*/, Effect /*effect*/, EffectStrength /*strength*/) {
    return unsupported();
}

ndk::ScopedAStatus Vibrator::alwaysOnDisable(int32_t /*id*/) {
    return unsupported();
}

ndk::ScopedAStatus Vibrator::getResonantFrequency(float* /*_aidl_return*/) {
    return unsupported();
}

ndk::ScopedAStatus Vibrator::getQFactor(float* /*_aidl_return*/) {
    return unsupported();
}

ndk::ScopedAStatus Vibrator::getFrequencyResolution(float* /*_aidl_return*/) {
    return unsupported();
}

ndk::ScopedAStatus Vibrator::getFrequencyMinimum(float* /*_aidl_return*/) {
    return unsupported();
}

ndk::ScopedAStatus Vibrator::getBandwidthAmplitudeMap(std::vector<float>* /*_aidl_return*/) {
    return unsupported();
}

ndk::ScopedAStatus Vibrator::getPwlePrimitiveDurationMax(int32_t* /*_aidl_return*/) {
    return unsupported();
}

ndk::ScopedAStatus Vibrator::getPwleCompositionSizeMax(int32_t* /*_aidl_return*/) {
    return unsupported();
}

ndk::ScopedAStatus Vibrator::getSupportedBraking(std::vector<Braking>* /*_aidl_return*/) {
    return unsupported();
}

ndk::ScopedAStatus Vibrator::composePwle(
        const std::vector<PrimitivePwle>& /*composite*/,
        const std::shared_ptr<IVibratorCallback>& /*callback*/) {
    return unsupported();
}

}  // namespace aidl::android::hardware::vibrator
