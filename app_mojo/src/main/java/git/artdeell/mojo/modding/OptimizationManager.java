package git.artdeell.mojo.modding;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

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
    private static final String[] MOD_SLUGS = {"sodium", "lithium", "ferritecore", "entityculling", "immediatelyfast"};

    public interface Callback {
        void onProgress(String msg);
        void onDone(int installed, int failed);
    }

    public static void autoInstallMods(Context ctx, String mcVersion, Callback cb) {
        MojoApplication.sExecutorService.submit(() -> {
            File modsDir = ModInstaller.getModsDir(ctx);
            int ok = 0, fail = 0;
            
            for (String slug : MOD_SLUGS) {
                post(cb, "🔍 " + slug + "...");
                try {
                    String url = findDownloadUrl(slug, mcVersion);
                    if (url == null) {
                        fail++;
                        continue;
                    }
                    String fileName = slug + "-" + mcVersion + ".jar";
                    downloadFile(url, new File(modsDir, fileName));
                    ok++;
                    post(cb, "✅ " + slug);
                } catch (Exception ex) {
                    fail++;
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
        
        String response = httpGet(apiUrl);
        JSONObject json = new JSONObject(response);
        JSONArray versions = json.optJSONArray("hits");
        
        if (versions == null || versions.length() == 0) return null;
        
        JSONObject latest = versions.getJSONObject(0);
        JSONArray files = latest.getJSONArray("files");
        
        for (int i = 0; i < files.length(); i++) {
            JSONObject file = files.getJSONObject(i);
            String url = file.optString("url", "");
            if (url.endsWith(".jar")) return url;
        }
        return files.getJSONObject(0).getString("url");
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
        }
    }

    private static void post(Callback cb, String message) {
        if (cb != null) {
            new Handler(Looper.getMainLooper()).post(() -> cb.onProgress(message));
        }
    }
}
