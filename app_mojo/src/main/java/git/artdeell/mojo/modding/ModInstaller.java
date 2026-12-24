package git.artdeell.mojo.modding;

import android.content.Context;
import android.net.Uri;
import android.util.Log;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

import git.artdeell.mojo.Tools;
import git.artdeell.mojo.prefs.LauncherPreferences;

public final class ModInstaller {
    private static final String TAG = "ModInstaller";

    private ModInstaller() {}

    /** Получает папку mods текущего выбранного инстанса */
    public static File getModsDir(Context ctx) {
        // Получаем имя текущего инстанса из SharedPreferences
        String instanceName = LauncherPreferences.DEFAULT_PREF.getString(
            LauncherPreferences.PREF_KEY_CURRENT_INSTANCE, ""
        );
        
        Log.d(TAG, "Current instance name: " + instanceName);
        
        File modsDir;
        
        if (!instanceName.isEmpty()) {
            // Путь: DIR_GAME_HOME/instances/<instanceName>/mods
            modsDir = new File(Tools.DIR_GAME_HOME, "instances/" + instanceName + "/mods");
            Log.d(TAG, "Mods dir from instance: " + modsDir.getAbsolutePath());
        } else {
            // Фолбэк: общая папка .minecraft/mods
            modsDir = new File(Tools.DIR_GAME_NEW, "mods");
            Log.d(TAG, "Mods dir fallback: " + modsDir.getAbsolutePath());
        }
        
        // Создаем папку если её нет
        if (!modsDir.exists()) {
            boolean created = modsDir.mkdirs();
            Log.d(TAG, "Created mods dir: " + modsDir.getAbsolutePath() + " (success: " + created + ")");
        }
        
        return modsDir;
    }

    /** Копирует выбранный .jar в папку mods текущего инстанса */
    public static void installFromUri(Context ctx, Uri uri) {
        if (uri == null) {
            Toast.makeText(ctx, "❌ Файл не выбран", Toast.LENGTH_LONG).show();
            return;
        }
        
        String name = getDisplayName(ctx, uri);
        if (name == null) name = "manual_mod.jar";
        
        if (!name.toLowerCase().endsWith(".jar")) {
            Toast.makeText(ctx, "❌ Нужен файл .jar (мод). Выбран: " + name, Toast.LENGTH_LONG).show();
            return;
        }
        
        File modsDir = getModsDir(ctx);
        File dest = new File(modsDir, name);
        
        Log.d(TAG, "Installing mod: " + name + " to " + dest.getAbsolutePath());
        
        try (InputStream in = ctx.getContentResolver().openInputStream(uri);
             OutputStream out = new FileOutputStream(dest)) {
            if (in == null) throw new IllegalStateException("input null");
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) != -1) out.write(buf, 0, r);
            out.flush();
            Toast.makeText(ctx, "✅ Мод добавлен: " + name + "\n📁 " + modsDir.getAbsolutePath(), Toast.LENGTH_LONG).show();
            Log.d(TAG, "Mod installed successfully: " + dest.getAbsolutePath());
        } catch (Exception ex) {
            Toast.makeText(ctx, "❌ Не удалось добавить мод: " + ex.getMessage(), Toast.LENGTH_LONG).show();
            Log.e(TAG, "Failed to install mod", ex);
        }
    }

    private static String getDisplayName(Context ctx, Uri uri) {
        try (android.database.Cursor c = ctx.getContentResolver()
                .query(uri, new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int i = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                if (i >= 0) return c.getString(i);
            }
        } catch (Exception ignored) {}
        
        String last = uri.getLastPathSegment();
        if (last != null && last.contains("/")) last = last.substring(last.lastIndexOf('/') + 1);
        return last;
    }
}
