# The extra settings

The pages the Exynos7885 Galaxy A phones have on Android 16, with the same Android 16 design, changed for the A10s hardware. The app is `A10sParts/`, it started as a copy of their ExynosParts (`lineage-23.2`).

| Where in Settings | What | How it works on the A10s |
|---|---|---|
| System > Performance | Profiles Stock, Light, Smooth, Fast and Max | Clock floors while the screen is touched, `perf/a10s_perf.cpp` |
| System > Performance > Game Mode | Game list, level and the panel over a running game | The same service keeps the floors up while the game is open |
| System > Performance > Memory | Compressed RAM and swap to storage | One fstab per choice in `configs/zram/`, picked by `init/init.a10s.rc` |
| Battery > Charging optimisation | Bypass charging and charging control | `/proc/mtk_battery_cmd/current_cmd`, `health/` for LineageOS' charging control |
| Battery > Battery health | Measured health and capacity | The fuel gauge's own counters, against 4000 mAh |
| Battery > Extreme Charging Mode | Closes apps, holds jobs back and shows it on the lock screen | Patches in `frameworks/base` |
| Display > Screen colours | Natural, Standard, Cinema, Vivid | SurfaceFlinger's saturation. The A10s has no mDNIe |
| Display > Blur effects | Switches blur off | `product.prop` and a Settings patch |
| Display > Lock screen styles | CaveArt | `caveart/` |
| Sound & vibration > Dolby Atmos | Dolby DAX3 with equaliser | The A phones' files, laid over the vendor by `vendor_overlay.mk` |

Their Battery page copies the layout of Android 17. Here it keeps the one of Android 16, with three rows added. The app can draw both looks, `Ver.java` is set to Android 16.

## Left out, and why

- **Overclocking.** The kernel's highest steps are 2001 and 1500 MHz for the CPU and 650 MHz for the GPU. There is nothing above them to switch on, so Max only holds these.
- **Charging speed.** That row is there for phones with fast charging. This tree has no fast charge service, so the row hides itself.
- **Flashlight brightness.** The torch driver only knows on and off.
- **VoLTE.** It needs to be clear first that the SIM and calls work with this vendor.

## Clock floors

cpu0-3 are the fast cores (900 to 2001 MHz), cpu4-7 the slow ones (400 to 1500 MHz). `/proc/ppm/policy/hard_userlimit_min_cpu_freq` takes `<cluster> <kHz>`, `-1` for no floor, and cluster 0 is the fast one. The GPU floor is `/sys/kernel/ged/hal/custom_boost_gpu_freq`, a step number where 0 is the highest (650, 500, 400 MHz).

The vendor's power service only boosts app starts and the wake-up of the screen. It has nothing for touches, that's why the tree has its own service. It lets go 650 ms after the last touch.

| Profile | Fast cores | Slow cores | GPU |
|---|---|---|---|
| Light | 1351 MHz | 948 MHz | 400 MHz |
| Smooth (default) | 1484 MHz | 1102 MHz | 500 MHz |
| Fast | 1750 MHz | 1261 MHz | 650 MHz |
| Max | 2001 MHz | 1500 MHz | 650 MHz |

Stock sets no floor at all. A new profile starts with the next restart.

## Charging

`current_cmd` takes two numbers, `<no USB limit> <don't charge>`. `0 1` runs the phone from the charger without charging the battery. That was read in the driver, it still has to be tried on a phone.

## Memory

75 % compressed RAM is the default, as on the A10. `init.ago.rc` in the vendor would turn its own swap on before ours, so `vendor_overlay.mk` lays an empty `fstab.enableswap` over the vendor's.

## Dolby

The effect is loaded by the vendor's audio HAL, so its files have to be in `/vendor`. The vendor is a ready image. Android has a way for that: folders in `/product/vendor_overlay/30` go over the folders with the same name in `/vendor` at every start. If the overlay doesn't come up, the phone works as before, only without Dolby and with the vendor's swap size. To check it:

```
adb shell mount | grep overlay
adb shell ls -l /vendor/lib/soundfx/libswdap.so
```

## Not tested yet

None of this has run on an A10s. The app, the policy and the services were checked piece by piece, not in a full build.
