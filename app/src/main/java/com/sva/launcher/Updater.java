package com.sva.launcher;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.os.Build;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Self-update for the Fire TV build: the "firetv-latest" GitHub pre-release publishes the APK
 * and a version.json; when its versionCode is newer than the installed one, the APK is streamed
 * into a PackageInstaller session and Android asks the viewer to confirm the update.
 *
 * Updating in place only works when every build is signed with the same key (repository secret
 * FIRETV_DEBUG_KEYSTORE_BASE64); otherwise Android refuses and Sva must be reinstalled once.
 */
final class Updater {
    static final String RELEASE = "https://github.com/jonbondani/sva-launcher/releases/download/firetv-latest/";
    /** Test channel: builds from firetv-next, offered only when "Recibir versiones de pruebas" is on. */
    static final String TEST_RELEASE = "https://github.com/jonbondani/sva-launcher/releases/download/firetv-test/";
    static final String PREF_TEST_CHANNEL = "updateTestChannel";
    private static final String ACTION_STATUS = "com.sva.launcher.UPDATE_STATUS";
    private static final int MAX_APK_BYTES = 120 * 1024 * 1024;

    private Updater() { }

    static final class Release {
        final int versionCode;
        final String versionName;
        /** What changed since the previous release, one line each (may be empty). */
        final java.util.List<String> changes;
        /** Where its APK is downloaded from. */
        final String apk;
        Release(int versionCode, String versionName) { this(versionCode, versionName, java.util.Collections.emptyList()); }
        Release(int versionCode, String versionName, java.util.List<String> changes) {
            this(versionCode, versionName, changes, RELEASE + "sva-firetv.apk");
        }
        Release(int versionCode, String versionName, java.util.List<String> changes, String apk) {
            this.versionCode = versionCode;
            this.versionName = versionName;
            this.changes = changes;
            this.apk = apk;
        }
        boolean test() { return testBuild(versionName) >= 0; }
    }

    static final int MAX_CHANGES = 8;

    /** Pure: parses version.json as published by the release workflow. */
    static Release parse(String body) throws org.json.JSONException {
        return parse(body, RELEASE + "sva-firetv.apk");
    }

    static Release parse(String body, String apk) throws org.json.JSONException {
        JSONObject json = new JSONObject(body);
        int code = json.getInt("versionCode");
        java.util.List<String> changes = new java.util.ArrayList<>();
        org.json.JSONArray list = json.optJSONArray("changes");
        if (list != null) {
            for (int i = 0; i < list.length() && changes.size() < MAX_CHANGES; i++) {
                String line = list.optString(i, "").trim();
                if (!line.isEmpty()) changes.add(line);
            }
        }
        return new Release(code, json.optString("versionName", String.valueOf(code)), changes, apk);
    }

    /** Pure: N in a "4.0.1-test.N" name, or -1 for a stable build. */
    static int testBuild(String versionName) {
        if (versionName == null) return -1;
        int at = versionName.indexOf("-test.");
        if (at < 0) return -1;
        try { return Integer.parseInt(versionName.substring(at + 6).trim()); } catch (NumberFormatException e) { return 0; }
    }

    /**
     * Pure: whether a published build is newer than the installed one. Test builds share their
     * versionCode (stable + 1), so between two of them the build number decides.
     */
    static boolean isNewer(int code, String name, int installedCode, String installedName) {
        if (code != installedCode) return code > installedCode;
        return testBuild(name) > testBuild(installedName);
    }

    /** Pure: the newer of two releases (either may be null). */
    static Release newest(Release a, Release b) {
        if (a == null) return b;
        if (b == null) return a;
        return isNewer(b.versionCode, b.versionName, a.versionCode, a.versionName) ? b : a;
    }

    /** Pure: the changes as a bulleted block for a dialog, or "" when there are none. */
    static String changesText(java.util.List<String> changes) {
        if (changes == null || changes.isEmpty()) return "";
        StringBuilder out = new StringBuilder("Novedades:\n");
        for (String line : changes) out.append("• ").append(line).append('\n');
        return out.toString().trim();
    }

    interface Progress { void update(String message); }

