# Samsung Galaxy A10s (SM-A107F), LineageOS 23.2

Device tree for Android 16 QPR2. Made from the `lineage-20` branch of this repo.

| | |
|---|---|
| SoC | MediaTek MT6762 (platform mt6765), 8x Cortex-A53, PowerVR GE8320 |
| Memory | 2 or 3 GB |
| Screen | 720x1520 |
| Firmware needed | Android 11, A107FXXS8CWD3 |
| Kernel | [4.19.325-eureka-next-cip137](https://github.com/Shaheddan/android_kernel_samsung_a10s/tree/lineage-23.2) |

## Build

1. Copy `manifests/a10s.xml` to `.repo/local_manifests/` and sync.
2. `bash device/samsung/a10s/patches/apply-patches.sh --check`, then the same without `--check`. The script gives every patched project its own branch, so a tree shared with other phones keeps their patches. `--back` returns to them.
3. `lunch lineage_a10s-bp4a-userdebug`, then `mka bacon`.

## Good to know

- `/product` and `/system_ext` are folders in `/system`. There is no super partition.
- `boot.img` has no ramdisk, `bootimg.mk` explains why.
- The vendor is a ready image from the [vendor repo](https://github.com/Shaheddan/proprietary_vendor_samsung_a10s/tree/lineage-23.2), see `docs/VENDOR.md`.
- `docs/BUG-NOTES.md` has everything found on real phones.
- `docs/SETTINGS.md` explains the extra settings: Performance, Charging, Screen colours, Dolby Atmos and so on.

## Credits

- hiratazx, k98max and the samsung-mt6765-devs for the trees and kernels before this one
- k98max for the 64-bit vendor from Project Infinity X
- TrebleDroid (Pierre-Hugues Husson, Peter Cai, Alberto Ponces) and MisterZtr for the patches that let Android 16 run on an old vendor
- shinichi-c for CaveArt, JingMatrix for Vector and NeoZygisk
