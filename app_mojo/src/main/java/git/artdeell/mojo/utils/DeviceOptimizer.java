package git.artdeell.mojo.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Log;

import java.lang.reflect.Method;

import git.artdeell.mojo.prefs.LauncherPreferences;

public final class DeviceOptimizer {
    private static final String TAG = "KordinsOptimizer";
    private static final String KEY_DONE = "kordins_optimized_v10";

    private DeviceOptimizer() {}

    public static void applyOptimalSettings(Context ctx) {
        SharedPreferences p = LauncherPreferences.DEFAULT_PREF;
        if (p == null || p.getBoolean(KEY_DONE, false)) return;

        String m = (Build.MODEL == null ? "" : Build.MODEL).toLowerCase();
        String d = (Build.DEVICE == null ? "" : Build.DEVICE).toLowerCase();

        // OPPO A17k (CPH2449 и CPH2471)
        boolean oppoA17k = m.contains("cph2449") || m.contains("cph2471") ||
                          (m.contains("oppo") && (m.contains("a17") || d.contains("a17")));

        // Xiaomi Redmi 14C
        boolean redmi14c = m.contains("2409brn2cy") || m.contains("redmi 14c") || d.contains("redmi");

        int resolutionRatio = 100;
        int ram = 1024;
        boolean bigCore = false;
        String renderer = "opengles2";
        String jvmArgs = "";

        if (oppoA17k) {
            resolutionRatio = 50;
            ram = 768;
            renderer = "opengles2";
            jvmArgs = "-XX:+UseG1GC -XX:+ParallelRefProcEnabled -XX:MaxGCPauseMillis=100 " +
                      "-XX:+UnlockExperimentalVMOptions -XX:+DisableExplicitGC " +
                      "-XX:+UseCompressedOops -XX:+UseCompressedClassPointers " +
                      "-XX:+AlwaysPreTouch -XX:+TieredCompilation -XX:TieredStopAtLevel=1 " +
                      "-XX:+PerfDisableSharedMem -XX:MaxTenuringThreshold=1 " +
                      "-XX:ParallelGCThreads=1 -XX:ConcGCThreads=1";
            Log.d(TAG, "OPPO A17k detected: " + Build.MODEL + " -> 50% res, 768MB RAM");
        } else if (redmi14c) {
            resolutionRatio = 75;
            ram = 2560;
            renderer = "zink";
            bigCore = true;
            jvmArgs = "-XX:+UseG1GC -XX:+ParallelRefProcEnabled -XX:MaxGCPauseMillis=150 " +
                      "-XX:+UnlockExperimentalVMOptions -XX:+DisableExplicitGC " +
                      "-XX:+UseCompressedOops -XX:+UseCompressedClassPointers " +
                      "-XX:+AlwaysPreTouch -XX:+TieredCompilation -XX:TieredStopAtLevel=1 " +
                      "-XX:G1NewSizePercent=35 -XX:G1MaxNewSizePercent=45 " +
                      "-XX:G1HeapRegionSize=16M -XX:G1ReservePercent=25 " +
                      "-XX:G1HeapWastePercent=5 -XX:G1MixedGCCountTarget=4 " +
                      "-XX:InitiatingHeapOccupancyPercent=10 " +
                      "-XX:+PerfDisableSharedMem -XX:MaxTenuringThreshold=1";
            Log.d(TAG, "Redmi 14C detected: " + Build.MODEL + " -> 75% res, 2560MB RAM, Zink");
        } else {
            // Универсальные настройки
            int totalRam = getTotalRamMb();
            if (totalRam < 3072) {
                resolutionRatio = 60;
                ram = 768;
            } else if (totalRam < 6144) {
                resolutionRatio = 75;
                ram = 1536;
            } else {
                resolutionRatio = 85;
                ram = 2048;
            }
            jvmArgs = "-XX:+UseG1GC -XX:+ParallelRefProcEnabled -XX:MaxGCPauseMillis=200 " +
                      "-XX:+UnlockExperimentalVMOptions -XX:+DisableExplicitGC " +
                      "-XX:+PerfDisableSharedMem -XX:MaxTenuringThreshold=1";
            Log.d(TAG, "Unknown device: " + Build.MODEL + " (" + totalRam + "MB) -> " + resolutionRatio + "% res, " + ram + "MB RAM");
        }

        SharedPreferences.Editor e = p.edit();
        e.putInt("resolutionRatio", resolutionRatio);
        e.putInt("allocation", ram);
        e.putString("renderer", renderer);
        e.putString("javaArgs", jvmArgs);
        e.putBoolean("force_vsync", false);
        e.putBoolean("sustainedPerformance", false);
        e.putBoolean("alternate_surface", true);
        e.putBoolean("bigCoreAffinity", bigCore);
        e.putBoolean("checkGameFiles", false);
        e.putBoolean("fastStartupCheck", true);
        e.putBoolean("showMemoryWarning", false);
        e.putBoolean(KEY_DONE, true);
        e.apply();

        LauncherPreferences.PREF_SCALE_FACTOR = resolutionRatio / 100f;
        LauncherPreferences.PREF_RAM_ALLOCATION = ram;
        LauncherPreferences.PREF_RENDERER = renderer;
        LauncherPreferences.PREF_CUSTOM_JAVA_ARGS = jvmArgs;
    }

