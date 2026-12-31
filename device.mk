#
# SPDX-FileCopyrightText: The LineageOS Project
# SPDX-License-Identifier: Apache-2.0
#

LOCAL_PATH := device/samsung/a10s

# OTA
AB_OTA_UPDATER := false

# Treble. The vendor is an Android 11 one and needs its VNDK libraries. They come from
# prebuilts/vndk/v30, which LineageOS 23.2 no longer has (manifests/a10s.xml adds it).
PRODUCT_EXTRA_VNDK_VERSIONS := 30
PRODUCT_USE_DYNAMIC_PARTITIONS := false
PRODUCT_OTA_ENFORCE_VINTF_KERNEL_REQUIREMENTS := false
PRODUCT_ENABLE_UFFD_GC := false

# /product and /system_ext are folders in /system. Keep init from mounting Samsung's
# product partition over them, the kernel's device tree still lists it.
PRODUCT_PACKAGES += \
    gsi_skip_mount.cfg

# Audio
TARGET_EXCLUDES_AUDIOFX := true

# Bluetooth audio: the system side HAL (sysbta) and its audio policy
PRODUCT_PACKAGES += \
    android.hardware.bluetooth.audio-service-system \
    audio.sysbta.default

PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/bluetooth/audio/config/sysbta_audio_policy_configuration.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/sysbta_audio_policy_configuration.xml \
    $(LOCAL_PATH)/bluetooth/audio/config/sysbta_audio_policy_configuration_7_0.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/sysbta_audio_policy_configuration_7_0.xml

# Display
PRODUCT_AAPT_CONFIG := normal
PRODUCT_AAPT_PREF_CONFIG := xhdpi

# GMS
TARGET_USES_MINI_GAPPS := true

# Init, and the swap sizes it picks from (Settings > System > Performance > Memory): one fstab
# per compressed RAM size (percent) and size of swap to storage (MB)
PRODUCT_PACKAGES += \
    init.a10s.rc

PRODUCT_COPY_FILES += \
    $(foreach z,25 50 75 100,$(foreach w,0 512 1024 2048, \
        $(LOCAL_PATH)/configs/zram/fstab.zram$(z)_wb$(w):$(TARGET_COPY_OUT_SYSTEM_EXT)/etc/a10s/fstab.zram$(z)_wb$(w)))

# Lock screen styles: CaveArt, plus Vector and NeoZygisk for the switch in Settings (caveart/)
PRODUCT_PACKAGES += \
    CaveArt

# Settings pages: Performance with Game Mode and Memory, Charging, Battery health, Extreme
# Charging Mode, Screen colours, Dolby Atmos and the CaveArt switch, as on the A phones
PRODUCT_PACKAGES += \
    A10sParts \
    a10s_perf \
    vendor.lineage.health-service.a10s

# Overlays
PRODUCT_PACKAGES += \
    FrameworksResOverlay_JDM_A10s \
    SystemUIOverlay_JDM_A10s \
    TetheringConfigOverlay \
    WifiOverlay

# Permissions the vendor doesn't declare itself
PRODUCT_COPY_FILES += \
    frameworks/native/data/etc/android.hardware.fingerprint.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/permissions/android.hardware.fingerprint.xml \
    frameworks/native/data/etc/android.hardware.telephony.gsm.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/permissions/android.hardware.telephony.gsm.xml \
    frameworks/native/data/etc/android.hardware.telephony.ims.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/permissions/android.hardware.telephony.ims.xml \
    frameworks/native/data/etc/android.hardware.bluetooth.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/permissions/android.hardware.bluetooth.xml \
    frameworks/native/data/etc/android.hardware.bluetooth_le.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/permissions/android.hardware.bluetooth_le.xml \
    frameworks/native/data/etc/android.hardware.usb.host.xml:$(TARGET_COPY_OUT_SYSTEM)/etc/permissions/android.hardware.usb.host.xml

# Recovery
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/recovery/init.recovery.mt6762.rc:$(TARGET_COPY_OUT_RECOVERY)/root/init.recovery.mt6762.rc \
    $(LOCAL_PATH)/recovery/init.recovery.mt6765.rc:$(TARGET_COPY_OUT_RECOVERY)/root/init.recovery.mt6765.rc

# Soong namespaces. deprecated-ota has the updater for phones without A/B partitions.
PRODUCT_SOONG_NAMESPACES += \
    $(LOCAL_PATH) \
    bootable/deprecated-ota

# Vibrator: Android 16 only talks to an AIDL service, the vendor only has a HIDL one
PRODUCT_PACKAGES += \
    android.hardware.vibrator-service.a10s

# Files laid over the ready vendor image: Dolby and the swap setup
include $(LOCAL_PATH)/vendor_overlay.mk
