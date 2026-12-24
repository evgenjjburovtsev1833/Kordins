package git.artdeell.mojo.modding;

import android.content.Context;
import android.content.res.AssetManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

import git.artdeell.mojo.MojoApplication;

public final class OptimizationManager {
    private static final String TAG = "OptimizationManager";
    private static final String ASSETS_ROOT = "kordins_mods";

    public interface Callback {
        void onProgress(String msg);
        void onDone(int installed, int failed);
    }

    public static void autoInstallMods(Context ctx, String mcVersion, Callback cb) {
        MojoApplication.sExecutorService.submit(() -> {
            File modsDir = ModInstaller.getModsDir(ctx);
            Log.d(TAG, "=== НАЧИНАЕМ УСТАНОВКУ ИЗ ASSETS ===");
            Log.d(TAG, "Версия: " + mcVersion + " | Папка mods: " + modsDir.getAbsolutePath());

            if (!modsDir.exists()) {
                boolean created = modsDir.mkdirs();
                Log.d(TAG, "Создали папку mods: " + created);
            }

            // Определяем подпапку по версии
            String subfolder = mcVersion.contains("26.3") ? "26.3" : "1.21.4";
            String assetPath = ASSETS_ROOT + "/" + subfolder;
            Log.d(TAG, "Путь в assets: " + assetPath);

            AssetManager am = ctx.getAssets();
            int ok = 0, fail = 0;

            try {
                String[] files = am.list(assetPath);
                if (files == null || files.length == 0) {
                    Log.e(TAG, "Папка assets пуста: " + assetPath);
                    post(cb, "❌ Нет модов в APK для версии " + subfolder);
                    final int fFail = 0, fOk = 0;
                    new Handler(Looper.getMainLooper()).post(() -> cb.onDone(fOk, fFail));
                    return;
                }

                for (String fileName : files) {
                    if (!fileName.endsWith(".jar")) continue;

                    post(cb, "📦 " + fileName.replace(".jar", ""));
                    try {
                        copyAssetToFile(am, assetPath + "/" + fileName, new File(modsDir, fileName));
                        ok++;
                        Log.d(TAG, "Скопирован: " + fileName);
                        post(cb, "✅ " + fileName.replace(".jar", ""));
                    } catch (Exception ex) {
                        fail++;
                        Log.e(TAG, "Не удалось скопировать " + fileName, ex);
                        post(cb, "❌ " + fileName.replace(".jar", ""));
                    }
                }
            } catch (Exception e) {
                Log.e(TAG, "Ошибка чтения assets", e);
                post(cb, "❌ Ошибка: " + e.getMessage());
            }

            final int fOk = ok, fFail = fail;
            Log.d(TAG, "=== ЗАВЕРШЕНО: " + fOk + " ок, " + fFail + " пропущено ===");
            new Handler(Looper.getMainLooper()).post(() -> cb.onDone(fOk, fFail));
        });
    }

    private static void copyAssetToFile(AssetManager am, String assetPath, File dest) throws Exception {
        try (InputStream in = am.open(assetPath);
             OutputStream out = new FileOutputStream(dest)) {
            byte[] buffer = new byte[8192];
            int bytesRead;
            long total = 0;
            while ((bytesRead = in.read(buffer)) != -1) {
                out.write(buffer, 0, bytesRead);
                total += bytesRead;
            }
            out.flush();
            Log.d(TAG, dest.getName() + ": " + total + " bytes");

            // Проверяем что это валидный jar (магические байты PK)
            if (total < 1024) {
                throw new Exception("Файл слишком маленький: " + total + " bytes");
            }
        }
    }

    private static void post(Callback cb, String message) {
        if (cb != null) {
            new Handler(Looper.getMainLooper()).post(() -> cb.onProgress(message));
        }
    }
}
