package git.artdeell.mojo.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.PerformanceHintManager;
import android.util.Log;

import git.artdeell.mojo.prefs.LauncherPreferences;

public final class DeviceOptimizer {
    private static final String TAG = "KordinsOptimizer";
    private static final String KEY_DONE = "kordins_optimized_v5";

    private DeviceOptimizer() {}

    public static void applyOptimalSettings(Context ctx) {
        SharedPreferences p = LauncherPreferences.DEFAULT_PREF;
        if (p == null || p.getBoolean(KEY_DONE, false)) return;

        String m = (Build.MODEL == null ? "" : Build.MODEL).toLowerCase();
        String d = (Build.DEVICE == null ? "" : Build.DEVICE).toLowerCase();

        boolean oppoA17k = m.contains("cph2449") || m.contains("a17k") || d.contains("a17");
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
            // ZGC если доступен, иначе SerialGC с JNI оптимизациями
            jvmArgs = "-XX:+UseZGC -XX:+ZGenerational -XX:+UseCompressedOops " +
                      "-XX:+UseCompressedClassPointers -XX:+AlwaysPreTouch " +
                      "-XX:+TieredCompilation -XX:TieredStopAtLevel=1 " +
                      "-XX:+UnlockDiagnosticVMOptions -XX:+DoEscapeAnalysis " +
                      "-XX:+UseFastJNIAccessors -XX:+UseFastJNICritical " +
                      "-XX:MaxGCPauseMillis=100 -XX:+DisableExplicitGC " +
                      "-XX:ParallelGCThreads=1 -XX:+PerfDisableSharedMem " +
                      "-XX:MaxTenuringThreshold=1";
        } else if (redmi14c) {
            resolutionRatio = 75;
            ram = 2560;
            renderer = "zink";
            bigCore = true;
            jvmArgs = "-XX:+UseZGC -XX:+ZGenerational -XX:+UseCompressedOops " +
                      "-XX:+UseCompressedClassPointers -XX:+AlwaysPreTouch " +
                      "-XX:+TieredCompilation -XX:TieredStopAtLevel=1 " +
                      "-XX:+UnlockDiagnosticVMOptions -XX:+DoEscapeAnalysis " +
                      "-XX:+UseFastJNIAccessors -XX:+UseFastJNICritical " +
                      "-XX:+UseG1GC -XX:+ParallelRefProcEnabled -XX:MaxGCPauseMillis=150 " +
                      "-XX:G1NewSizePercent=35 -XX:G1MaxNewSizePercent=45 " +
                      "-XX:G1HeapRegionSize=16M -XX:G1ReservePercent=25 " +
                      "-XX:G1HeapWastePercent=5 -XX:G1MixedGCCountTarget=4 " +
                      "-XX:InitiatingHeapOccupancyPercent=10 " +
                      "-XX:+PerfDisableSharedMem -XX:MaxTenuringThreshold=1 " +
                      "-XX:G1MixedGCLiveThresholdPercent=85";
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

        Log.d(TAG, "Auto-tuned " + Build.MODEL + " | " + renderer + " | " + ram + "MB");
    }

public static void enablePerformanceHint(Context ctx) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        // Android 11 и ниже — PerformanceHint не поддерживается
        Log.d(TAG, "PerformanceHint not available on Android < 12");
        return;
    }
    
    try {
        PerformanceHintManager hintManager = 
            (PerformanceHintManager) ctx.getSystemService(Context.PERFORMANCE_HINT_SERVICE);
        
        if (hintManager == null) {
            Log.d(TAG, "PerformanceHintManager not available");
            return;
        }
        
        // Получаем ID текущего потока (рендер-поток Minecraft)
        long[] threadIds = {Thread.currentThread().getId()};
        
        // Android 12 (API 31) — createSession
        PerformanceHintManager.Session session = hintManager.createSession(threadIds);
        
        if (session != null) {
            // Устанавливаем целевой FPS 60 (16 миллисекунд на кадр)
            session.setPreferredUpdateRateNanos(16_000_000L);
            Log.d(TAG, "PerformanceHint enabled for thread " + threadIds[0]);
        }
    } catch (Exception e) {
        Log.e(TAG, "PerformanceHint failed: " + e.getMessage());
    }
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
