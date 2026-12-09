package com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs;

import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import androidx.core.content.FileProvider;
import com.liskovsoft.appupdatechecker2.AppUpdateCheckerListener;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.smartyoutubetv2.common.R;
import org.json.JSONArray;
import org.json.JSONObject;

import javax.net.ssl.HttpsURLConnection;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Collections;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class ForkUpdateChannel {
    private static final long CHECK_INTERVAL_MS = 6L * 60 * 60 * 1000;
    private static final int MAX_RESPONSE_BYTES = 128 * 1024;
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final String APK_MIME = "application/vnd.android.package-archive";

    private final Context app;
    private final AppUpdateCheckerListener listener;
    private boolean checking;
    private boolean installing;
    private Release candidate;

    ForkUpdateChannel(Context context, AppUpdateCheckerListener listener) {
        this.app = context.getApplicationContext();
        this.listener = listener;
    }

    boolean check(boolean force) {
        if (checking || installing) {
            return false;
        }
        android.content.SharedPreferences prefs = app.getSharedPreferences("fork_update_check", Context.MODE_PRIVATE);
        long lastCheck = prefs.getLong("last_check_ms", 0);
        long now = System.currentTimeMillis();
        if (!force && now >= lastCheck && now - lastCheck < CHECK_INTERVAL_MS) {
            return false;
        }
        prefs.edit().putLong("last_check_ms", now).apply();
        checking = true;
        IO.execute(() -> {
            Release release = null;
            Exception error = null;
            try {
                release = findNewerRelease();
            } catch (Exception e) {
                error = new IOException(app.getString(R.string.fork_update_check_failed));
            }
            Release result = release;
            Exception failure = error;
            MAIN.post(() -> {
                checking = false;
                candidate = result;
                if (failure != null) {
                    listener.onUpdateError(failure);
                } else if (result == null) {
                    listener.onUpdateError(new IOException(AppUpdateCheckerListener.LATEST_VERSION));
                } else {
                    listener.onUpdateFound(result.tag, Collections.singletonList(
                            app.getString(R.string.fork_update_verified_channel)), result.url);
                }
            });
        });
        return true;
    }

    void install(Context context, String expectedTag) {
        if (context == null || installing) {
            return;
        }
        Release release = candidate;
        if (release == null || !release.tag.equals(expectedTag)) {
            MessageHelpers.showMessage(context, R.string.fork_update_recheck);
            return;
        }
        installing = true;
        // Start the system installer only after the user picked the app's "Install update" action,
        // and only after the download's digest and Android package identity were independently checked.
        IO.execute(() -> {
            File verified = null;
            try {
                verified = downloadVerified(release);
            } catch (Exception ignored) {
            }
            File apk = verified;
            MAIN.post(() -> {
                installing = false;
                if (apk == null) {
                    MessageHelpers.showMessage(context, R.string.fork_update_install_failed);
                    return;
                }
                try {
                    Uri uri = FileProvider.getUriForFile(app, ForkReleasePolicy.PACKAGE + ".updates", apk);
                    Intent installer = new Intent(Intent.ACTION_VIEW);
                    installer.setDataAndType(uri, APK_MIME);
                    installer.setClipData(ClipData.newRawUri("Verified SmartTube APK", uri));
                    installer.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    app.startActivity(installer.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                } catch (RuntimeException ignored) {
                    MessageHelpers.showMessage(context, R.string.fork_update_install_failed);
                }
            });
        });
    }

    private Release findNewerRelease() throws Exception {
        HttpsURLConnection connection = connect(new URI(ForkReleasePolicy.ENDPOINT));
        connection.setRequestProperty("Accept", "application/vnd.github+json");
        try {
            int status = connection.getResponseCode();
            if (status == 404) {
                return null; // Channel not published yet.
            }
            if (status != 200) {
                throw new IOException();
            }
            JSONObject release;
            try (InputStream input = connection.getInputStream()) {
                ByteArrayOutputStream response = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    if (response.size() + count > MAX_RESPONSE_BYTES) {
                        throw new IOException();
                    }
                    response.write(buffer, 0, count);
                }
                release = new JSONObject(response.toString("UTF-8"));
            }
            String tag = release.optString("tag_name");
            long version = ForkReleasePolicy.version(tag);
            if (release.optBoolean("draft", true) || release.optBoolean("prerelease", true)
                    || version <= installedVersion()) {
                return null;
            }
            JSONArray assets = release.getJSONArray("assets");
            Release candidateRelease = null;
            for (int i = 0; i < assets.length(); i++) {
                JSONObject asset = assets.getJSONObject(i);
                if (!ForkReleasePolicy.ASSET.equals(asset.optString("name"))) {
                    continue;
                }
                String url = asset.optString("browser_download_url");
                String digest = asset.optString("digest");
                long size = asset.optLong("size", -1);
                if (candidateRelease != null || !ForkReleasePolicy.isAsset(tag, url, digest, size)) {
                    throw new IOException();
                }
                candidateRelease = new Release(tag, version, url, digest.substring(7), size);
            }
            return candidateRelease;
        } finally {
            connection.disconnect();
        }
    }

    private HttpsURLConnection connect(URI uri) throws IOException {
        HttpsURLConnection connection = (HttpsURLConnection) uri.toURL().openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setRequestProperty("User-Agent", "SmartTube-Silence-Skip");
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(15000);
        return connection;
    }

    private File downloadVerified(Release release) throws Exception {
        File dir = new File(app.getCacheDir(), "fork-update");
        if (!dir.isDirectory() && !dir.mkdirs()) {
            throw new IOException();
        }
        // Remove previous copies only on a new explicit install attempt. The current overlay
        // needs its read grant to remain valid while the platform installer is still open.
        File[] previous = dir.listFiles();
        if (previous != null) {
            for (File file : previous) {
                if (file.getName().startsWith("verified-") && file.getName().endsWith(".apk")) {
                    file.delete();
                }
            }
        }
        File apk = File.createTempFile("verified-", ".apk", dir);
        boolean trusted = false;
        try {
            URI uri = new URI(release.url);
            for (int hop = 0; hop < 5 && ForkReleasePolicy.isDownloadHost(uri); hop++) {
                HttpsURLConnection connection = connect(uri);
                try {
                    int status = connection.getResponseCode();
                    if (status == 301 || status == 302 || status == 303 || status == 307 || status == 308) {
                        String location = connection.getHeaderField("Location");
                        if (location == null) {
                            throw new IOException();
                        }
                        uri = uri.resolve(location);
                        continue;
                    }
                    if (status != 200) {
                        throw new IOException();
                    }
                    MessageDigest hash = MessageDigest.getInstance("SHA-256");
                    long length = 0;
                    long deadline = android.os.SystemClock.elapsedRealtime() + 180000L;
                    try (InputStream input = connection.getInputStream(); FileOutputStream output = new FileOutputStream(apk)) {
                        byte[] buffer = new byte[16384];
                        int count;
                        while ((count = input.read(buffer)) != -1) {
                            length += count;
                            if (length > release.size || android.os.SystemClock.elapsedRealtime() > deadline) {
                                throw new IOException();
                            }
                            hash.update(buffer, 0, count);
                            output.write(buffer, 0, count);
                        }
                    }
                    if (length != release.size || !release.hash.equals(hex(hash.digest()))
                            || !matchesInstalledSigner(apk, release.version)) {
                        throw new IOException();
                    }
                    trusted = true;
                    return apk;
                } finally {
                    connection.disconnect();
                }
            }
            throw new IOException();
        } finally {
            if (!trusted) {
                apk.delete();
            }
        }
    }

    @SuppressWarnings("deprecation")
    private boolean matchesInstalledSigner(File apk, long version) throws PackageManager.NameNotFoundException {
        PackageManager pm = app.getPackageManager();
        int flags = Build.VERSION.SDK_INT >= 28 ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
        PackageInfo installed = pm.getPackageInfo(ForkReleasePolicy.PACKAGE, flags);
        PackageInfo replacement = pm.getPackageArchiveInfo(apk.getAbsolutePath(), flags);
        if (replacement == null || !ForkReleasePolicy.PACKAGE.equals(replacement.packageName)
                || packageVersion(replacement) != version || version <= packageVersion(installed)) {
            return false;
        }
        if (Build.VERSION.SDK_INT >= 28) {
            return installed.signingInfo != null && replacement.signingInfo != null
                    && installed.signingInfo.getApkContentsSigners().length == 1
                    && Arrays.equals(installed.signingInfo.getApkContentsSigners(),
                    replacement.signingInfo.getApkContentsSigners());
        }
        return installed.signatures != null && installed.signatures.length == 1
                && Arrays.equals(installed.signatures, replacement.signatures);
    }

    private long installedVersion() throws PackageManager.NameNotFoundException {
        return packageVersion(app.getPackageManager().getPackageInfo(ForkReleasePolicy.PACKAGE, 0));
    }

    @SuppressWarnings("deprecation")
    private static long packageVersion(PackageInfo pkg) {
        return Build.VERSION.SDK_INT >= 28 ? pkg.getLongVersionCode() : pkg.versionCode;
    }

    private static String hex(byte[] bytes) {
        StringBuilder out = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) {
            out.append(String.format(Locale.US, "%02x", value & 0xff));
        }
        return out.toString();
    }

    private static final class Release {
        final String tag;
        final long version;
        final String url;
        final String hash;
        final long size;

        Release(String tag, long version, String url, String hash, long size) {
            this.tag = tag;
            this.version = version;
            this.url = url;
            this.hash = hash;
            this.size = size;
        }
    }
}
