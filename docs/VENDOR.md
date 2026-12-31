# The vendor image

Samsung's A10s firmware is 32-bit. Its `/vendor` has 32-bit HALs and 32-bit graphics libraries, and only a few fingerprint files in `lib64`. A 64-bit system can't draw anything with it.

This tree uses the 64-bit Android 11 vendor that k98max made for Project Infinity X 3.9, with his permission. It is in [proprietary_vendor_samsung_a10s](https://github.com/Shaheddan/proprietary_vendor_samsung_a10s/tree/lineage-23.2), branch `lineage-23.2`, as one ready image. `vendor/samsung/a10s` unpacks it, `releasetools/releasetools.py` puts it in the ROM zip.

It says `A107FXXS8CWD3`, but it isn't Samsung's file set. Compared with the `A107FXXS8CWD3-RP1A.200720.012` branch of the vendor repo: 2036 files, 1118 of them exactly Samsung's, and 448 programs and libraries are 64-bit. Sizes in bytes:

| File in `/vendor/bin/hw` | Samsung CWD3 | This vendor |
|---|---|---|
| `android.hardware.graphics.composer@2.1-service` | 51852 (32-bit) | 76296 |
| `android.hardware.graphics.allocator@4.0-service-mediatek` | 15592 (32-bit) | 20120 |
| `android.hardware.health@2.1-service-samsung` | 40524 (32-bit) | 62456 |
| `vendor.samsung.hardware.light-service` | 30180 (32-bit) | 46736 |
| `android.hardware.gatekeeper@1.0-service` | 6724 (32-bit) | 6724 |
| `android.hardware.keymaster@3.0-service.trustonic` | 4960 (32-bit) | 4960 |

The older 64-bit files in the vendor repo (`lineage-17.1-arm64`) are Android 10 ones. This kernel has the Android 11 PowerVR driver, so they aren't a match for it.

## What it needs from the system

- **VNDK 30.** Every library its programs ask for is in the vendor itself, in `prebuilts/vndk/v30` or in the libraries Android 16 still gives to vendors. The only one missing is `libcam.hal3a.log.so`, and only four Sony camera libraries ask for it.
- **The `external/selinux` patches.** The phone joins the SELinux policy of the system and of this vendor at boot. With the 23.2 policy and an unpatched `secilc` that ends with "Problems processing genfscon rules", and init can't go on. With the patches it compiles.

## The ROM zip

The build system can copy a ready vendor image, but the zip step only knows a vendor that was built from files. It stops at `assert HasRecoveryPatch`, and even without that it leaves the vendor out of the zip. `releasetools.py` takes care of both.

Without the vendor repo the build still works, but the zip leaves `/vendor` as it is on the phone.