    private static int getTotalRamMb() {
        try {
            java.io.RandomAccessFile reader = new java.io.RandomAccessFile("/proc/meminfo", "r");
            String load = reader.readLine();
            reader.close();
            String[] totraml = load.split(" kB");
            return Integer.parseInt(totraml[0].replaceAll("[^\\d]", "")) / 1024;
        } catch (Exception e) {
            return 3072;
        }
    }

    public static void enablePerformanceHint(Context ctx) {
        if (Build.VERSION.SDK_INT < 31) {
            Log.d(TAG, "PerformanceHint: Android < 12, skipping");
            return;
        }
        try {
            Class<?> phmClass = Class.forName("android.app.PerformanceHintManager");
            Object hintManager = ctx.getSystemService("performance_hint");
            if (hintManager == null) {
                Log.d(TAG, "PerformanceHintManager not available");
                return;
            }
            long[] threadIds = {Thread.currentThread().getId()};
            Method getHintSession = phmClass.getMethod("getHintSession", long[].class);
            Object session = getHintSession.invoke(hintManager, (Object) threadIds);
            if (session != null) {
                if (Build.VERSION.SDK_INT >= 33) {
                    try {
                        Method setRate = session.getClass().getMethod("setPreferredUpdateRateNanos", long.class);
                        setRate.invoke(session, 16_000_000L);
                    } catch (Exception e) {
                        Log.d(TAG, "setPreferredUpdateRateNanos not available");
                    }
                }
                try {
                    Method reportDuration = session.getClass().getMethod("reportActualWorkDuration", long.class);
                    reportDuration.invoke(session, 16_000_000L);
                } catch (Exception e) {
                    Log.d(TAG, "reportActualWorkDuration failed: " + e.getMessage());
                }
                Log.d(TAG, "PerformanceHint enabled for thread " + threadIds[0]);
            }
        } catch (Exception e) {
            Log.d(TAG, "PerformanceHint not supported: " + e.getMessage());
        }
    }

    public static void enableShaderCache(Context ctx) {
        String cacheDir = ctx.getCacheDir().getAbsolutePath() + "/gl_shaders";
        System.setProperty("org.lwjgl.opengl.shaders.cache", "true");
        System.setProperty("org.lwjgl.opengl.shaders.cache.dir", cacheDir);
        System.setProperty("org.lwjgl.opengl.shaders.cache.max_size", "512000000");
        Log.d(TAG, "Shader cache enabled: " + cacheDir);
    }
}
