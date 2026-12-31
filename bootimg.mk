#
# SPDX-FileCopyrightText: The LineageOS Project
# SPDX-License-Identifier: Apache-2.0
#

# boot.img the way Samsung makes it: no ramdisk, and SEANDROIDENFORCE at the end so the
# bootloader doesn't complain.
#
# The Android version and patch level in the header stay at 11 and 2023-03, those of the
# A107FXXS8CWD3 firmware. They are the values of the boot.img the screen lock is known to
# work with, and keymaster ties its keys to them, so they must not change with every build.
A10S_MKBOOTIMG_VERSION_ARGS := --os_version 11.0.0 --os_patch_level 2023-03

A10S_BOOTIMAGE_ARGS := $(filter-out --ramdisk $(INSTALLED_RAMDISK_TARGET),$(INTERNAL_BOOTIMAGE_ARGS))
A10S_BOOTIMAGE_FILES := $(filter-out $(INSTALLED_RAMDISK_TARGET),$(INTERNAL_BOOTIMAGE_FILES))

$(INSTALLED_BOOTIMAGE_TARGET): $(MKBOOTIMG) $(INSTALLED_KERNEL_TARGET) $(A10S_BOOTIMAGE_FILES)
	$(call pretty,"Target boot image: $@")
	$(hide) $(MKBOOTIMG) --kernel $(INSTALLED_KERNEL_TARGET) $(A10S_BOOTIMAGE_ARGS) $(A10S_MKBOOTIMG_VERSION_ARGS) $(BOARD_MKBOOTIMG_ARGS) --output $@
	$(hide) printf 'SEANDROIDENFORCE' >> $@
	$(call assert-max-image-size,$@,$(BOARD_BOOTIMAGE_PARTITION_SIZE))

# Only here because the zip is made with its fstab. The zip never writes the recovery
# partition, so a recovery that is too big for it is a warning and not an error.
A10S_RECOVERY_SIZE := 33554432

$(INSTALLED_RECOVERYIMAGE_TARGET): $(recoveryimage-deps)
	$(call pretty,"Target recovery image: $@")
	$(hide) $(MKBOOTIMG) $(INTERNAL_RECOVERYIMAGE_ARGS) $(A10S_MKBOOTIMG_VERSION_ARGS) $(BOARD_RECOVERY_MKBOOTIMG_ARGS) --output $@
	$(hide) printf 'SEANDROIDENFORCE' >> $@
	$(hide) size=$$(wc -c < $@); if [ $$size -gt $(A10S_RECOVERY_SIZE) ]; then \
	    echo "warning: recovery.img is $$size bytes, the partition has $(A10S_RECOVERY_SIZE)" >&2; fi
