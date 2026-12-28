package com.andtoys.app;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.PowerManager;
import android.os.StatFs;
import android.os.SystemClock;
import android.provider.Settings;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

public final class SystemStatsHelper {

    public static final class DeviceStats {
        public int healthScore;
        public double ramUsedGb;
        public double ramTotalGb;
        public int ramPercent;
        public boolean lowMemory;
        public double storageUsedGb;
        public double storageTotalGb;
        public int storagePercent;
        public int batteryPercent;
        public float batteryTempC;
        public int batteryVoltageMv;
        public boolean batteryCharging;
        public String batteryHealth;
        public String thermalStatus;
        public String networkType;
        public String uptime;
        public String androidVersion;
        public String deviceModel;
        public String hardwareSoc;
        public int cpuCores;
        public boolean powerSaveMode;
        public float windowAnimScale;
        public float transitionAnimScale;
        public float animatorScale;
        public int screenTimeoutSec;
        public boolean autoRotate;
    }

    public static final class AppItem {
        public final String label;
        public final String packageName;
        public final boolean isSystem;

        public AppItem(String label, String packageName, boolean isSystem) {
            this.label = label;
            this.packageName = packageName;
            this.isSystem = isSystem;
        }
    }

    private SystemStatsHelper() {
    }

    public static DeviceStats collect(Context context) {
        DeviceStats st = new DeviceStats();

        ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        if (am != null) {
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            double gib = 1024.0 * 1024.0 * 1024.0;
            st.ramTotalGb = mi.totalMem / gib;
            long used = Math.max(0L, mi.totalMem - mi.availMem);
            st.ramUsedGb = used / gib;
            st.ramPercent = mi.totalMem > 0 ? (int) ((used * 100L) / mi.totalMem) : 0;
            st.lowMemory = mi.lowMemory;
        }

        StatFs statFs = new StatFs(Environment.getDataDirectory().getPath());
        long totalBytes = statFs.getTotalBytes();
        long availBytes = statFs.getAvailableBytes();
        long usedBytes = Math.max(0L, totalBytes - availBytes);
        double gib = 1024.0 * 1024.0 * 1024.0;
        st.storageTotalGb = totalBytes / gib;
        st.storageUsedGb = usedBytes / gib;
        st.storagePercent = totalBytes > 0 ? (int) ((usedBytes * 100L) / totalBytes) : 0;

        Intent batIntent = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (batIntent != null) {
            int level = batIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = batIntent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            st.batteryPercent = (level >= 0 && scale > 0) ? (level * 100) / scale : 0;
            int tempTenths = batIntent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
            st.batteryTempC = tempTenths / 10.0f;
            st.batteryVoltageMv = batIntent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
            int status = batIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            st.batteryCharging = status == BatteryManager.BATTERY_STATUS_CHARGING
                    || status == BatteryManager.BATTERY_STATUS_FULL;
            st.batteryHealth = mapBatteryHealth(batIntent.getIntExtra(BatteryManager.EXTRA_HEALTH, -1));
        } else {
            st.batteryHealth = "Unknown";
        }

        PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        if (pm != null) {
            st.powerSaveMode = pm.isPowerSaveMode();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                st.thermalStatus = mapThermal(pm.getCurrentThermalStatus());
            } else {
                st.thermalStatus = "Nominal";
            }
        } else {
            st.thermalStatus = "Unknown";
        }

        st.networkType = detectNetworkType(context);

