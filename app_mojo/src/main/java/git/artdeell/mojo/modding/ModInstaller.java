package git.artdeell.mojo.modding;

import android.content.Context;
import android.net.Uri;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

import git.artdeell.mojo.Tools;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.instances.Instances;

public final class ModInstaller {

    private ModInstaller() {}

    /** Папка mods текущего профиля (инстанса). Фолбэк — общий .minecraft/mods. */
    public static File getModsDir(Context ctx) {
        File gameDir = null;
        try {
            Instance inst = Instances.loadSelectedInstance();
            if (inst != null) gameDir = inst.getGameDirectory();
        } catch (Throwable ignored) {}
        if (gameDir == null) gameDir = new File(Tools.DIR_GAME_NEW); // <root>/.minecraft
        File mods = new File(gameDir, "mods");
        if (!mods.exists()) mods.mkdirs();
        return mods;
    }

    /** Копирует выбранный .jar в папку mods. Вызывать из UI‑потока после выбора файла. */
    public static void installFromUri(Context ctx, Uri uri) {
        if (uri == null) return;
        String name = displayName(ctx, uri);
        if (name == null) name = "manual_mod.jar";
        if (!name.toLowerCase().endsWith(".jar")) {
            Toast.makeText(ctx, "❌ Нужен файл .jar (мод). Выбран: " + name, Toast.LENGTH_LONG).show();
            return;
        }
        File dest = new File(getModsDir(ctx), name);
        try (InputStream in = ctx.getContentResolver().openInputStream(uri);
             OutputStream out = new FileOutputStream(dest)) {
            if (in == null) throw new IllegalStateException("input null");
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) != -1) out.write(buf, 0, r);
            out.flush();
            Toast.makeText(ctx, "✅ Мод добавлен: " + name, Toast.LENGTH_LONG).show();
        } catch (Exception ex) {
            Toast.makeText(ctx, "❌ Не удалось добавить мод: " + ex.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private static String displayName(Context ctx, Uri uri) {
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
