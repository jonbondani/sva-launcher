package com.sva.launcher;

import android.accessibilityservice.AccessibilityService;
import android.app.ActivityOptions;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

/**
 * Reopens Sva when the TV's built-in launcher handles the Home button.
 *
 * Android holds back a plain startActivity right after a HOME press (the five-second
 * "app switch" delay), which is why Amazon's home used to show for a moment. A PendingIntent
 * fired by an alarm is sent by the system and is exempt, so Sva is reopened through an exact
 * alarm. It fires at once only when the global {@code alarm_manager_constants} contains
 * {@code min_futurity=0} (set over ADB by {@code firetv-optimizer.sh sva-inicio}); without it
 * the alarm still works, just a few seconds later. Meanwhile the stock home is covered with a
 * plain overlay so it is never seen. Technique adapted from dumbtv (MIT).
 */
public final class LauncherOverrideService extends AccessibilityService {
    private static final long REOPEN_THROTTLE_MS = 1000L;
    /**
     * Shortly after boot the stock home is usually on screen before the system binds this
     * service, so its "home appeared" event is never seen; and pressing Home while that home is
     * already showing changes no window, so nothing arrives later either. Within this time after
     * boot, connecting opens Sva once unless some window was already seen.
     */
    static final long BOOT_CATCH_UP_MS = 10 * 60_000L;
    private static final long CATCH_UP_DELAY_MS = 2_000L;
    private boolean sawWindowSinceConnect;
    /** Upper bound for the cover, so a failed launch can never leave the screen blank. */
    private static final long COVER_MAX_MS = 1500L;
    private static final long UNCOVER_DELAY_MS = 120L;
    private static final int COVER_COLOR = 0xFF0B0F17;
    private static final String[] STOCK_LAUNCHERS = {
            "com.google.android.tvlauncher",
            "com.google.android.apps.tv.launcherx",
            "com.google.android.leanbacklauncher",
            "com.google.android.leanbacklauncher.recommendations"
    };
    /**
     * Fire OS (Fire TV Stick, Cube and Fire TV Edition televisions). Fire OS ignores third-party
     * HOME activities, so this override is the only route. Its home is HomeActivity_vNext.
     */
    static final String AMAZON_LAUNCHER = "com.amazon.tv.launcher";
    private long lastReopenAt;
    /** The running service, so Sva can ask the system for its power menu (restart / power off). */
    private static volatile LauncherOverrideService running;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable uncover = this::uncover;
    private View cover;

    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        running = this;
        // Turned on again on purpose: a fresh start for the crash safety net.
        CrashWatch.clear(this);
        // The viewer wants Sva on Home: put it back if an update or a force-stop drops it.
        HomeRepair.markWanted(this, true);
        sawWindowSinceConnect = false;
        handler.postDelayed(() -> {
            if (catchUpAtConnect(SystemClock.elapsedRealtime(), sawWindowSinceConnect, CrashWatch.tooManyCrashes(this))) {
                android.util.Log.i("SvaHomeOverride", "boot catch-up: opening jonbontv");
                lastReopenAt = SystemClock.uptimeMillis();
                reopen();
            }
        }, CATCH_UP_DELAY_MS);
        try {
            View view = new View(this);
            view.setBackgroundColor(COVER_COLOR);
            view.setVisibility(View.GONE);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.OPAQUE);
            lp.windowAnimations = 0;
            ((WindowManager) getSystemService(WINDOW_SERVICE)).addView(view, lp);
            cover = view;
        } catch (Exception noOverlay) {
            cover = null;   // Still works, the stock home is just visible for a moment.
        }
    }

    /** Switched off from Settings or the script: a deliberate "off", so HomeRepair leaves it off. */
    @Override public boolean onUnbind(Intent intent) {
        HomeRepair.markUnbound(this);
        return super.onUnbind(intent);
    }

    @Override public void onDestroy() {
        handler.removeCallbacks(uncover);
        if (cover != null) {
            try { ((WindowManager) getSystemService(WINDOW_SERVICE)).removeView(cover); } catch (Exception ignored) { }
            cover = null;
        }
        if (running == this) running = null;
        super.onDestroy();
    }

    /** Window after Sva opens Amazon's own screens during which Amazon's home is not bounced. */
    static final long ALLOW_STOCK_HOME_MS = 3_000L;
    private static volatile long allowStockHomeUntil;

    /** Sva is about to open Amazon Settings (or similar): let Amazon's home show for a moment. */
    static void allowStockHomeBriefly() {
        allowStockHomeUntil = SystemClock.uptimeMillis() + ALLOW_STOCK_HOME_MS;
    }

    /** Pure: is Amazon's home allowed on screen at {@code now}? */
    static boolean stockHomeAllowed(long now, long until) {
        return until > 0 && now <= until;
    }

    /** True while the system has the override bound in this process. */
    static boolean isConnected() { return running != null; }

    /** Opens the system power menu; false when the accessibility service is not enabled. */
    static boolean showPowerMenu() {
        LauncherOverrideService service = running;
        return service != null && service.performGlobalAction(GLOBAL_ACTION_POWER_DIALOG);
    }

    /** True when the alarm used to reopen Sva fires immediately (min_futurity=0 set over ADB). */
    static boolean instantHome(Context context) {
        try {
            String constants = Settings.Global.getString(context.getContentResolver(), "alarm_manager_constants");
            return constants != null && constants.replace(" ", "").contains("min_futurity=0");
        } catch (Exception ignored) {
            return false;
        }
    }

    /** Pure: open Sva when the service connects soon after boot and nothing has shown since. */
    static boolean catchUpAtConnect(long sinceBootMs, boolean sawWindow, boolean tooManyCrashes) {
        return sinceBootMs < BOOT_CATCH_UP_MS && !sawWindow && !tooManyCrashes;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        CharSequence packageName = event.getPackageName();
        if (packageName == null) return;
        String pkg = packageName.toString();
        if (!"com.android.systemui".equals(pkg) && !"android".equals(pkg)) sawWindowSinceConnect = true;

        CharSequence className = event.getClassName();
        if (!isStockHome(pkg, className == null ? null : className.toString())) {
            if ("com.android.systemui".equals(pkg) || "android".equals(pkg)) return;
            if (getPackageName().equals(pkg)) {
                // Sva is on screen: drop the cover once its first frame has had time to draw.
                handler.removeCallbacks(uncover);
                handler.postDelayed(uncover, UNCOVER_DELAY_MS);
            } else {
                // The viewer opened something else: a queued reopen must not pull them back.
                cancelReopen();
                uncover();
                // Remembered for "Seguir viendo" on Home (only the app and when, kept on the TV).
                try { RecentApps.record(this, pkg); } catch (RuntimeException ignored) { }
            }
            return;
        }

        if (stockHomeAllowed(SystemClock.uptimeMillis(), allowStockHomeUntil)) {
            // Sva itself just opened Amazon's Settings, which on Fire OS 7 pass through Amazon's
            // home on the way in: that is not the Home button, so stay out of the way.
            uncover();
            return;
        }
        if (CrashWatch.tooManyCrashes(this)) {
            // Sva keeps crashing: leave the TV's own home screen alone for now. Only a pause: once
            // the crashes are older than the window, Home opens Sva again (switching the override
            // off for good here left the viewer on Amazon's home until they ran sva-inicio).
            uncover();
            return;
        }
        long now = SystemClock.uptimeMillis();
        if (now - lastReopenAt < REOPEN_THROTTLE_MS) return;
        lastReopenAt = now;
        showCover();
        reopen();
    }

    private void reopen() {
        try {
            AlarmManager alarms = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
            if (android.os.Build.VERSION.SDK_INT >= 31 && !alarms.canScheduleExactAlarms()) {
                startActivity(homeIntent());   // Android 12+ without exact alarms (not Fire OS).
                return;
            }
            alarms.setExact(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime(), reopenIntent());
        } catch (Exception noExactAlarms) {
            // Android 12+ without the exact-alarm permission: fall back to a direct start.
            try { startActivity(homeIntent()); } catch (Exception ignored) { uncover(); }
        }
    }

    private void cancelReopen() {
        try {
            ((AlarmManager) getSystemService(Context.ALARM_SERVICE)).cancel(reopenIntent());
        } catch (Exception ignored) { }
    }

    private Intent homeIntent() {
        return new Intent(this, MainActivity.class)
                .putExtra(MainActivity.EXTRA_FROM_HOME, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    }

    private PendingIntent reopenIntent() {
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        android.os.Bundle options = ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle();
        return PendingIntent.getActivity(this, 0, homeIntent(), flags, options);
    }

    private void showCover() {
        if (cover == null) return;
        cover.setVisibility(View.VISIBLE);
        handler.removeCallbacks(uncover);
        handler.postDelayed(uncover, COVER_MAX_MS);
    }

    private void uncover() {
        handler.removeCallbacks(uncover);
        if (cover != null) cover.setVisibility(View.GONE);
    }

    /**
     * True only for the stock home screen itself. On Fire OS 8 televisions Amazon's launcher
     * package also holds the side menu (NavigationActivity) and the whole Settings grid
     * (MainSettingsActivity): reacting to the package alone would bounce every one of them back to
     * Sva and leave Settings unreachable. So for Amazon only HomeActivity counts; a window with no
     * class name is left alone (at worst Amazon's home shows, never a locked-out Settings).
     */
    static boolean isStockHome(String packageName, String className) {
        if (AMAZON_LAUNCHER.equals(packageName)) {
            return className != null && className.startsWith(AMAZON_LAUNCHER + ".ui.HomeActivity");
        }
        for (String candidate : STOCK_LAUNCHERS) {
            if (candidate.equals(packageName)) return true;
        }
        return false;
    }

    @Override public void onInterrupt() { }
}