        long secs = SystemClock.elapsedRealtime() / 1000L;
        long h = secs / 3600L;
        long m = (secs % 3600L) / 60L;
        st.uptime = String.format(Locale.US, "%dh %dm", h, m);
        st.androidVersion = "Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")";
        st.deviceModel = Build.MANUFACTURER + " " + Build.MODEL;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            st.hardwareSoc = Build.SOC_MODEL + " (" + Build.HARDWARE + ")";
        } else {
            st.hardwareSoc = Build.HARDWARE + " / " + Build.BOARD;
        }
        st.cpuCores = Runtime.getRuntime().availableProcessors();

        st.windowAnimScale = getGlobalFloat(context, Settings.Global.WINDOW_ANIMATION_SCALE, 1.0f);
        st.transitionAnimScale = getGlobalFloat(context, Settings.Global.TRANSITION_ANIMATION_SCALE, 1.0f);
        st.animatorScale = getGlobalFloat(context, Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f);
        st.screenTimeoutSec = Settings.System.getInt(context.getContentResolver(),
                Settings.System.SCREEN_OFF_TIMEOUT, 30000) / 1000;
        st.autoRotate = Settings.System.getInt(context.getContentResolver(),
                Settings.System.ACCELEROMETER_ROTATION, 0) == 1;

        /* Wintoys-style Performance / Health Score (0-100) */
        int score = 100;
        if (st.ramPercent > 85) score -= 20;
        else if (st.ramPercent > 70) score -= 10;
        if (st.storagePercent > 90) score -= 20;
        else if (st.storagePercent > 80) score -= 10;
        if (st.batteryTempC > 42.0f) score -= 15;
        if (st.lowMemory) score -= 15;
        st.healthScore = Math.max(10, score);

        return st;
    }

    private static String detectNetworkType(Context context) {
        ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return "Unknown";
        Network net = cm.getActiveNetwork();
        if (net == null) return "Offline";
        NetworkCapabilities caps = cm.getNetworkCapabilities(net);
        if (caps == null) return "Offline";
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return "Wi-Fi";
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return "Cellular";
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return "Ethernet";
        return "Connected";
    }

    public static List<AppItem> listInstalledApps(Context context, boolean systemOnly) {
        PackageManager pm = context.getPackageManager();
        List<ApplicationInfo> raw = pm.getInstalledApplications(PackageManager.GET_META_DATA);
        List<AppItem> result = new ArrayList<>();
        for (ApplicationInfo ai : raw) {
            boolean isSys = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            if (systemOnly != isSys) {
                continue;
            }
            CharSequence lbl = pm.getApplicationLabel(ai);
            result.add(new AppItem(lbl != null ? lbl.toString() : ai.packageName, ai.packageName, isSys));
        }
        Collections.sort(result, new Comparator<AppItem>() {
            @Override
            public int compare(AppItem a, AppItem b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        return result;
    }

    public static long clearAppOwnCache(Context context) {
        File cacheDir = context.getCacheDir();
        if (cacheDir == null || !cacheDir.exists()) {
            return 0L;
        }
        return deleteChildren(cacheDir);
    }

    public static String exportProfile(Context context, DeviceStats st) {
        File out = new File(context.getFilesDir(), "andtoys_profile.properties");
        Properties props = new Properties();
        props.setProperty("device", st.deviceModel);
        props.setProperty("window_anim_scale", String.valueOf(st.windowAnimScale));
        props.setProperty("transition_anim_scale", String.valueOf(st.transitionAnimScale));
        props.setProperty("animator_scale", String.valueOf(st.animatorScale));
        props.setProperty("screen_timeout_sec", String.valueOf(st.screenTimeoutSec));
        props.setProperty("auto_rotate", String.valueOf(st.autoRotate));
        try (FileOutputStream fos = new FileOutputStream(out)) {
            props.store(fos, "AndToys Configuration Profile");
            return "Profile saved: " + out.getName();
        } catch (Exception e) {
            return "Export failed: " + e.getMessage();
        }
    }

    public static String inspectSavedProfile(Context context) {
        File in = new File(context.getFilesDir(), "andtoys_profile.properties");
        if (!in.exists()) {
            return "No saved profile found yet";
        }
        Properties props = new Properties();
        try (FileInputStream fis = new FileInputStream(in)) {
            props.load(fis);
            return "Saved profile (" + props.getProperty("device", "Device")
                    + "): anim=" + props.getProperty("window_anim_scale", "1.0")
                    + "x, timeout=" + props.getProperty("screen_timeout_sec", "30") + "s";
        } catch (Exception e) {
            return "Could not read profile";
        }
    }

    private static long deleteChildren(File dir) {
        long freed = 0L;
        File[] files = dir.listFiles();
        if (files == null) {
            return 0L;
        }
        for (File f : files) {
            if (f.isDirectory()) {
                freed += deleteChildren(f);
                f.delete();
            } else {
                freed += f.length();
                f.delete();
            }
        }
        return freed;
    }

    private static float getGlobalFloat(Context ctx, String key, float def) {
        try {
            return Settings.Global.getFloat(ctx.getContentResolver(), key, def);
        } catch (Exception ignored) {
            return def;
        }
    }

    private static String mapBatteryHealth(int code) {
        switch (code) {
            case BatteryManager.BATTERY_HEALTH_GOOD:
                return "Good";
            case BatteryManager.BATTERY_HEALTH_OVERHEAT:
                return "Overheat";
            case BatteryManager.BATTERY_HEALTH_DEAD:
                return "Dead";
            case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE:
                return "Over Voltage";
            case BatteryManager.BATTERY_HEALTH_COLD:
                return "Cold";
            default:
                return "Unknown";
        }
    }

    private static String mapThermal(int code) {
        switch (code) {
            case PowerManager.THERMAL_STATUS_NONE:
                return "Cool / Nominal";
            case PowerManager.THERMAL_STATUS_LIGHT:
                return "Light";
            case PowerManager.THERMAL_STATUS_MODERATE:
                return "Moderate";
            case PowerManager.THERMAL_STATUS_SEVERE:
                return "Severe";
            case PowerManager.THERMAL_STATUS_CRITICAL:
                return "Critical";
            default:
                return "Normal";
        }
    }
}
