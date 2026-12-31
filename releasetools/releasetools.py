#
# SPDX-FileCopyrightText: The LineageOS Project
# SPDX-License-Identifier: Apache-2.0
#

"""Puts the ready vendor image in the ROM zip and checks the phone before anything is written."""

import os

import common
import images
import non_ab_ota

# The build system only expects a recovery patch or a recovery image in a vendor partition that
# it builds itself. Ours is a ready image (docs/VENDOR.md), so there is none, and the zip step
# would stop at "assert HasRecoveryPatch". The ROM doesn't touch the recovery partition, so
# nothing is missing.
non_ab_ota.HasRecoveryPatch = lambda *args, **kwargs: True

# Runs in the recovery, before the first partition is written. The ROM brings its own vendor
# files, but the bootloader, the modem and the TEE stay those of the installed firmware. This
# ROM is made for the Android 11 ones, and A107FXXS8CWD3 is the last of them. The letter after
# the bootloader number tells the Android version: A107FXXU8BUF1 is 10, A107FXXS8CWD3 is 11.
FIRMWARE_CHECK = r"""#!/sbin/sh
bl=$(getprop ro.boot.bootloader)
[ -n "$bl" ] || bl=$(getprop ro.bootloader)
case "$bl" in
    "") exit 2 ;;
    A107F????[C-Z]*) exit 0 ;;
    A107F*) exit 1 ;;
esac
exit 2
"""


def FullOTA_GetBlockDifferences(info):
  # The zip step looks for the files of a vendor that was built here and doesn't see a ready
  # image, so without this the zip would leave the old /vendor on the phone.
  vendor = os.path.join(info.input_tmp, "IMAGES", "vendor.img")
  if not os.path.exists(vendor):
    print("a10s: no vendor image, the zip leaves /vendor alone")
    return []
  return [common.BlockDifference("vendor", images.FileImage(vendor))]


def FullOTA_InstallBegin(info):
  common.ZipWriteStr(info.output_zip, "install/bin/a10s_firmware.sh",
                     FIRMWARE_CHECK)
  info.script.AppendExtra(
      'package_extract_file("install/bin/a10s_firmware.sh", "/tmp/a10s_firmware.sh");\n'
      'set_metadata("/tmp/a10s_firmware.sh", "uid", 0, "gid", 0, "mode", 0755);\n'
      'if run_program("/tmp/a10s_firmware.sh") == "256" then\n'
      '  abort("This ROM needs the Android 11 firmware (A107FXXS8CWD3). '
      'Flash it with Odin first.");\n'
      'endif;')
