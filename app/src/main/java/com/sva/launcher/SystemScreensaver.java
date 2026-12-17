package com.sva.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;

/**
 * Ambient mode for the whole TV: makes jonbontv's screensaver (clock, weather, next match and
 * next event over the theme wallpaper or your photos) the one Fire OS starts when the TV is left
 * alone, also over other apps. Fire OS has no menu for this; the setting is the one documented
 * for third-party screensavers (secure "screensaver_components"). Uses WRITE_SECURE_SETTINGS,
 * granted once by firetv-optimizer.sh sva-inicio. The previous screensaver is kept to go back.
 */
final class SystemScreensaver {
    static final String KEY_COMPONENTS = "screensaver_components";
    static final String KEY_ENABLED = "screensaver_enabled";
    static final String PREF_PREVIOUS = "screensaverPreviousComponent";
    /** Amazon's own screensaver, used to go back when nothing else was saved. */
    static final String AMAZON = "com.amazon.bueller.photos/.daydream.ScreenSaverService";

    private SystemScreensaver() { }

    static String ours(Context context) {
        return new ComponentName(context, ScreensaverService.class).flattenToShortString();
    }

    static boolean canChange(Context context) { return AdbSwitch.canChange(context); }

    /** Pure: whether a screensaver_components value points at this app's screensaver. */
    static boolean isOurs(String components, String packageName) {
        if (components == null) return false;
        for (String part : components.split(",")) {
            String value = part.trim();
            int slash = value.indexOf('/');
            if (slash <= 0) continue;
            String pkg = value.substring(0, slash), cls = value.substring(slash + 1);
            if (packageName.equals(pkg) && (cls.equals(".ScreensaverService") || cls.endsWith(".ScreensaverService")))
                return true;
        }
        return false;
    }

    /** Pure: what to put back when switching ours off. */
    static String restoreValue(String saved) {
        return saved == null || saved.trim().isEmpty() ? AMAZON : saved.trim();
    }

    static boolean isOn(Context context) {
        return isOurs(Settings.Secure.getString(context.getContentResolver(), KEY_COMPONENTS), context.getPackageName());
    }

    /** Returns true when the system took the change. */
    static boolean set(Context context, SharedPreferences prefs, boolean on) {
        if (!canChange(context)) return false;
        try {
            String current = Settings.Secure.getString(context.getContentResolver(), KEY_COMPONENTS);
            if (on) {
                if (!isOurs(current, context.getPackageName()) && current != null && !current.trim().isEmpty())
                    prefs.edit().putString(PREF_PREVIOUS, current.trim()).apply();
                Settings.Secure.putString(context.getContentResolver(), KEY_COMPONENTS, ours(context));
                Settings.Secure.putInt(context.getContentResolver(), KEY_ENABLED, 1);
            } else {
                Settings.Secure.putString(context.getContentResolver(), KEY_COMPONENTS,
                        restoreValue(prefs.getString(PREF_PREVIOUS, "")));
            }
            return isOn(context) == on;
        } catch (RuntimeException refused) {
            return false;
        }
    }
}
