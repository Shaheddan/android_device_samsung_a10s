/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.a10s;

import android.app.ActivityManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.SystemProperties;
import android.provider.DeviceConfig;
import android.provider.Settings;
import android.util.Log;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The performance profiles of Settings > System > Performance.
 *
 * How a profile gets applied (outside this app, see perf/):
 *  - persist.sys.a10s.perf.profile holds the choice. Init copies it once per boot to
 *    sys.a10s.perf.active and starts a10s_perf.
 *  - a10s_perf keeps the processor and graphics above the profile's clocks while the screen
 *    is touched, and above the gaming level's while a game is open (sys.a10s.perf.game).
 *  - App starts are boosted by MediaTek's own power HAL on every profile.
 *
 * The A phones also have two overclock profiles. The A10s has none: its kernel stops at
 * the clocks MediaTek gives this chip.
 *
 * The clocks shown here are the ones in perf/a10s_perf.cpp: keep them in step.
 */
final class PerfProfiles {

    private static final String TAG = "A10sPerf";

    static final String PROP_PROFILE = "persist.sys.a10s.perf.profile";
    static final String PROP_ACTIVE = "sys.a10s.perf.active";

    static final String DEFAULT = "smooth";

    /**
     * Gaming boost: while a game is in front, GameWatch puts the gaming level into
     * sys.a10s.perf.game and a10s_perf holds its clocks, but only while this is true. Both
     * change at once, without a restart.
     */
    static final String PROP_GAMING = "persist.sys.a10s.perf.gaming";

    /** The gaming level: how fast games are held, one of GAME_LEVELS. */
    static final String PROP_GAME_LEVEL = "persist.sys.a10s.perf.game_level";
    static final String[] GAME_LEVELS = {"light", "smooth", "fast", "max"};
    static final String GAME_LEVEL_DEFAULT = "smooth";

    static String gameLevel() {
        final String v = SystemProperties.get(PROP_GAME_LEVEL, GAME_LEVEL_DEFAULT);
        for (String l : GAME_LEVELS) {
            if (l.equals(v)) return v;
        }
        return GAME_LEVEL_DEFAULT;
    }

    static void setGameLevel(String level) {
        SystemProperties.set(PROP_GAME_LEVEL, level);
    }

    static boolean gaming() {
        return SystemProperties.getBoolean(PROP_GAMING, false);
    }

    static void setGaming(boolean on) {
        SystemProperties.set(PROP_GAMING, on ? "true" : "false");
    }

    /**
     * Apps the user added to Gaming boost (emulators and other apps the Play Store does not
     * list as games), comma separated. The framework's game service treats them as games,
     * so Android sends the GAME mode for them too.
     */
    static final String GAMING_APPS = "a10s_gaming_apps";

    static Set<String> gamingApps(Context c) {
        final Set<String> apps = new HashSet<>();
        final String v = android.provider.Settings.Global.getString(c.getContentResolver(), GAMING_APPS);
        if (v != null) {
            for (String p : v.split(",")) {
                if (!p.trim().isEmpty()) apps.add(p.trim());
            }
        }
        return apps;
    }

    static void setGamingApps(Context c, Set<String> apps) {
        android.provider.Settings.Global.putString(c.getContentResolver(), GAMING_APPS,
                String.join(",", new java.util.TreeSet<>(apps)));
    }

    /**
     * The clocks {little, big, gpu} a game is held at on this gaming level: a profile's
     * touch clocks for Light, Smooth and Fast, full speed for Max.
     */
    static int[] gameFloor(Soc soc, String level) {
        switch (level) {
            case "light": return soc.get("light").touch;
            case "fast": return soc.get("fast").touch;
            case "max": return soc.stock;
            default: return soc.get("smooth").touch;
        }
    }

    /** What a10s_perf holds right now for games: a gaming level, or "off". */
    private static final String PROP_GAME = "sys.a10s.perf.game";

    static void holdGame(String level) {
        SystemProperties.set(PROP_GAME, level == null ? "off" : level);
    }

    /** One profile; clocks in MHz as {little, big, gpu}. */
    static final class Profile {
        final String id;
        final int title, desc, level;
        final int[] cap;      // the speed limits
        final int[] touch;    // held while touching; null = none (stock) or full speed (max)

        Profile(String id, int title, int desc, int level, int[] cap, int[] touch) {
            this.id = id;
            this.title = title;
            this.desc = desc;
            this.level = level;
            this.cap = cap;
            this.touch = touch;
        }
    }

    /** The profiles of one SoC, mildest first. */
    static final class Soc {
        final String chip;
        final int[] stock;
        final Profile[] profiles;