    static int installedCode(Context context) {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return Build.VERSION.SDK_INT >= 28 ? (int) info.getLongVersionCode() : legacyCode(info);
        } catch (Exception ignored) {
            return 0;
        }
    }

    @SuppressWarnings("deprecation")
    private static int legacyCode(PackageInfo info) { return info.versionCode; }

    static String installedName(Context context) {
        try {
            return context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName;
        } catch (Exception ignored) {
            return "?";
        }
    }

    /** Android 8+: Sva needs the per-app "install unknown apps" permission to update itself. */
    static boolean canInstall(Context context) {
        return context.getPackageManager().canRequestPackageInstalls();
    }

    static void openInstallPermission(Context context) {
        Intent intent = new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                android.net.Uri.parse("package:" + context.getPackageName())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            context.startActivity(intent);
        } catch (Exception notOnThisDevice) {
            // Fire OS: Settings › My Fire TV › Developer options › Install unknown apps.
            try {
                context.startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception ignored) { }
        }
    }

    /** Blocking: reads version.json from the stable release. */
    static Release latest() throws Exception {
        return latest(false);
    }

    /** Blocking: the newest published build; with the test channel, stable or test, whichever is newer. */
    static Release latest(boolean testChannel) throws Exception {
        String body = new String(download(RELEASE + "version.json", 64 * 1024, null), StandardCharsets.UTF_8);
        Release stable = parse(body);
        if (!testChannel) return stable;
        try {
            String test = new String(download(TEST_RELEASE + "version.json", 64 * 1024, null), StandardCharsets.UTF_8);
            return newest(stable, parse(test, TEST_RELEASE + "sva-firetv-test.apk"));
        } catch (Exception noTestBuild) {
            return stable;
        }
    }

    static boolean testChannel(android.content.SharedPreferences preferences) {
        return preferences.getBoolean(PREF_TEST_CHANNEL, false);
    }

    /** Blocking: downloads the APK and hands it to the system installer (which asks to confirm). */
    static void install(Context context, Release release, Progress progress) throws Exception {
        installFile(context, download(context, release, progress), progress);
    }

    /** Where a background download of the next version is kept until it is installed. */
    static java.io.File pendingApk(Context context) {
        return new java.io.File(context.getApplicationContext().getCacheDir(), "sva-update.apk");
    }

    /** Blocking: downloads the release APK into the cache (used by the silent background check). */
    static java.io.File download(Context context, Release release, Progress progress) throws Exception {
        java.io.File target = pendingApk(context), partial = new java.io.File(target.getPath() + ".part");
        try (OutputStream out = new java.io.FileOutputStream(partial)) {
            downloadTo(release.apk, out, progress);
        }
        if (!partial.renameTo(target)) throw new IllegalStateException("No se pudo guardar la descarga.");
        return target;
    }

    /** Hands an already downloaded APK to the system installer. */
    static void installFile(Context context, java.io.File apk, Progress progress) throws Exception {
        Context app = context.getApplicationContext();
        PackageInstaller installer = app.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(app.getPackageName());
        int sessionId = installer.createSession(params);
        try (PackageInstaller.Session session = installer.openSession(sessionId)) {
            try (OutputStream out = session.openWrite("sva-firetv.apk", 0, apk.length());
                 InputStream in = new java.io.FileInputStream(apk)) {
                byte[] buffer = new byte[64 * 1024];
                int count;
                while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
                session.fsync(out);
            }
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            // The installer fills in status extras, so the PendingIntent must stay mutable on 12+.
            if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
            Intent status = new Intent(app, StatusReceiver.class).setAction(ACTION_STATUS);
            PendingIntent sender = PendingIntent.getBroadcast(app, sessionId, status, flags);
            progress.update("Instalando…");
            session.commit(sender.getIntentSender());
        } catch (Exception error) {
            try { installer.abandonSession(sessionId); } catch (Exception ignored) { }
            throw error;
        }
    }

    private static void downloadTo(String url, OutputStream out, Progress progress) throws Exception {
        HttpURLConnection connection = open(url);
        try {
            long total = connection.getContentLengthLong();
            try (InputStream input = connection.getInputStream()) {
                byte[] buffer = new byte[64 * 1024];
                long done = 0;
                int lastPercent = -1, count;
                while ((count = input.read(buffer)) != -1) {
                    out.write(buffer, 0, count);
                    done += count;
                    if (done > MAX_APK_BYTES) throw new IllegalStateException("La descarga es demasiado grande.");
                    if (total > 0) {
                        int percent = (int) (done * 100 / total);
                        if (percent != lastPercent && percent % 5 == 0) {
                            lastPercent = percent;
                            progress.update("Descargando… " + percent + " %");
                        }
                    }
                }
            }
        } finally {
            connection.disconnect();
        }
    }

    private static byte[] download(String url, int limit, Progress progress) throws Exception {
        HttpURLConnection connection = open(url);
        try (InputStream input = connection.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int total = 0, count;
            while ((count = input.read(buffer)) != -1) {
                total += count;
                if (total > limit) throw new IllegalStateException("Respuesta demasiado grande.");
                out.write(buffer, 0, count);
            }
            return out.toByteArray();
        } finally {
            connection.disconnect();
        }
    }

    /** GitHub release downloads redirect to another https host; HttpURLConnection follows that. */
    private static HttpURLConnection open(String url) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(30000);
        connection.setInstanceFollowRedirects(true);
        connection.setRequestProperty("User-Agent", "SvaLauncher-Updater");
        int code = connection.getResponseCode();
        if (code < 200 || code >= 300) {
            connection.disconnect();
            throw new IllegalStateException("GitHub respondió HTTP " + code);
        }
        return connection;
    }

    /** Receives the installer's result; asks the viewer to confirm when Android requires it. */
    public static final class StatusReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) {
            int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
                if (confirm != null) {
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    try { context.startActivity(confirm); } catch (Exception ignored) { }
                }
                return;
            }
            if (status == PackageInstaller.STATUS_SUCCESS) return;   // Sva restarts as the new version.
            String message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
            String text = status == PackageInstaller.STATUS_FAILURE_CONFLICT
                    || (message != null && message.contains("signatures"))
                    ? "No se pudo actualizar: esta versión está firmada con otra clave. Desinstala jonbontv e instálala de nuevo una vez."
                    : "No se pudo actualizar" + (message == null ? "." : ": " + message);
            Tr.toast(context, text, android.widget.Toast.LENGTH_LONG).show();
        }
    }
}
