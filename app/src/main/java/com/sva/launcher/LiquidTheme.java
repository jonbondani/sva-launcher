package com.sva.launcher;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;

/** Shared palette (neutral graphite and system blue, after tvOS), typography and focus motion. */
final class LiquidTheme {
    private static Typeface semiboldFont;
    static final String PREF_MODE = "liquidGlassMode";
    static final String SYSTEM = "system";
    static final String LIGHT = "light";
    static final String DARK = "dark";

    private LiquidTheme() { }

    private static Typeface regularFont, boldFont, displayFont;

    /**
     * Interface text: Inter (a free typeface in the spirit of Apple's SF Pro), semibold like tvOS labels.
     * Falls back to the bundled Manrope if the variable font cannot be loaded.
     */
    static Typeface font(Context context) {
        synchronized (LiquidTheme.class) {
            if (semiboldFont == null) semiboldFont = inter(context, 600);
            return semiboldFont;
        }
    }

    /** Body text and secondary lines. */
    static Typeface regular(Context context) {
        synchronized (LiquidTheme.class) {
            if (regularFont == null) regularFont = inter(context, 400);
            return regularFont;
        }
    }

    /** Headings and titles, bold like tvOS section titles. */
    static Typeface bold(Context context) {
        synchronized (LiquidTheme.class) {
            if (boldFont == null) boldFont = inter(context, 700);
            return boldFont;
        }
    }

    /** Large numerals (the clock): light and wide, as on the Apple TV screensaver. */
    static Typeface display(Context context) {
        synchronized (LiquidTheme.class) {
            if (displayFont == null) displayFont = inter(context, 400);
            return displayFont;
        }
    }

    private static Typeface inter(Context context, int weight) {
        int res = weight >= 700 ? R.font.inter_bold : weight >= 550 ? R.font.inter_semibold : R.font.inter_regular;
        try {
            Typeface face = context.getResources().getFont(res);
            if (face != null) return face;
        } catch (RuntimeException ignored) { }
        try {
            return context.getResources().getFont(R.font.manrope_semibold);
        } catch (RuntimeException e) {
            return Typeface.DEFAULT;
        }
    }

    static int alertDialogTheme(Context context) {
        return isLight(context) ? R.style.SvaLightAlertDialogTheme : R.style.SvaAlertDialogTheme;
    }

    static boolean isLight(Context context) {
        String mode = context.getSharedPreferences("launcher", Context.MODE_PRIVATE)
                .getString(PREF_MODE, SYSTEM);
        if (LIGHT.equals(mode)) return true;
        if (DARK.equals(mode)) return false;
        int nightMask = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return nightMask == Configuration.UI_MODE_NIGHT_NO;
    }

    static int background(Context context) { return isLight(context) ? 0xFFF2F2F7 : 0xFF0B0B0F; }
    static int surface(Context context) { return isLight(context) ? 0xE9FFFFFF : 0xB81C1C1E; }
    static int raisedSurface(Context context) { return isLight(context) ? 0xFFFFFFFF : 0xE02C2C2E; }
    static int text(Context context) { return isLight(context) ? 0xFF1C1C1E : 0xFFFFFFFF; }
    static int secondaryText(Context context) { return isLight(context) ? 0xFF6E6E73 : 0xFFAEAEB2; }
    static int border(Context context) { return isLight(context) ? 0x26000000 : 0x40FFFFFF; }
    static int accent(Context context) {
        int seasonal = Season.accent(season(context), isLight(context));
        if (seasonal != 0) return seasonal;
        return isLight(context) ? 0xFF007AFF : 0xFF409CFF;
    }

    /** The seasonal theme on screen today: the user's pick, or the date's when set to automatic. */
    static String season(Context context) {
        java.util.Calendar now = java.util.Calendar.getInstance();
        String choice = context.getSharedPreferences("launcher", Context.MODE_PRIVATE)
                .getString(Season.PREF, Season.AUTO);
        return Season.resolve(choice, now.get(java.util.Calendar.MONTH) + 1, now.get(java.util.Calendar.DAY_OF_MONTH));
    }

    /** The built-in wallpaper for the current theme. */
    static int wallpaperRes(Context context) {
        switch (season(context)) {
            case Season.AUTUMN: return R.drawable.season_autumn;
            case Season.HALLOWEEN: return R.drawable.season_halloween;
            case Season.CHRISTMAS: return R.drawable.season_christmas;
            case Season.WINTER: return R.drawable.season_winter;
            case Season.SPRING: return R.drawable.season_spring;
            case Season.SUMMER: return R.drawable.season_summer;
            default: return R.drawable.mountain_wallpaper;
        }
    }
    static int lavender(Context context) { return secondaryText(context); }