        Soc(String chip, int[] stock, int[] light, int[] smooth, int[] fast) {
            this.chip = chip;
            this.stock = stock;
            profiles = new Profile[] {
                new Profile("stock", R.string.perf_stock, R.string.perf_stock_desc, 0, stock, null),
                new Profile("light", R.string.perf_light, R.string.perf_light_desc, 1, stock, light),
                new Profile("smooth", R.string.perf_smooth, R.string.perf_smooth_desc, 2, stock, smooth),
                new Profile("fast", R.string.perf_fast, R.string.perf_fast_desc, 3, stock, fast),
                new Profile("max", R.string.perf_max, R.string.perf_max_desc, 4, stock, null),
            };
        }

        Profile get(String id) {
            for (Profile p : profiles) {
                if (p.id.equals(id)) return p;
            }
            return get(DEFAULT);
        }
    }

    /** MT6762: four cores up to 2.0 GHz, four up to 1.5 GHz, PowerVR GE8320. */
    private static final Soc MT6762 = new Soc("Helio P22",
            new int[] {1500, 2001, 650},
            new int[] {948, 1351, 400},
            new int[] {1102, 1484, 500},
            new int[] {1261, 1750, 650});

    private PerfProfiles() {}

    static Soc soc() {
        return MT6762;
    }

    private static boolean known(String id) {
        for (Profile p : MT6762.profiles) {
            if (p.id.equals(id)) return true;
        }
        return false;
    }

    /** The profile this boot runs with. */
    static String active() {
        final String id = SystemProperties.get(PROP_ACTIVE, "");
        return known(id) ? id : DEFAULT;
    }

    /** The profile the next boot will use. */
    static String chosen() {
        final String id = SystemProperties.get(PROP_PROFILE, "");
        return known(id) ? id : DEFAULT;
    }

    static void choose(String id) {
        SystemProperties.set(PROP_PROFILE, id);
    }

    // ---- Memory ----------------------------------------------------------------------

    /**
     * The Memory part of the page.
     *
     *  - Compressed RAM (zram) and swap to storage: persist.sys.a10s.ram.zram holds the zram
     *    size in percent of RAM, persist.sys.a10s.ram.wb the size of the writeback file on
     *    storage in MB (0 = off). Init reads both once per boot and sets up swap from
     *    /system_ext/etc/a10s/fstab.zram<percent>_wb<MB>, then reports what it used in sys.a10s.ram.zram
     *    and sys.a10s.ram.wb. Nothing chosen means this phone's default
     *    (ro.a10s.ram.zram_default) and no swap to storage.
     *    Android's ZramWriteback job moves idle zram pages to the file once a day.
     *  - Background apps: how many cached processes ActivityManager keeps
     *    (activity_manager/max_cached_processes). Applies right away and stays across
     *    restarts. "balanced" removes the override, so the phone's overlay value
     *    (config_customizedMaxCachedProcesses) counts again.
     */
    static final class Memory {
        static final String PROP_ZRAM = "persist.sys.a10s.ram.zram";
        static final String PROP_WB = "persist.sys.a10s.ram.wb";
        private static final String PROP_ZRAM_ACTIVE = "sys.a10s.ram.zram";
        private static final String PROP_WB_ACTIVE = "sys.a10s.ram.wb";
        private static final String PROP_ZRAM_DEFAULT = "ro.a10s.ram.zram_default";
        static final int[] ZRAM = {25, 50, 75, 100};
        static final int[] WB = {0, 512, 1024, 2048};
        static final String FEWER = "fewer", BALANCED = "balanced", MORE = "more";
        static final String[] APPS = {FEWER, BALANCED, MORE};
        private static final String NS_AM = "activity_manager";
        private static final String KEY_CACHED = "max_cached_processes";

        private Memory() {}

        private static boolean valid(int[] options, int v) {
            for (int o : options) {
                if (o == v) return true;
            }
            return false;
        }

        static int zramDefault() {
            final int v = SystemProperties.getInt(PROP_ZRAM_DEFAULT, 50);
            return valid(ZRAM, v) ? v : 50;
        }

        /** The zram size the next start uses. */
        static int zramChosen() {
            final int v = SystemProperties.getInt(PROP_ZRAM, 0);
            return valid(ZRAM, v) ? v : zramDefault();
        }

        /** The zram size this start uses (a ROM without the setting: what is chosen). */
        static int zramActive() {
            final int v = SystemProperties.getInt(PROP_ZRAM_ACTIVE, 0);
            return valid(ZRAM, v) ? v : zramChosen();
        }

        static int wbChosen() {
            final int v = SystemProperties.getInt(PROP_WB, 0);
            return valid(WB, v) ? v : 0;
        }

        static int wbActive() {
            final int v = SystemProperties.getInt(PROP_WB_ACTIVE, -1);
            return valid(WB, v) ? v : wbChosen();
        }

