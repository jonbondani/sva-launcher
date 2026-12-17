package com.sva.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * "Seguir viendo" without Stremio: the apps the viewer opened last (MaxPlayer, Movistar+, DAZN...),
 * newest first. Apps do not say what they play, so only the app and when are kept, on the TV.
 */
final class RecentApps {
    static final String PREFS = "recentApps";
    static final String KEY = "list";
    /** Home preference: show the row (on by default). */
    static final String PREF_SHOW = "showRecentApps";
    static final int MAX = 8;
    /** The same app seen again within this time does not rewrite the list. */
    static final long REWRITE_MS = 60_000L;

    /** Launchers, settings, the store and system screens are not something you "keep watching". */
    private static final Set<String> SKIP = new HashSet<>(Arrays.asList(
            "android", "com.android.systemui", "com.android.settings", "com.android.tv.settings",
            "com.amazon.tv.launcher", "com.amazon.tv.settings", "com.amazon.tv.settings.v2",
            "com.amazon.venezia", "com.android.vending", "com.amazon.tv.oobe",
            "com.amazon.tv.notificationcenter", "com.amazon.vizzini", "com.amazon.alexa.youtube.app",
            "com.google.android.tvlauncher", "com.google.android.apps.tv.launcherx",
            "com.android.packageinstaller", "com.google.android.packageinstaller",
            "com.amazon.tv.inputpreference.service", "com.amazon.device.settings"));

    static final class Entry {
        final String packageName;
        final long at;
        Entry(String packageName, long at) { this.packageName = packageName; this.at = at; }
    }

    private RecentApps() { }

    static boolean skipped(String packageName, String ownPackage) {
        return packageName == null || packageName.isEmpty() || packageName.equals(ownPackage)
                || SKIP.contains(packageName);
    }

    /** Pure: "pkg|time;pkg|time" newest first, unreadable parts dropped. */
    static List<Entry> parse(String stored) {
        List<Entry> out = new ArrayList<>();
        if (stored == null || stored.isEmpty()) return out;
        Set<String> seen = new HashSet<>();
        for (String part : stored.split(";")) {
            int bar = part.lastIndexOf('|');
            if (bar <= 0) continue;
            String pkg = part.substring(0, bar).trim();
            try {
                long at = Long.parseLong(part.substring(bar + 1).trim());
                if (!pkg.isEmpty() && seen.add(pkg)) out.add(new Entry(pkg, at));
            } catch (NumberFormatException ignored) { }
        }
        return out;
    }

    static String format(List<Entry> entries) {
        StringBuilder out = new StringBuilder();
        for (Entry entry : entries) {
            if (out.length() > 0) out.append(';');
            out.append(entry.packageName).append('|').append(entry.at);
        }
        return out.toString();
    }

    /** Pure: the list with this app moved to the front at this time, at most MAX long. */
    static String add(String stored, String packageName, long now) {
        List<Entry> entries = parse(stored);
        List<Entry> next = new ArrayList<>();
        next.add(new Entry(packageName, now));
        for (Entry entry : entries) {
            if (next.size() >= MAX) break;
            if (!entry.packageName.equals(packageName)) next.add(entry);
        }
        return format(next);
    }

    /** Pure: whether a sighting needs writing (a different app in front, or a minute later). */
    static boolean needsWrite(String stored, String packageName, long now) {
        List<Entry> entries = parse(stored);
        if (entries.isEmpty()) return true;
        Entry first = entries.get(0);
        return !first.packageName.equals(packageName) || now - first.at >= REWRITE_MS;
    }

    /** Remembers that this app was opened or is in front now (launchable apps only). */
    static void record(Context context, String packageName) {
        if (skipped(packageName, context.getPackageName())) return;
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String stored = prefs.getString(KEY, "");
        long now = System.currentTimeMillis();
        if (!needsWrite(stored, packageName, now)) return;
        if (!launchable(context.getPackageManager(), packageName)) return;
        prefs.edit().putString(KEY, add(stored, packageName, now)).apply();
    }

    /** The recent apps still installed, newest first. */
    static List<Entry> recent(Context context, int max) {
        PackageManager pm = context.getPackageManager();
        List<Entry> out = new ArrayList<>();
        for (Entry entry : parse(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, ""))) {
            if (out.size() >= max) break;
            if (skipped(entry.packageName, context.getPackageName())) continue;
            if (launchable(pm, entry.packageName)) out.add(entry);
        }
        return out;
    }

    static void clear(Context context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply();
    }

    static boolean launchable(PackageManager pm, String packageName) {
        try {
            return pm.getLeanbackLaunchIntentForPackage(packageName) != null
                    || pm.getLaunchIntentForPackage(packageName) != null;
        } catch (Exception e) {
            return false;
        }
    }

    /** Pure: "Ahora", "Hace 5 min", "Hace 2 h", "Ayer", "Hace 3 días". */
    static String ago(long then, long now) {
        long minutes = Math.max(0, (now - then) / 60_000L);
        if (minutes < 2) return "Ahora";
        if (minutes < 60) return String.format(Locale.ROOT, "Hace %d min", minutes);
        long hours = minutes / 60;
        if (hours < 24) return String.format(Locale.ROOT, "Hace %d h", hours);
        long days = hours / 24;
        return days == 1 ? "Ayer" : String.format(Locale.ROOT, "Hace %d días", days);
    }
}
