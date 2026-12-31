# The vendor image

Samsung's A10s firmware is 32-bit. Its `/vendor` has 32-bit HALs and 32-bit graphics libraries, and only a few fingerprint files in `lib64`. A 64-bit system can't draw anything with it.

The Android 16 ROM the testers use (Project Infinity X 3.9) says `A107FXXS8CWD3` in its vendor properties, but its vendor isn't Samsung's. Sizes in bytes, checked against the `A107FXXS8CWD3` branch of the vendor repo:

| File in `/vendor/bin/hw` | Samsung CWD3 | Infinity X |
|---|---|---|
| `android.hardware.graphics.composer@2.1-service` | 51852 (32-bit) | 76296 |
| `android.hardware.graphics.allocator@4.0-service-mediatek` | 15592 (32-bit) | 20120 |
| `android.hardware.health@2.1-service-samsung` | 40524 (32-bit) | 62456 |
| `vendor.samsung.hardware.light-service` | 30180 (32-bit) | 46736 |
| `android.hardware.gatekeeper@1.0-service` | 6724 (32-bit) | 6724 |
| `android.hardware.keymaster@3.0-service.trustonic` | 4960 (32-bit) | 4960 |

It has a full 64-bit set of MediaTek's Android 11 HALs and PowerVR drivers next to Samsung's 32-bit TEE, fingerprint and audio parts.

The older 64-bit files in the vendor repo (`lineage-17.1-arm64`) are Android 10 ones. This kernel has the Android 11 PowerVR driver, so they aren't a match for it.

This tree is made for that 64-bit Android 11 vendor. `vendor/samsung/a10s/BoardConfigVendor.mk` has to set `BOARD_PREBUILT_VENDORIMAGE` to the image. Without it the build works, but the zip leaves `/vendor` as it is on the phone.
