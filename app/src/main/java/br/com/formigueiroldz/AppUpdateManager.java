package br.com.formigueiroldz;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class AppUpdateManager {
    interface Listener {
        void appUpdateAvailable(Release release);
        void appCheckFinished();
        void appDownloadReady();
        void appDownloadFailed();
    }

    static final class Release {
        final String version, url, sha256;
        Release(String version, String url, String sha256) {
            this.version = version;
            this.url = url;
            this.sha256 = sha256;
        }
    }

    private static final String LATEST = "https://api.github.com/repos/ludezam/Formigueiro-LDZ/releases/latest";
    private static final String DOWNLOAD_BASE = "https://github.com/ludezam/Formigueiro-LDZ/releases/download/";
    private static final Pattern VERSION = Pattern.compile("^v?(\\d+)\\.(\\d+)\\.(\\d+)(?:[-+].*)?$");
    private static final int MAX_APK_BYTES = 100 * 1024 * 1024;
    private final Context context;
    private final Listener listener;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile boolean closed;

    AppUpdateManager(Context context, Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
    }

    static File updateFile(Context context) {
        return new File(new File(context.getCacheDir(), "app-update"), "update.apk");
    }

    void checkOnLaunch() {
        worker.execute(() -> {
            Release result = null;
            HttpURLConnection connection = null;
            try {
                connection = connect(LATEST);
                connection.setRequestProperty("Accept", "application/vnd.github+json");
                if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) return;
                ByteArrayOutputStream body = new ByteArrayOutputStream();
                try (InputStream in = connection.getInputStream()) {
                    byte[] buffer = new byte[8192];
                    int n;
                    while ((n = in.read(buffer)) != -1) {
                        if (body.size() + n > 256_000) throw new IllegalStateException("Response too large");
                        body.write(buffer, 0, n);
                    }
                }
                JSONObject release = new JSONObject(new String(body.toByteArray(), StandardCharsets.UTF_8));
                String tag = release.getString("tag_name");
                PackageInfo installed = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
                if (!tag.matches("v[0-9]+\\.[0-9]+\\.[0-9]+")
                        || release.optBoolean("draft") || release.optBoolean("prerelease")
                        || compareVersions(tag, installed.versionName) <= 0) return;
                String filename = context.getPackageName().endsWith(".tv")
                    ? "Formigueiro-LDZ-android-tv.apk" : "Formigueiro-LDZ-celular.apk";
                String expectedUrl = DOWNLOAD_BASE + tag + "/" + filename;
                JSONArray assets = release.getJSONArray("assets");
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject asset = assets.getJSONObject(i);
                    String digest = asset.optString("digest", "");
                    if (filename.equals(asset.optString("name"))
                            && expectedUrl.equals(asset.optString("browser_download_url"))
                            && digest.matches("sha256:[a-fA-F0-9]{64}")) {
                        result = new Release(tag, expectedUrl, digest.substring(7));
                        break;
                    }
                }
            } catch (Exception ignored) {
                // The game remains available without a network connection.
            } finally {
                if (connection != null) connection.disconnect();
                Release found = result;
                post(() -> {
                    if (found != null) listener.appUpdateAvailable(found);
                    else listener.appCheckFinished();
                });
            }
        });
    }

    private static int compareVersions(String first, String second) {
        Matcher a = VERSION.matcher(first == null ? "" : first);
        Matcher b = VERSION.matcher(second == null ? "" : second);
        if (!a.matches() || !b.matches()) return 0;
        try {
            for (int i = 1; i <= 3; i++) {
                int comparison = Long.compare(Long.parseLong(a.group(i)), Long.parseLong(b.group(i)));
                if (comparison != 0) return comparison;
            }
        } catch (NumberFormatException ignored) { }
        return 0;
    }

    private HttpURLConnection connect(String url) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(30000);
        connection.setRequestProperty("User-Agent", "Formigueiro-LDZ-Android");
        return connection;
    }

    void download(Release release) {
        worker.execute(() -> {
            HttpURLConnection connection = null;
            File destination = updateFile(context);
            File temporary = new File(destination.getParentFile(), "download.part.apk");
            try {
                if (!destination.getParentFile().isDirectory() && !destination.getParentFile().mkdirs())
                    throw new IllegalStateException("Cannot create update directory");
                connection = connect(release.url);
                if (connection.getResponseCode() != HttpURLConnection.HTTP_OK)
                    throw new IllegalStateException("Download unavailable");
                if (!"https".equalsIgnoreCase(connection.getURL().getProtocol()))
                    throw new IllegalStateException("Insecure redirect");
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                int total = 0;
                try (InputStream in = connection.getInputStream(); FileOutputStream out = new FileOutputStream(temporary)) {
                    byte[] buffer = new byte[16384];
                    int n;
                    while ((n = in.read(buffer)) != -1) {
                        if (closed || Thread.currentThread().isInterrupted() || n > MAX_APK_BYTES - total)
                            throw new IllegalStateException("Download stopped or too large");
                        total += n;
                        digest.update(buffer, 0, n);
                        out.write(buffer, 0, n);
                    }
                    out.getFD().sync();
                }
                StringBuilder hex = new StringBuilder(64);
                for (byte value : digest.digest()) hex.append(String.format(java.util.Locale.ROOT, "%02x", value & 255));
                if (!hex.toString().equalsIgnoreCase(release.sha256) || !isValidUpdate(temporary, release.version))
                    throw new IllegalStateException("Invalid APK");
                if (destination.exists() && !destination.delete()) throw new IllegalStateException("Cannot replace APK");
                if (!temporary.renameTo(destination)) throw new IllegalStateException("Cannot store APK");
                post(listener::appDownloadReady);
            } catch (Exception ignored) {
                if (temporary.exists()) temporary.delete();
                post(listener::appDownloadFailed);
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
    }

    @SuppressWarnings("deprecation")
    private boolean isValidUpdate(File file, String releaseVersion) {
        try {
            PackageManager manager = context.getPackageManager();
            int flags = Build.VERSION.SDK_INT >= 28
                ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
            PackageInfo installed = manager.getPackageInfo(context.getPackageName(), flags);
            PackageInfo candidate = manager.getPackageArchiveInfo(file.getAbsolutePath(), flags);
            if (candidate == null || !context.getPackageName().equals(candidate.packageName)) return false;
            long currentCode = Build.VERSION.SDK_INT >= 28 ? installed.getLongVersionCode() : installed.versionCode;
            long nextCode = Build.VERSION.SDK_INT >= 28 ? candidate.getLongVersionCode() : candidate.versionCode;
            if (nextCode <= currentCode || compareVersions(candidate.versionName, installed.versionName) <= 0
                    || compareVersions(candidate.versionName, releaseVersion) != 0) return false;
            Signature[] current = Build.VERSION.SDK_INT >= 28
                ? installed.signingInfo.getApkContentsSigners() : installed.signatures;
            Signature[] next = Build.VERSION.SDK_INT >= 28
                ? candidate.signingInfo.getApkContentsSigners() : candidate.signatures;
            if (current == null || next == null || current.length == 0) return false;
            Set<Signature> currentSet = new HashSet<>(Arrays.asList(current));
            return currentSet.equals(new HashSet<>(Arrays.asList(next)));
        } catch (Exception ignored) { return false; }
    }

    private void post(Runnable action) {
        if (!closed) main.post(() -> { if (!closed) action.run(); });
    }

    void close() {
        closed = true;
        worker.shutdownNow();
        main.removeCallbacksAndMessages(null);
    }
}
