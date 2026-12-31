#
# SPDX-FileCopyrightText: The LineageOS Project
# SPDX-License-Identifier: Apache-2.0
#

DEVICE_PATH := device/samsung/a10s

# Architecture
TARGET_ARCH := arm64
TARGET_ARCH_VARIANT := armv8-a
TARGET_CPU_ABI := arm64-v8a
TARGET_CPU_ABI2 :=
TARGET_CPU_VARIANT := cortex-a53

TARGET_2ND_ARCH := arm
TARGET_2ND_ARCH_VARIANT := armv8-a
TARGET_2ND_CPU_ABI := armeabi-v7a
TARGET_2ND_CPU_ABI2 := armeabi
TARGET_2ND_CPU_VARIANT := cortex-a53

# Assert
TARGET_OTA_ASSERT_DEVICE := a10s,a10sxx

# Boot image. The bootloader passes skip_initramfs, so the kernel mounts the system
# partition as root and runs its /init. bootimg.mk leaves the ramdisk out, like Samsung.
BOARD_BOOT_HEADER_VERSION := 2
BOARD_CUSTOM_BOOTIMG := true
BOARD_CUSTOM_BOOTIMG_MK := $(DEVICE_PATH)/bootimg.mk

BOARD_KERNEL_BASE := 0x40078000
BOARD_KERNEL_PAGESIZE := 2048
BOARD_KERNEL_CMDLINE := bootopt=64S3,32N2,64N2

BOARD_MKBOOTIMG_ARGS := --board SRPSD12A008
BOARD_MKBOOTIMG_ARGS += --kernel_offset 0x00008000
BOARD_MKBOOTIMG_ARGS += --ramdisk_offset 0x11a88000
BOARD_MKBOOTIMG_ARGS += --tags_offset 0x07808000
BOARD_MKBOOTIMG_ARGS += --dtb_offset 0x07808000
BOARD_MKBOOTIMG_ARGS += --header_version $(BOARD_BOOT_HEADER_VERSION)

# Kernel, built from source. The bootloader wants the dtb of boot.img in the same
# container format as dtbo.img, so both come from a mkdtboimg config.
TARGET_KERNEL_ARCH := arm64
TARGET_KERNEL_SOURCE := kernel/samsung/a10s
TARGET_KERNEL_CONFIG := lineage_defconfig
TARGET_KERNEL_CLANG_VERSION := 11.x
BOARD_KERNEL_IMAGE_NAME := Image.gz
BOARD_INCLUDE_DTB_IN_BOOTIMG := true
BOARD_DTB_CFG := $(DEVICE_PATH)/configs/kernel/dtb.cfg
BOARD_KERNEL_SEPARATED_DTBO := true
BOARD_DTBO_CFG := $(DEVICE_PATH)/configs/kernel/dtbo.cfg

# Partitions. No super partition on this phone. Everything of ours is in /system, because
# the product partition (432 MB) is too small; gsi_skip_mount.cfg keeps the old one unmounted.
BOARD_FLASH_BLOCK_SIZE := 131072
BOARD_BOOTIMAGE_PARTITION_SIZE := 33554432
BOARD_DTBOIMG_PARTITION_SIZE := 8388608
BOARD_SYSTEMIMAGE_PARTITION_SIZE := 3674210304
BOARD_SYSTEMIMAGE_FILE_SYSTEM_TYPE := ext4
BOARD_CACHEIMAGE_PARTITION_SIZE := 419430400
BOARD_CACHEIMAGE_FILE_SYSTEM_TYPE := ext4
TARGET_COPY_OUT_PRODUCT := system/product
TARGET_COPY_OUT_SYSTEM_EXT := system/system_ext
TARGET_COPY_OUT_VENDOR := vendor
BOARD_USES_METADATA_PARTITION := true
TARGET_USERIMAGES_USE_EXT4 := true
TARGET_USERIMAGES_USE_F2FS := true

# Mount points the vendor's init scripts expect in the root of /system
BOARD_ROOT_EXTRA_FOLDERS := efs
BOARD_ROOT_EXTRA_SYMLINKS := /mnt/vendor/persist:/persist

# Platform
TARGET_BOARD_PLATFORM := mt6765
TARGET_BOOTLOADER_BOARD_NAME := S96116AA1
TARGET_NO_BOOTLOADER := true

# Properties. product.prop is read last, so it wins over the vendor's build.prop.
TARGET_PRODUCT_PROP += $(DEVICE_PATH)/product.prop

# Recovery. Its size is only checked in bootimg.mk: the ROM zip doesn't flash it.
BOARD_INCLUDE_RECOVERY_DTBO := true
TARGET_RECOVERY_FSTAB := $(DEVICE_PATH)/recovery/recovery.fstab
TARGET_RECOVERY_PIXEL_FORMAT := RGBX_8888

# Releasetools
TARGET_RELEASETOOLS_EXTENSIONS := $(DEVICE_PATH)/releasetools

# ART: the userfaultfd garbage collector needs a 5.4 kernel
OVERRIDE_ENABLE_UFFD_GC := false

# SELinux
SELINUX_IGNORE_NEVERALLOWS := true
SYSTEM_EXT_PRIVATE_SEPOLICY_DIRS += $(DEVICE_PATH)/sepolicy/private

# Verified Boot is off, vbmeta on the phone has to be the disabled one
BOARD_AVB_ENABLE := false

# vendor_overlay.mk copies ready libraries, which the build only allows with this
BUILD_BROKEN_ELF_PREBUILT_PRODUCT_COPY_FILES := true

# Vendor. It is not built here: vendor/samsung/a10s brings a ready image and sets
# BOARD_PREBUILT_VENDORIMAGE. Samsung's own CWD3 vendor can't be used, see docs/VENDOR.md.
-include vendor/samsung/a10s/BoardConfigVendor.mk
ifeq ($(BOARD_PREBUILT_VENDORIMAGE),)
$(warning a10s: no vendor image in vendor/samsung/a10s, the ROM zip will leave /vendor alone)
endif
