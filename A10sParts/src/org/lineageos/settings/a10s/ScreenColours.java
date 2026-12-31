/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.a10s;

import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.os.SystemProperties;
import android.util.Log;

/**
 * Settings > Display > Screen colours. The A phones switch the mode of Samsung's display
 * engine (mDNIe); the A10s has none, so SurfaceFlinger changes how saturated the picture is.
 * That is the same switch Android's own "Saturated" colour mode uses.
 *
 * The page sets persist.sys.sf.color_saturation, which SurfaceFlinger reads when it starts,
 * and tells the running SurfaceFlinger too, so a choice applies at once and stays after a
 * restart. Natural is 1.0, the panel's own colours, and costs nothing; the other modes let
 * the graphics chip mix the picture, which uses a little more battery.
 */
final class ScreenColours {

    private static final String TAG = "A10sScreen";

    static final String PROP = "persist.sys.a10s.screen_mode";
    private static final String PROP_SATURATION = "persist.sys.sf.color_saturation";
    /** SurfaceFlinger: set the saturation of the whole picture (DisplayTransformManager uses it). */
    private static final int SF_SATURATION = 1022;

    static final int VIVID = 0, STANDARD = 1, NATURAL = 2, CINEMA = 3;
    static final int DEFAULT = NATURAL;
    /** The order of the page: the default first, then from mildest to strongest. */
    static final int[] ORDER = {NATURAL, STANDARD, CINEMA, VIVID};

    private ScreenColours() {}

    static int mode() {
        final int m = SystemProperties.getInt(PROP, DEFAULT);
        return m >= VIVID && m <= CINEMA ? m : DEFAULT;
    }

    static void set(int mode) {
        SystemProperties.set(PROP, String.valueOf(mode));
        final float s = saturation(mode);
        SystemProperties.set(PROP_SATURATION, String.valueOf(s));
        final IBinder sf = ServiceManager.getService("SurfaceFlinger");
        if (sf == null) return;
        final Parcel data = Parcel.obtain();
        try {
            data.writeInterfaceToken("android.ui.ISurfaceComposer");
            data.writeFloat(s);
            sf.transact(SF_SATURATION, data, null, 0);
        } catch (RemoteException e) {
            Log.w(TAG, "SurfaceFlinger didn't take the colours, they apply after a restart", e);
        } finally {
            data.recycle();
        }
    }

    static int title(int mode) {
        switch (mode) {
            case VIVID: return R.string.screen_vivid;
            case STANDARD: return R.string.screen_standard;
            case CINEMA: return R.string.screen_cinema;
            default: return R.string.screen_natural;
        }
    }

    /** The name under an Android 17 swatch. */
    static int shortTitle(int mode) {
        return title(mode);
    }

    static int desc(int mode) {
        switch (mode) {
            case VIVID: return R.string.screen_vivid_desc;
            case STANDARD: return R.string.screen_standard_desc;
            case CINEMA: return R.string.screen_cinema_desc;
            default: return R.string.screen_natural_desc;
        }
    }

    /** The saturation SurfaceFlinger gets; the page's pictures use it too. */
    static float saturation(int mode) {
        switch (mode) {
            case VIVID: return 1.35f;
            case STANDARD: return 1.1f;
            case CINEMA: return 1.18f;
            default: return 1f;
        }
    }

    /** Only the saturation changes, so the pictures keep their contrast. */
    static float contrast(int mode) {
        return 1f;
    }

    /** Android 17's detail card: saturation, contrast and warmth, 0..1. */
    static float[] bars(int mode) {
        switch (mode) {
            case VIVID: return new float[] {1f, 0.5f, 0.5f};
            case STANDARD: return new float[] {0.65f, 0.5f, 0.5f};
            case CINEMA: return new float[] {0.8f, 0.5f, 0.5f};
            default: return new float[] {0.5f, 0.5f, 0.5f};
        }
    }
}
