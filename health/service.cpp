/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

#define LOG_TAG "lineage-health-a10s"

#include "ChargingControl.h"

#include <android-base/logging.h>
#include <android/binder_manager.h>
#include <android/binder_process.h>

using aidl::vendor::lineage::health::ChargingControl;

int main() {
    ABinderProcess_setThreadPoolMaxThreadCount(0);
    std::shared_ptr<ChargingControl> control = ndk::SharedRefBase::make<ChargingControl>();

    const std::string instance = std::string(ChargingControl::descriptor) + "/default";
    binder_status_t status =
            AServiceManager_addService(control->asBinder().get(), instance.c_str());
    CHECK_EQ(status, STATUS_OK) << "could not register " << instance;

    ABinderProcess_joinThreadPool();
    return EXIT_FAILURE;  // should not be reached
}
