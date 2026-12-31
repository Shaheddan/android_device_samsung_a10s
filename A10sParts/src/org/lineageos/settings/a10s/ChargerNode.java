/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.a10s;

import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * The charger driver's current_cmd node: the bypass switch on this phone.
 *
 * It holds two numbers, "<no USB limit> <stop charging>". Writing "0 1" switches off the
 * charging part of the charger chip (charger_dev_enable(false)); its other half keeps
 * powering the phone from the cable, so the battery is left alone. "0 0" charges again.
 * The driver keeps the value until it is written again or the phone restarts.
 *
 * Charging control (health/) drives the same node; this app only writes it for "Bypass
 * now", while charging control is switched off.
 */
final class ChargerNode {

    private static final String TAG = "A10sCharging";

    private static final String PATH = "/proc/mtk_battery_cmd/current_cmd";

    private ChargerNode() {}

    static boolean isBypassSupported() {
        return new File(PATH).exists();
    }

    /** @return true when charging is paused (bypass), false when allowed, null if unknown */
    static Boolean isPaused() {
        if (!isBypassSupported()) return null;
        try {
            final String[] v = new String(Files.readAllBytes(new File(PATH).toPath()),
                    StandardCharsets.US_ASCII).trim().split("\\s+");
            if (v.length == 2) return !"0".equals(v[1]);
        } catch (Exception e) {
            Log.w(TAG, "Cannot read the bypass node", e);
        }
        return null;
    }

    /** Pause (true) or allow (false) charging. Only takes effect with a cable attached. */
    static boolean setPaused(boolean paused) {
        if (!isBypassSupported()) return false;
        try (FileOutputStream out = new FileOutputStream(PATH)) {
            out.write((paused ? "0 1" : "0 0").getBytes(StandardCharsets.US_ASCII));
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Cannot write the bypass node", e);
            return false;
        }
    }
}
