/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

#define LOG_TAG "lineage-health-a10s"

#include "ChargingControl.h"

#include <aidl/vendor/lineage/health/ChargingControlSupportedMode.h>
#include <android-base/file.h>
#include <android-base/logging.h>

#include <cstdio>
#include <string>

namespace aidl::vendor::lineage::health {

// WHY not LineageOS's own service: it goes into the vendor partition, and our vendor is a
// ready image. It also compares the whole content of the node, and this one has two numbers.
//
// "<no USB limit> <stop charging>" (drivers/power/supply/mtk_charger.c). Stopping switches off
// the charging half of the charger chip; the other half still powers the phone, so this is a
// bypass and not an unplugged cable.
static constexpr char kNode[] = "/proc/mtk_battery_cmd/current_cmd";

static ndk::ScopedAStatus unsupported() {
    return ndk::ScopedAStatus::fromExceptionCode(EX_UNSUPPORTED_OPERATION);
}

ndk::ScopedAStatus ChargingControl::getChargingEnabled(bool* _aidl_return) {
    std::string content;
    int unlimited, stopped;
    if (!android::base::ReadFileToString(kNode, &content) ||
        sscanf(content.c_str(), "%d %d", &unlimited, &stopped) != 2) {
        PLOG(ERROR) << "Can't read " << kNode << ": '" << content << "'";
        return ndk::ScopedAStatus::fromExceptionCode(EX_ILLEGAL_STATE);
    }
    *_aidl_return = stopped == 0;
    return ndk::ScopedAStatus::ok();
}

ndk::ScopedAStatus ChargingControl::setChargingEnabled(bool enabled) {
    if (!android::base::WriteStringToFile(enabled ? "0 0" : "0 1", kNode)) {
        PLOG(ERROR) << "Can't write " << kNode;
        return ndk::ScopedAStatus::fromExceptionCode(EX_ILLEGAL_STATE);
    }
    return ndk::ScopedAStatus::ok();
}

ndk::ScopedAStatus ChargingControl::getSupportedMode(int32_t* _aidl_return) {
    *_aidl_return = static_cast<int32_t>(ChargingControlSupportedMode::TOGGLE) |
                    static_cast<int32_t>(ChargingControlSupportedMode::BYPASS);
    return ndk::ScopedAStatus::ok();
}

ndk::ScopedAStatus ChargingControl::setChargingDeadline(int64_t /* deadline */) {
    return unsupported();
}

ndk::ScopedAStatus ChargingControl::getChargingDeadline(int64_t* /* _aidl_return */) {
    return unsupported();
}

ndk::ScopedAStatus ChargingControl::getChargingLimit(ChargingLimitInfo* /* _aidl_return */) {
    return unsupported();
}

ndk::ScopedAStatus ChargingControl::setChargingLimit(const ChargingLimitInfo& /* limit */) {
    return unsupported();
}

}  // namespace aidl::vendor::lineage::health
