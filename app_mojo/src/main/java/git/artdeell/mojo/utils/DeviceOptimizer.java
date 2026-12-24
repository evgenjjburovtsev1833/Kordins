
package git.artdeell.mojo.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Log;

import git.artdeell.mojo.prefs.LauncherPreferences;

/**
 * Автоподбор настроек под конкретное железо при первом запуске.
 * Вызывается из MojoApplication.onCreate() ПОСЛЕ loadPreferences().
 * Пишем в тот же SharedPreferences, который читает лаунчер, поэтому
 * значения применятся при следующем запуске игры.
 */
public final class DeviceOptimizer {

    private static final String TAG = "DeviceOptimizer";
    private static final String KEY_DONE = "kordins_optimized_v1";

    private DeviceOptimizer() {}

    public static void applyOptimalSettings(Context ctx) {
        SharedPreferences p = LauncherPreferences.DEFAULT_PREF;
        if (p == null) return;                       // prefs ещё не готовы — выходим
        if (p.getBoolean(KEY_DONE, false)) return;   // уже оптимизировано ранее

        String m = (Build.MODEL == null ? "" : Build.MODEL).toLowerCase();
        String d = (Build.DEVICE == null ? "" : Build.DEVICE).toLowerCase();

        // ---- OPPO A17k: Helio G35 + PowerVR GE8320 + 3 ГБ. Слабая GPU => режем разрешение.
        boolean oppoA17k = m.contains("cph2449") || m.contains("a17k") || d.contains("a17");

        // ---- Xiaomi Redmi 14C 2409BRN2CY: Helio G81 Ultra + 8 ГБ. Есть big-core => держим рендер на нём.
        boolean redmi14c = m.contains("2409brn2cy") || m.contains("redmi 14c") || d.contains("redmi");

        SharedPreferences.Editor e = p.edit();

        // Главный рычаг FPS на слабых GPU — внутреннее разрешение.
        int resolutionRatio = 100;
        boolean bigCore = false;

        if (oppoA17k) {
            resolutionRatio = 50;   // GE8320 не тянет 720p в 30 FPS иначе
            bigCore = false;        // у G35 все ядра одинаковые (A53) — аффинитет не нужен
        } else if (redmi14c) {
            resolutionRatio = 75;   // G81/G52 тянет, но запас на моды
            bigCore = true;         // держать render-тред на Cortex-A75 = меньше фризов
        }

        e.putInt("resolutionRatio", resolutionRatio);
        e.putBoolean("force_vsync", false);          // vsync режет FPS на слабых — выкл
        e.putBoolean("sustainedPerformance", false); // не троттлить пик на этих SoC
        e.putBoolean("alternate_surface", true);     // помогает GPU-bound сценариям
        e.putBoolean("bigCoreAffinity", bigCore);
        e.putBoolean("checkGameFiles", false);       // не хешить файлы при старте = нет фриза загрузки
        e.putBoolean("fastStartupCheck", true);      // PREF_RAPID_START
        e.putBoolean(KEY_DONE, true);
        e.apply();

        // Обновляем в памяти на случай, если игра уже читает поля в этой сессии.
        LauncherPreferences.PREF_SCALE_FACTOR = resolutionRatio / 100f;
        LauncherPreferences.PREF_FORCE_VSYNC = false;
        LauncherPreferences.PREF_USE_ALTERNATE_SURFACE = true;
        LauncherPreferences.PREF_BIG_CORE_AFFINITY = bigCore;

        Log.d(TAG, "Auto-tuned for " + Build.MODEL + " -> ratio=" + resolutionRatio + ", bigCore=" + bigCore);
    }
}
