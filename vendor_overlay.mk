#
# SPDX-FileCopyrightText: The LineageOS Project
# SPDX-License-Identifier: Apache-2.0
#

# Files that have to be in /vendor. Our vendor is a ready image, so Android lays them over it:
# at every start each folder in /product/vendor_overlay/<VNDK version> goes over the folder of
# the same name in /vendor (system/core/fs_mgr/fs_mgr_vendor_overlay.cpp). The image itself
# stays as it is.
#
#  - Dolby Atmos (DAX3), the same files as on the A phones. The effect loads into the vendor's
#    audio HAL. A10sParts drives it from Settings > Sound & vibration > Dolby Atmos.
#    audio_effects.xml is the vendor's with the two Dolby effects added. libswdap.so and
#    dax-default.xml take the place of Samsung's, which nothing uses here.
#  - fstab.enableswap: emptied, init.a10s.rc turns swap on.
A10S_VENDOR_OVERLAY := $(LOCAL_PATH)/vendor_overlay
PRODUCT_COPY_FILES += \
    $(foreach f,$(patsubst $(A10S_VENDOR_OVERLAY)/%,%,$(shell find $(A10S_VENDOR_OVERLAY) -type f)), \
        $(A10S_VENDOR_OVERLAY)/$(f):$(TARGET_COPY_OUT_PRODUCT)/vendor_overlay/30/$(f)) \
    $(LOCAL_PATH)/init/a10s_dolby.rc:$(TARGET_COPY_OUT_SYSTEM_EXT)/etc/init/a10s_dolby.rc
