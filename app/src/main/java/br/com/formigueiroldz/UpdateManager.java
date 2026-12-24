package br.com.formigueiroldz;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class UpdateManager {
    interface Listener {
        void updateFound(int version, String url, boolean wifi);
        void updateInstalled(int version);
        void updateFailed();
    }

    private static final String MANIFEST_URL = "https://raw.githubusercontent.com/ludezam/Formigueiro-LDZ/main/content/manifest.json";
    private static final int MAX_PACK_BYTES = 512_000;
    private final Context context;
    private final Listener listener;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final android.content.SharedPreferences prefs;

    UpdateManager(Context context, Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
        prefs = this.context.getSharedPreferences("formigueiro_updates", Context.MODE_PRIVATE);
    }

    void checkForUpdates() {
        long last = prefs.getLong("checked_at", 0);
        if (System.currentTimeMillis() - last < 6L * 60L * 60L * 1000L) return;
        worker.execute(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(MANIFEST_URL).openConnection();
                connection.setConnectTimeout(4500);
                connection.setReadTimeout(4500);
                connection.setRequestProperty("User-Agent", "Formigueiro-LDZ-Android");
                connection.setRequestProperty("Accept", "application/json");
                if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) return;
                JSONObject manifest = new JSONObject(new String(readLimited(connection.getInputStream(), MAX_PACK_BYTES), StandardCharsets.UTF_8));
                int version = manifest.getInt("version");
                String url = manifest.getString("url");
                prefs.edit().putLong("checked_at", System.currentTimeMillis()).apply();
                if (version > prefs.getInt("content_version", 0) && url.startsWith("https://")) {
                    boolean wifi = hasWifiConnection();
                    main.post(() -> listener.updateFound(version, url, wifi));
                }
            } catch (Exception ignored) {
                // Offline play remains available; a later launch will check again.
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
    }

    void download(int version, String url) {
        worker.execute(() -> {
            HttpURLConnection connection = null;
            File temporary = new File(context.getFilesDir(), "figures.json.part");
            File destination = new File(context.getFilesDir(), "figures.json");
            try {
                connection = (HttpURLConnection) new URL(url).openConnection();
                connection.setConnectTimeout(9000);
                connection.setReadTimeout(12000);
                connection.setRequestProperty("User-Agent", "Formigueiro-LDZ-Android");
                if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) throw new IllegalStateException("Download unavailable");
                byte[] data = readLimited(connection.getInputStream(), MAX_PACK_BYTES);
                JSONObject pack = new JSONObject(new String(data, StandardCharsets.UTF_8));
                if (!pack.has("figures") || pack.getJSONArray("figures").length() == 0) throw new IllegalArgumentException("Empty content pack");
                try (FileOutputStream out = new FileOutputStream(temporary)) { out.write(data); out.getFD().sync(); }
                if (destination.exists() && !destination.delete()) throw new IllegalStateException("Could not replace content pack");
                if (!temporary.renameTo(destination)) throw new IllegalStateException("Could not install content pack");
                prefs.edit().putInt("content_version", version).apply();
                main.post(() -> listener.updateInstalled(version));
            } catch (Exception error) {
                if (temporary.exists()) temporary.delete();
                main.post(listener::updateFailed);
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
    }

    private boolean hasWifiConnection() {
        try {
            ConnectivityManager manager = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            Network active = manager == null ? null : manager.getActiveNetwork();
            NetworkCapabilities caps = active == null || manager == null ? null : manager.getNetworkCapabilities(active);
            return caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
        } catch (Exception ignored) { return false; }
    }

    private byte[] readLimited(InputStream input, int max) throws Exception {
        try (InputStream in = input; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int total = 0, read;
            while ((read = in.read(buffer)) != -1) {
                total += read;
                if (total > max) throw new IllegalArgumentException("Content pack is too large");
                out.write(buffer, 0, read);
            }
            return out.toByteArray();
        }
    }

    void close() { worker.shutdownNow(); }
}
