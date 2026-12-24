package git.artdeell.mojo.modding;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;

import git.artdeell.mojo.MojoApplication;

public final class OptimizationManager {
    private static final String TAG = "OptimizationManager";
    
    // Моды для 1.21.4 (OPPO A17k) - прямые ссылки
    private static final Map<String, String> MODS_1_21_4 = new HashMap<>();
    static {
        MODS_1_21_4.put("lithium", "https://minecraft-inside.ru/download/396125/");
        MODS_1_21_4.put("ferritecore", "https://minecraft-inside.ru/download/462731/");
        MODS_1_21_4.put("entityculling", "https://minecraft-inside.ru/download/570321/");
        MODS_1_21_4.put("immediatelyfast", "https://minecraft-inside.ru/download/575265/");
    }
    
    // Моды для 26.3 (Redmi 14C) - прямые ссылки
    private static final Map<String, String> MODS_26_3 = new HashMap<>();
    static {
        MODS_26_3.put("lithium", "https://minecraft-inside.ru/download/570245/");
        MODS_26_3.put("ferritecore", "https://minecraft-inside.ru/download/474431/");
        MODS_26_3.put("entityculling", "https://minecraft-inside.ru/download/570330/");
        MODS_26_3.put("immediatelyfast", "https://minecraft-inside.ru/download/575279/");
    }

    public interface Callback {
        void onProgress(String msg);
        void onDone(int installed, int failed);
    }

    public static void autoInstallMods(Context ctx, String mcVersion, Callback cb) {
        MojoApplication.sExecutorService.submit(() -> {
            File modsDir = ModInstaller.getModsDir(ctx);
            Log.d(TAG, "=== НАЧИНАЕМ УСТАНОВКУ МОДОВ ===");
            Log.d(TAG, "Версия Minecraft: " + mcVersion);
            Log.d(TAG, "Папка mods: " + modsDir.getAbsolutePath());
            Log.d(TAG, "Папка существует: " + modsDir.exists());
            Log.d(TAG, "Можно писать: " + modsDir.canWrite());
            
            // Создаем папку если нет
            if (!modsDir.exists()) {
                boolean created = modsDir.mkdirs();
                Log.d(TAG, "Создали папку: " + created);
            }
            
            // Выбираем список модов по версии
            Map<String, String> modsList;
            if (mcVersion.contains("26.3")) {
                modsList = MODS_26_3;
                Log.d(TAG, "Используем список модов для 26.3");
            } else {
                modsList = MODS_1_21_4;
                Log.d(TAG, "Используем список модов для 1.21.4");
            }
            
            int ok = 0, fail = 0;
            
            for (Map.Entry<String, String> entry : modsList.entrySet()) {
                String slug = entry.getKey();
                String downloadUrl = entry.getValue();
                
                post(cb, "⬇️ " + slug + "...");
                Log.d(TAG, "Скачиваем " + slug + " с " + downloadUrl);
                
                try {
                    boolean success = false;
                    // 3 попытки
                    for (int attempt = 1; attempt <= 3; attempt++) {
                        Log.d(TAG, "Попытка " + attempt + " для " + slug);
                        success = downloadModDirect(downloadUrl, modsDir, slug);
                        if (success) {
                            Log.d(TAG, slug + " успешно скачан");
                            break;
                        }
                        if (attempt < 3) {
                            Log.d(TAG, "Ждем 2 секунды перед повторной попыткой...");
                            Thread.sleep(2000);
                        }
                    }
                    
                    if (success) {
                        ok++;
                        post(cb, "✅ " + slug);
                    } else {
                        fail++;
                        post(cb, "❌ " + slug);
                        Log.e(TAG, "Не удалось скачать " + slug + " после 3 попыток");
                    }
                } catch (Exception ex) {
                    fail++;
                    Log.e(TAG, "Ошибка при установке " + slug, ex);
                    post(cb, "❌ " + slug + ": " + ex.getMessage());
                }
            }
            
            final int fOk = ok, fFail = fail;
            Log.d(TAG, "=== ЗАВЕРШЕНО: установлено " + fOk + ", пропущено " + fFail + " ===");
            new Handler(Looper.getMainLooper()).post(() -> cb.onDone(fOk, fFail));
        });
    }

    private static boolean downloadModDirect(String url, File modsDir, String slug) {
        try {
            String fileName = slug + ".jar";
            File destFile = new File(modsDir, fileName);
            
            Log.d(TAG, "Скачиваем " + fileName + " в " + destFile.getAbsolutePath());
            
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36");
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(30000);
            conn.setInstanceFollowRedirects(true);
            
            int responseCode = conn.getResponseCode();
            Log.d(TAG, "HTTP ответ: " + responseCode);
            
            if (responseCode != HttpURLConnection.HTTP_OK) {
                Log.e(TAG, "HTTP ошибка: " + responseCode);
                conn.disconnect();
                return false;
            }
            
            try (InputStream in = conn.getInputStream();
                 FileOutputStream out = new FileOutputStream(destFile)) {
                byte[] buffer = new byte[8192];
                int bytesRead;
                long totalBytes = 0;
                
                while ((bytesRead = in.read(buffer)) != -1) {
                    out.write(buffer, 0, bytesRead);
                    totalBytes += bytesRead;
                }
                out.flush();
                
                Log.d(TAG, "Скачано " + fileName + ": " + totalBytes + " байт (" + (totalBytes / 1024) + " KB)");
                
                // Проверяем размер (если < 10KB - скорее всего не .jar)
                if (totalBytes < 10240) {
                    Log.w(TAG, "Файл слишком маленький, возможно это не .jar");
                    destFile.delete();
                    return false;
                }
                
                return true;
            } finally {
                conn.disconnect();
            }
        } catch (Exception e) {
            Log.e(TAG, "Ошибка скачивания " + slug, e);
            return false;
        }
    }

    private static void post(Callback cb, String message) {
        if (cb != null) {
            new Handler(Looper.getMainLooper()).post(() -> cb.onProgress(message));
        }
    }
}
