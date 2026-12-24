package git.artdeell.mojo.modding;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import git.artdeell.mojo.MojoApplication;

public final class OptimizationManager {
    private static final String TAG = "OptimizationManager";
    
    // Моды для установки (без Sodium - он может крашиться на GL4ES)
    private static final String[] MOD_SLUGS = {"lithium", "ferritecore", "entityculling", "immediatelyfast"};

    public interface Callback {
        void onProgress(String msg);
        void onDone(int installed, int failed);
    }

    public static void autoInstallMods(Context ctx, String mcVersion, Callback cb) {
        MojoApplication.sExecutorService.submit(() -> {
            File modsDir = ModInstaller.getModsDir(ctx);
            Log.d(TAG, "Installing mods to: " + modsDir.getAbsolutePath());
            Log.d(TAG, "Mods dir exists: " + modsDir.exists() + ", can write: " + modsDir.canWrite());
            
            int ok = 0, fail = 0;
            
            for (String slug : MOD_SLUGS) {
                post(cb, "🔍 " + slug + "...");
                try {
                    String url = findDownloadUrl(slug, mcVersion);
                    if (url == null) {
                        fail++;
                        Log.w(TAG, slug + " not found for version " + mcVersion);
                        continue;
                    }
                    
                    String fileName = slug + "-" + mcVersion + ".jar";
                    File destFile = new File(modsDir, fileName);
                    
                    Log.d(TAG, "Downloading " + slug + " from " + url + " to " + destFile.getAbsolutePath());
                    downloadFile(url, destFile);
                    ok++;
                    Log.d(TAG, slug + " installed successfully, size: " + destFile.length() + " bytes");
                    post(cb, "✅ " + slug);
                } catch (Exception ex) {
                    fail++;
                    Log.e(TAG, "Failed to install " + slug, ex);
                    post(cb, "❌ " + slug + ": " + ex.getMessage());
                }
            }
            
            final int fOk = ok, fFail = fail;
            new Handler(Looper.getMainLooper()).post(() -> cb.onDone(fOk, fFail));
        });
    }

    private static String findDownloadUrl(String slug, String mcVersion) throws Exception {
        String gameVer = URLEncoder.encode("[\"" + mcVersion + "\"]", StandardCharsets.UTF_8.name());
        String loaders = URLEncoder.encode("[\"fabric\"]", StandardCharsets.UTF_8.name());
        String apiUrl = "https://api.modrinth.com/v2/project/" + slug + 
                       "/version?game_versions=" + gameVer + "&loaders=" + loaders;
        
        Log.d(TAG, "Modrinth API: " + apiUrl);
        
        String response = httpGet(apiUrl);
        JSONObject json = new JSONObject(response);
        JSONArray versions = json.optJSONArray("hits");
        
        if (versions == null || versions.length() == 0) {
            Log.w(TAG, "No versions found for " + slug + " " + mcVersion);
            return null;
        }
        
        JSONObject latest = versions.getJSONObject(0);
        JSONArray files = latest.getJSONArray("files");
        
        for (int i = 0; i < files.length(); i++) {
            JSONObject file = files.getJSONObject(i);
            String url = file.optString("url", "");
            if (url.endsWith(".jar")) {
                Log.d(TAG, "Found download URL for " + slug + ": " + url);
                return url;
            }
        }
        
        if (files.length() > 0) {
            String url = files.getJSONObject(0).getString("url");
            Log.d(TAG, "Using first file URL for " + slug + ": " + url);
            return url;
        }
        
        return null;
    }

    private static String httpGet(String urlString) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlString).openConnection();
        conn.setRequestProperty("User-Agent", "KordinsLauncher/1.0");
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(15000);
        
        try (InputStream in = conn.getInputStream()) {
            byte[] buffer = new byte[8192];
            StringBuilder sb = new StringBuilder();
            int bytesRead;
            while ((bytesRead = in.read(buffer)) != -1) {
                sb.append(new String(buffer, 0, bytesRead, StandardCharsets.UTF_8));
            }
            return sb.toString();
        }
    }

    private static void downloadFile(String urlString, File dest) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlString).openConnection();
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(30000);
        
        try (InputStream in = conn.getInputStream();
             FileOutputStream out = new FileOutputStream(dest)) {
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = in.read(buffer)) != -1) {
                out.write(buffer, 0, bytesRead);
            }
            out.flush();
            Log.d(TAG, "Downloaded " + dest.getName() + " (" + dest.length() + " bytes)");
        }
    }

    private static void post(Callback cb, String message) {
        if (cb != null) {
            new Handler(Looper.getMainLooper()).post(() -> cb.onProgress(message));
        }
    }
}