        static void choose(int zram, int wb) {
            SystemProperties.set(PROP_ZRAM, String.valueOf(zram));
            SystemProperties.set(PROP_WB, String.valueOf(wb));
        }

        /** Cached processes for fewer / balanced / more: half, this phone's own, 1.5 times. */
        static int[] appsLimits(Context c) {
            int base = 32;
            final int id = c.getResources().getIdentifier("config_customizedMaxCachedProcesses",
                    "integer", "android");
            if (id != 0) base = c.getResources().getInteger(id);
            // Android's own default is 1024 (it freezes cached apps; this kernel can't).
            base = Math.max(16, Math.min(base, 128));
            return new int[] {base / 2, base, base * 3 / 2};
        }

        static String apps(Context c) {
            final String v = DeviceConfig.getProperty(NS_AM, KEY_CACHED);
            if (v == null || v.isEmpty()) return BALANCED;
            final int[] limits = appsLimits(c);
            try {
                final int n = Integer.parseInt(v.trim());
                if (n <= limits[0]) return FEWER;
                if (n >= limits[2]) return MORE;
            } catch (NumberFormatException e) {
                // Not one of ours: show it as the phone's own setting.
            }
            return BALANCED;
        }

        static void chooseApps(Context c, String level) {
            final int[] limits = appsLimits(c);
            if (FEWER.equals(level)) {
                DeviceConfig.setProperty(NS_AM, KEY_CACHED, String.valueOf(limits[0]), false);
            } else if (MORE.equals(level)) {
                DeviceConfig.setProperty(NS_AM, KEY_CACHED, String.valueOf(limits[2]), false);
            } else {
                DeviceConfig.deleteProperty(NS_AM, KEY_CACHED);
            }
            Log.i(TAG, "background apps: " + level);
        }

        /** {MemTotal, MemAvailable, SwapTotal, SwapFree} in kB, from /proc/meminfo. */
        static long[] meminfo() {
            final long[] v = new long[4];
            final String[] keys = {"MemTotal:", "MemAvailable:", "SwapTotal:", "SwapFree:"};
            try (BufferedReader r = new BufferedReader(new FileReader("/proc/meminfo"))) {
                String line;
                while ((line = r.readLine()) != null) {
                    for (int i = 0; i < keys.length; i++) {
                        if (line.startsWith(keys[i])) {
                            v[i] = Long.parseLong(line.substring(keys[i].length())
                                    .replace("kB", "").trim());
                        }
                    }
                }
            } catch (Exception e) {
                // Leave zeros: the card shows dashes.
            }
            return v;
        }

        /** Numbers of a zram0 sysfs file (mm_stat, bd_stat), or null. */
        static long[] zramFile(String name) {
            try (BufferedReader r = new BufferedReader(new FileReader("/sys/block/zram0/" + name))) {
                final String line = r.readLine();
                if (line == null) return null;
                final String[] f = line.trim().split("\\s+");
                final long[] v = new long[f.length];
                for (int i = 0; i < f.length; i++) v[i] = Long.parseLong(f[i]);
                return v;
            } catch (Exception e) {
                return null;
            }
        }

        /**
         * Closes the apps that sit in the background (cached), except the home screen, the
         * keyboard and this app. Returns how many apps it closed. Not on the main thread.
         */
        static int freeUp(Context c) {
            final ActivityManager am = c.getSystemService(ActivityManager.class);
            final Set<String> keep = new HashSet<>();
            keep.add(c.getPackageName());
            final ResolveInfo home = c.getPackageManager().resolveActivity(
                    new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                    PackageManager.MATCH_DEFAULT_ONLY);
            if (home != null && home.activityInfo != null) keep.add(home.activityInfo.packageName);
            final String ime = Settings.Secure.getString(c.getContentResolver(),
                    Settings.Secure.DEFAULT_INPUT_METHOD);
            final ComponentName imeName = ime == null ? null : ComponentName.unflattenFromString(ime);
            if (imeName != null) keep.add(imeName.getPackageName());

            final Set<String> close = new HashSet<>();
            final List<ActivityManager.RunningAppProcessInfo> procs = am.getRunningAppProcesses();
            if (procs != null) {
                for (ActivityManager.RunningAppProcessInfo p : procs) {
                    if (p.importance < ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED
                            || p.pkgList == null) {
                        continue;
                    }
                    for (String pkg : p.pkgList) {
                        if (!keep.contains(pkg)) close.add(pkg);
                    }
                }
            }
            for (String pkg : close) am.killBackgroundProcesses(pkg);
            Log.i(TAG, "free up RAM: closed " + close.size() + " apps");
            return close.size();
        }
    }
}