    // Liquid Glass tiles: mostly see-through over the blurred wallpaper, brighter when focused.
    static int glassTint(Context context) { return isLight(context) ? 0x6BFFFFFF : 0x24FFFFFF; }
    static int glassFocusedTint(Context context) { return isLight(context) ? 0xEBFFFFFF : 0x5CFFFFFF; }
    static int glassRim(Context context) { return isLight(context) ? 0x8CFFFFFF : 0x38FFFFFF; }
    static int glassFocusedRim(Context context) { return 0xF2FFFFFF; }
    /** The dock: a little more frosted than tiles so its labels stay readable. */
    static int glassBarTint(Context context) { return isLight(context) ? 0x8CFFFFFF : 0x33FFFFFF; }

    static Drawable scenicBackground(Context context) { return pageBackdrop(context); }

    /**
     * Background for the launcher's own screens (Partidos, Ajustes, juegos...): the same wallpaper as
     * Home, cropped like Home, under an even veil so the panels on top stay readable.
     */
    static Drawable pageBackdrop(Context context) { return backdrop(context, isLight(context)); }

    /** The same backdrop, always dark: for screens that draw white text (the weather forecast). */
    static Drawable darkBackdrop(Context context) { return backdrop(context, false); }

    private static Drawable backdrop(Context context, boolean light) {
        GradientDrawable veil = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                light ? new int[]{0xB8F2F4F7, 0xC7F2F4F7, 0xD6F2F4F7}
                      : new int[]{0x8C0A0D16, 0xA30A0D16, 0xBF0A0D16});
        Bitmap wallpaper = wallpaperBitmap(context);
        if (wallpaper == null) {
            GradientDrawable plain = new GradientDrawable();
            plain.setColor(light ? 0xFFF2F4F7 : 0xFF11151C);
            return plain;
        }
        return new LayerDrawable(new Drawable[]{new CenterCrop(wallpaper), veil});
    }

    // One decoded copy of the current wallpaper, shared by every screen (RGB_565: half the memory).
    private static Bitmap cachedWallpaper;
    private static int cachedWallpaperRes;

    static synchronized Bitmap wallpaperBitmap(Context context) {
        int res = wallpaperRes(context);
        if (cachedWallpaper != null && cachedWallpaperRes == res) return cachedWallpaper;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inPreferredConfig = Bitmap.Config.RGB_565;
        options.inScaled = false;
        try {
            cachedWallpaper = BitmapFactory.decodeResource(context.getResources(), res, options);
            cachedWallpaperRes = res;
        } catch (OutOfMemoryError e) {
            cachedWallpaper = null;
        }
        return cachedWallpaper;
    }

    /** Draws a bitmap filling its bounds without stretching (like ImageView centerCrop). */
    static final class CenterCrop extends Drawable {
        private final Bitmap bitmap;
        private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        private final Matrix matrix = new Matrix();

        CenterCrop(Bitmap bitmap) { this.bitmap = bitmap; }

        @Override protected void onBoundsChange(android.graphics.Rect bounds) {
            float scale = Math.max(bounds.width() / (float) bitmap.getWidth(),
                    bounds.height() / (float) bitmap.getHeight());
            matrix.setScale(scale, scale);
            matrix.postTranslate(bounds.left + (bounds.width() - bitmap.getWidth() * scale) / 2f,
                    bounds.top + (bounds.height() - bitmap.getHeight() * scale) / 2f);
        }
        @Override public void draw(Canvas canvas) {
            canvas.save();
            canvas.clipRect(getBounds());
            canvas.drawBitmap(bitmap, matrix, paint);
            canvas.restore();
        }
        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); }
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    static void animateFocus(android.view.View view, boolean focused) {
        view.animate().cancel();
        // tvOS-style focus: the item lifts towards the viewer (slight zoom and a deeper shadow).
        float scale = focused ? 1.08f : 1f;
        view.animate().scaleX(scale).scaleY(scale)
                .translationZ(focused ? dp(view.getContext(), 10) : 0)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f))
                .setDuration(android.animation.ValueAnimator.areAnimatorsEnabled() ? 200 : 0).start();
    }

    /** Focus animation for controls contained by a fixed rounded panel. */
    static void animateContainedFocus(android.view.View view, boolean focused) {
        view.animate().cancel();
        view.animate().scaleX(1f).scaleY(1f)
                .translationZ(focused ? dp(view.getContext(), 4) : 0)
                .setInterpolator(new android.view.animation.DecelerateInterpolator())
                .setDuration(android.animation.ValueAnimator.areAnimatorsEnabled() ? 140 : 0).start();
    }
}
