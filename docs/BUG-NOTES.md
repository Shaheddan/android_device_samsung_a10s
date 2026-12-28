# Galaxy A10s bug notes

What we found while testing other people's ROMs on real A10s phones (SM-A107F) in December 2026, and what this tree does about it. Update the status when a build confirms a fix.

| Bug | Cause | Status in this tree |
|---|---|---|
| No screen lock can be set | The TEE's storage folder is missing | Fixed in `rootdir/etc/init.a10s.tee.rc`, not built yet |
| Screen lock fails with keymaster error -26 | Not known | Open, only seen on LineageOS 20 with the 4.9 kernel |
| Fingerprint sensor doesn't answer | Kernel or firmware, not the driver and not the wiring | Should work with the 4.19 kernel and the Android 11 vendor, not built yet |
| Bluetooth devices pair but don't connect | No Bluetooth profile is switched on | Already set in `system.prop` |
| Bluetooth connects but has no sound | The vendor audio policy asks for a module Android 13 no longer has | Patches in `patches/lineage-20`, not built yet |
| File transfer (MTP) sometimes stops until a reboot | Not known | Open, test again on our own build |
| SIM, calls, SMS, mobile data | Not tested yet, but 4G signal was fine on LineageOS 20 | Open |

## Reference ROMs

**LineageOS 20** (`20.0-20240630-UNOFFICIAL-a10s`): has the bugs above. Kernel 4.9, Android 10 vendor files, `ro.crypto.state` is `unsupported`, 64-bit.

**Project Infinity X 3.9** (Android 16): the ROM where the fingerprint works. Kernel 4.19.325, Samsung's Android 11 vendor (CWD3), 64-bit. Use it as the reference. A difference from it shows where to look, it isn't automatically the fix.

## Firmware

This tree keeps Samsung's own vendor partition, so the phone has to be on the Android 11 firmware **A107FXXS8CWD3** before flashing.

The CWD3 bootloader passes `skip_initramfs` to the kernel. With the normal partition layout of this tree that is fine. A ROM with dynamic partitions needs the boot ramdisk, so its kernel has to ignore that option. GabrielNeugebauer's `android_kernel_samsung_a10s` has that change ("initramfs: Ignore skip_initramfs", dfac7c12bb77).

## Screen lock

Error on the phone: "Screen lock was already changed. Try again with the new screen lock."

`mcDriverDaemon` keeps its secure storage in `/data/vendor/mcRegistry/TbStorage/Store_0.tf`. The folder didn't exist, so saving any PIN failed with "Fail to enroll user password". Samsung's `tee.rc` creates it only when `ro.crypto.state` is `unencrypted`, or `encrypted` together with `ro.crypto.type=file`:

- LineageOS 20 reported `unsupported`.
- Infinity X is `encrypted`, but `ro.crypto.type` isn't set. Its users need a Magisk module that makes the folder. With the folder there, a PIN works.

That's why we create it on every boot. The Magisk module also makes SELinux permissive and hides that from apps. We don't copy those parts.

**Error -26 (key user not authenticated).** On LineageOS 20 with the folder created by hand, gatekeeper worked, but keymaster refused in `KeystoreOperation::update`. Infinity X uses the same keymaster 3.0 service with the newer vendor and has a working PIN, so this may be gone with the Android 11 vendor. If it shows up on our build, look at the auth token handling in keystore2.

Don't test this by only creating the folder on LineageOS 20. It left a half-made lock record behind and Settings crashed until that was removed.

## Fingerprint

The tested phone has an FPC sensor, bound to the `fpc1022_irq` driver on the 4.19 kernel. The kernel has five drivers (Sunwave, Chipone, FPC, Egis, Fingertech), because the A10s came with different sensors.

On the 4.9 kernel every driver read only `0xff` or `0`, so none was bound, there was no device node and no interrupt when touching the sensor. The same phone works on Infinity X. The FPC driver and the sensor's pins are the same in the public 4.9 and 4.19 sources. The bootloader was also different in the two tests (BUF1 on LineageOS 20, CWD3 on Infinity X), so it could be the firmware as well.

## Bluetooth

1. **Profiles.** Android 13 starts a profile only when its `bluetooth.profile.*.enabled` property is set. LineageOS 20 set none, so the log said "service is null" for A2DP and headset, and devices dropped off after a few seconds. With the properties set, 12 services started and a headset connected with AAC.
2. **Sound.** `/vendor/etc/audio_policy_configuration.xml` includes the old `a2dp` module. Android 13 has no `audio.a2dp`, so it fails with `loadHwModule() error -22 loading module a2dp` and music stays on the speaker.

This tree ships `sysbta`, a Bluetooth audio HAL on the system side, and sets `persist.bluetooth.system_audio_hal.enabled=true`. Plain LineageOS doesn't know that property. The patches add it:

- `frameworks/av`: replace the vendor's `a2dp` module with `sysbta`, and drop the A2DP ports of the primary module.
- `packages/modules/Bluetooth`: connect to the `sysbta` service.

Infinity X has the same property and runs the same service. The patches are by Peter Cai and Pierre-Hugues Husson (TrebleDroid), taken from AndyCGYan's `lineage_patches_unified`, branch `lineage-20-td`.

Apply them from the top of the source tree after every sync:

```
bash device/samsung/a10s/patches/apply-patches.sh --check
bash device/samsung/a10s/patches/apply-patches.sh
```

## Smaller things seen on LineageOS 20

- `interfaces.factoryInterface@1.0-service` crashes every 5 seconds (null pointer in `libFactoryHALCommon.so`).
- On one phone the audio HAL couldn't open `/dev/ccci_aud`, the modem's voice device, about 100 times a second. Check call audio on our build.
- The Bluetooth address on one phone was a placeholder (`00:00:46:00:00:01`).

## Sources

- Device tree: hiratazx/android_device_samsung_a10s, branch `main`
- Vendor: hiratazx/android_vendor_samsung_a10s, branch `main`
- Kernel: samsung-mt6765-devs/android_kernel_samsung_a10s, branch `lineage-21` (4.19.150)
- Kernel compiler: samsung-mt6765-devs/clang_11.x
