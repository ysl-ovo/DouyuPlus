package io.github.ysl_ovo.douyuplus.views;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.widget.SeekBar;
import android.widget.Switch;
import de.robv.android.xposed.XposedHelpers;

/**
 * 斗鱼Plus 设置中心统一主题检测、深浅色调色板与原生控件样式工厂。
 */
public final class SettingsTheme {
    private SettingsTheme() {}

    /**
     * 统一检测当前是否处于深色模式：
     * 优先反射斗鱼内部主题状态 BaseThemeUtils.i()，失败后回退系统 uiMode。
     */
    public static boolean isDarkMode(Context ctx, ClassLoader cl) {
        ClassLoader[] loaders = (ctx != null && ctx.getClassLoader() != null && ctx.getClassLoader() != cl)
                ? new ClassLoader[]{cl, ctx.getClassLoader()}
                : new ClassLoader[]{cl};

        for (ClassLoader loader : loaders) {
            if (loader == null) continue;
            try {
                Class<?> themeUtils = XposedHelpers.findClass("com.douyu.lib.theme.BaseThemeUtils", loader);
                Object res = XposedHelpers.callStaticMethod(themeUtils, "i");
                if (res instanceof Boolean) {
                    return (Boolean) res;
                }
            } catch (Throwable ignored) {}
        }

        try {
            if (ctx != null) {
                int nightMask = ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
                return nightMask == Configuration.UI_MODE_NIGHT_YES;
            }
        } catch (Throwable ignored) {}
        return false;
    }

    public static Palette of(boolean isDark) {
        return Palette.of(isDark);
    }

    public static final class Palette {
        public final boolean isDark;
        public final int dialogBg;
        public final int headerBg;
        public final int cardBg;
        public final int cardStroke;
        public final int entryRowBg;
        public final int sectionTitle;
        public final int textPrimary;
        public final int textSecondary;
        public final int textMuted;
        public final int divider;
        public final int accent;
        public final int accentPressed;
        public final int accentSoftBg;
        public final int secondaryBtnBg;
        public final int secondaryBtnText;
        public final int ripple;
        public final int switchTrackOn;
        public final int switchTrackOff;
        public final int switchThumbOn;
        public final int switchThumbOff;
        public final int chipBg;
        public final int chipText;
        public final int closeBtnBg;
        public final int closeBtnIcon;

        private Palette(
                boolean isDark,
                int dialogBg,
                int headerBg,
                int cardBg,
                int cardStroke,
                int entryRowBg,
                int sectionTitle,
                int textPrimary,
                int textSecondary,
                int textMuted,
                int divider,
                int accent,
                int accentPressed,
                int accentSoftBg,
                int secondaryBtnBg,
                int secondaryBtnText,
                int ripple,
                int switchTrackOn,
                int switchTrackOff,
                int switchThumbOn,
                int switchThumbOff,
                int chipBg,
                int chipText,
                int closeBtnBg,
                int closeBtnIcon
        ) {
            this.isDark = isDark;
            this.dialogBg = dialogBg;
            this.headerBg = headerBg;
            this.cardBg = cardBg;
            this.cardStroke = cardStroke;
            this.entryRowBg = entryRowBg;
            this.sectionTitle = sectionTitle;
            this.textPrimary = textPrimary;
            this.textSecondary = textSecondary;
            this.textMuted = textMuted;
            this.divider = divider;
            this.accent = accent;
            this.accentPressed = accentPressed;
            this.accentSoftBg = accentSoftBg;
            this.secondaryBtnBg = secondaryBtnBg;
            this.secondaryBtnText = secondaryBtnText;
            this.ripple = ripple;
            this.switchTrackOn = switchTrackOn;
            this.switchTrackOff = switchTrackOff;
            this.switchThumbOn = switchThumbOn;
            this.switchThumbOff = switchThumbOff;
            this.chipBg = chipBg;
            this.chipText = chipText;
            this.closeBtnBg = closeBtnBg;
            this.closeBtnIcon = closeBtnIcon;
        }

        public static Palette of(boolean isDark) {
            return isDark ? DARK : LIGHT;
        }
    }

    private static final Palette LIGHT = new Palette(
            false,
            0xFFF4F5F7,
            0xFFFFFFFF,
            0xFFFFFFFF,
            0xFFEAECEF,
            0xFFFFFFFF,
            0xFF6E7480,
            0xFF1D2129,
            0xFF78808C,
            0xFF9BA3AF,
            0xFFEEF0F3,
            0xFFFF5D23,
            0xFFE64E18,
            0x1AFF5D23,
            0xFFEDEFF2,
            0xFF3B414D,
            0x1A000000,
            0xFFFF5D23,
            0xFFD2D6DE,
            0xFFFFFFFF,
            0xFFFFFFFF,
            0xFFF1F3F6,
            0xFF5A6270,
            0xFFF0F2F5,
            0xFF5A6270
    );

    private static final Palette DARK = new Palette(
            true,
            0xFF121316,
            0xFF1B1D22,
            0xFF1C1E24,
            0xFF292C35,
            0xFF1E1F24,
            0xFF8E95A5,
            0xFFF0F2F5,
            0xFF969DA9,
            0xFF6E7582,
            0xFF282B33,
            0xFFFF6D38,
            0xFFE55A27,
            0x26FF6D38,
            0xFF282B33,
            0xFFD8DCE3,
            0x24FFFFFF,
            0xFFFF6D38,
            0xFF3A3F4B,
            0xFFFFFFFF,
            0xFFC9CFD9,
            0xFF262932,
            0xFFB0B7C3,
            0xFF262932,
            0xFFB8BFC9
    );

    public static int dp(Context ctx, float dp) {
        return Math.round(dp * ctx.getResources().getDisplayMetrics().density);
    }

    public static float dpF(Context ctx, float dp) {
        return dp * ctx.getResources().getDisplayMetrics().density;
    }

    public static GradientDrawable roundedRect(int fill, float radiusPx, int strokePx, int strokeColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(fill);
        if (radiusPx > 0f) {
            gd.setCornerRadius(radiusPx);
        }
        if (strokePx > 0) {
            gd.setStroke(strokePx, strokeColor);
        }
        return gd;
    }

    public static GradientDrawable radiiRect(int fill, float[] radii, int strokePx, int strokeColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(fill);
        if (radii != null) {
            gd.setCornerRadii(radii);
        }
        if (strokePx > 0) {
            gd.setStroke(strokePx, strokeColor);
        }
        return gd;
    }

    public static Drawable rippleRoundedRect(int fill, int rippleColor, float radiusPx) {
        GradientDrawable content = roundedRect(fill, radiusPx, 0, Color.TRANSPARENT);
        GradientDrawable mask = roundedRect(Color.WHITE, radiusPx, 0, Color.TRANSPARENT);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    public static Drawable rippleOverlay(int rippleColor, float radiusPx) {
        GradientDrawable mask = roundedRect(Color.WHITE, radiusPx, 0, Color.TRANSPARENT);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), null, mask);
    }

    public static Drawable rippleWithBackground(Drawable baseBg, int rippleColor) {
        GradientDrawable mask = roundedRect(Color.WHITE, 0f, 0, Color.TRANSPARENT);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), baseBg, mask);
    }

    /**
     * 创建统一定制胶囊样式开关，绕开宿主 Activity 浅/深色 Theme 对原生 Switch 颜色的干扰。
     */
    public static Switch createStyledSwitch(Context ctx, Palette p) {
        int trackW = dp(ctx, 44);
        int trackH = dp(ctx, 24);
        float trackRadius = dpF(ctx, 12);

        GradientDrawable trackOn = roundedRect(p.switchTrackOn, trackRadius, 0, Color.TRANSPARENT);
        trackOn.setSize(trackW, trackH);

        GradientDrawable trackOff = roundedRect(p.switchTrackOff, trackRadius, 0, Color.TRANSPARENT);
        trackOff.setSize(trackW, trackH);

        StateListDrawable track = new StateListDrawable();
        track.addState(new int[]{android.R.attr.state_checked}, trackOn);
        track.addState(new int[]{}, trackOff);

        int thumbDiameter = dp(ctx, 18);
        int thumbInset = dp(ctx, 3);
        int thumbStroke = p.isDark ? 0 : Math.max(1, dp(ctx, 0.5f));
        int thumbStrokeColor = 0x18000000;

        GradientDrawable thumbOnShape = new GradientDrawable();
        thumbOnShape.setShape(GradientDrawable.OVAL);
        thumbOnShape.setColor(p.switchThumbOn);
        thumbOnShape.setSize(thumbDiameter, thumbDiameter);
        if (thumbStroke > 0) {
            thumbOnShape.setStroke(thumbStroke, thumbStrokeColor);
        }

        GradientDrawable thumbOffShape = new GradientDrawable();
        thumbOffShape.setShape(GradientDrawable.OVAL);
        thumbOffShape.setColor(p.switchThumbOff);
        thumbOffShape.setSize(thumbDiameter, thumbDiameter);
        if (thumbStroke > 0) {
            thumbOffShape.setStroke(thumbStroke, thumbStrokeColor);
        }

        StateListDrawable thumb = new StateListDrawable();
        thumb.addState(new int[]{android.R.attr.state_checked}, new InsetDrawable(thumbOnShape, thumbInset));
        thumb.addState(new int[]{}, new InsetDrawable(thumbOffShape, thumbInset));

        Switch sw = new Switch(ctx);
        sw.setShowText(false);
        sw.setText("");
        sw.setThumbTintList(null);
        sw.setTrackTintList(null);
        sw.setThumbDrawable(thumb);
        sw.setTrackDrawable(track);
        sw.setSwitchMinWidth(trackW);
        sw.setMinimumWidth(0);
        sw.setMinimumHeight(0);
        sw.setPadding(0, 0, 0, 0);
        return sw;
    }

    /**
     * 创建统一定制滑块样式，绕开宿主浅/深色 Theme 干扰，与胶囊开关风格保持一致。
     */
    public static SeekBar createStyledSeekBar(Context ctx, Palette p) {
        int trackH = dp(ctx, 4);
        float trackRadius = dpF(ctx, 2);

        GradientDrawable bgShape = roundedRect(p.switchTrackOff, trackRadius, 0, Color.TRANSPARENT);
        bgShape.setSize(-1, trackH);

        GradientDrawable progShape = roundedRect(p.accent, trackRadius, 0, Color.TRANSPARENT);
        progShape.setSize(-1, trackH);
        ClipDrawable progClip = new ClipDrawable(progShape, Gravity.START, ClipDrawable.HORIZONTAL);

        LayerDrawable progressDrawable = new LayerDrawable(new Drawable[]{bgShape, progClip});
        progressDrawable.setId(0, android.R.id.background);
        progressDrawable.setId(1, android.R.id.progress);
        progressDrawable.setLayerHeight(0, trackH);
        progressDrawable.setLayerGravity(0, Gravity.CENTER_VERTICAL);
        progressDrawable.setLayerHeight(1, trackH);
        progressDrawable.setLayerGravity(1, Gravity.CENTER_VERTICAL);

        int thumbSize = dp(ctx, 16);
        int thumbStroke = dp(ctx, 2);
        GradientDrawable thumb = new GradientDrawable();
        thumb.setShape(GradientDrawable.OVAL);
        thumb.setColor(Color.WHITE);
        thumb.setSize(thumbSize, thumbSize);
        thumb.setStroke(thumbStroke, p.accent);

        SeekBar sb = new SeekBar(ctx);
        sb.setSplitTrack(false);
        sb.setProgressTintList(null);
        sb.setProgressBackgroundTintList(null);
        sb.setThumbTintList(null);
        sb.setProgressDrawable(progressDrawable);
        sb.setThumb(thumb);
        sb.setThumbOffset(thumbSize / 2);
        int padH = thumbSize / 2;
        int padV = dp(ctx, 6);
        sb.setPadding(padH, padV, padH, padV);
        return sb;
    }

    /**
     * 创建二级单选弹窗所需的精致圆形单选图标。
     */
    public static Drawable createRadioDotDrawable(Context ctx, Palette p, boolean selected) {
        int size = dp(ctx, 20);
        float strokePx = dpF(ctx, selected ? 2f : 1.5f);
        int ringColor = selected ? p.accent : p.textMuted;
        int dotColor = p.accent;
        return new RadioDotDrawable(size, strokePx, ringColor, dotColor, selected);
    }

    private static final class RadioDotDrawable extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int sizePx;
        private final float strokePx;
        private final int ringColor;
        private final int dotColor;
        private final boolean selected;

        RadioDotDrawable(int sizePx, float strokePx, int ringColor, int dotColor, boolean selected) {
            this.sizePx = sizePx;
            this.strokePx = strokePx;
            this.ringColor = ringColor;
            this.dotColor = dotColor;
            this.selected = selected;
        }

        @Override
        public int getIntrinsicWidth() {
            return sizePx;
        }

        @Override
        public int getIntrinsicHeight() {
            return sizePx;
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            float cx = b.exactCenterX();
            float cy = b.exactCenterY();
            float rOuter = Math.min(b.width(), b.height()) * 0.5f - strokePx;
            if (rOuter <= 0f) return;

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(strokePx);
            paint.setColor(ringColor);
            canvas.drawCircle(cx, cy, rOuter, paint);

            if (selected) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(dotColor);
                canvas.drawCircle(cx, cy, rOuter * 0.54f, paint);
            }
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
            invalidateSelf();
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            paint.setColorFilter(colorFilter);
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    /**
     * 创建清晰圆润的折叠指示箭头 (向下/向上折线)。
     */
    public static Drawable createChevronDrawable(Context ctx, int color, boolean pointingUp) {
        int size = dp(ctx, 14);
        float strokePx = dpF(ctx, 1.6f);
        return new ChevronDrawable(size, strokePx, color, pointingUp);
    }

    private static final class ChevronDrawable extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final int sizePx;
        private final boolean pointingUp;

        ChevronDrawable(int sizePx, float strokePx, int color, boolean pointingUp) {
            this.sizePx = sizePx;
            this.pointingUp = pointingUp;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(strokePx);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setColor(color);
        }

        @Override
        public int getIntrinsicWidth() {
            return sizePx;
        }

        @Override
        public int getIntrinsicHeight() {
            return sizePx;
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            float cx = b.exactCenterX();
            float cy = b.exactCenterY();
            float s = Math.min(b.width(), b.height());
            if (s <= 0f) return;

            float halfW = s * 0.28f;
            float halfH = s * 0.14f;
            path.reset();
            if (pointingUp) {
                path.moveTo(cx - halfW, cy + halfH);
                path.lineTo(cx, cy - halfH);
                path.lineTo(cx + halfW, cy + halfH);
            } else {
                path.moveTo(cx - halfW, cy - halfH);
                path.lineTo(cx, cy + halfH);
                path.lineTo(cx + halfW, cy - halfH);
            }
            canvas.drawPath(path, paint);
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
            invalidateSelf();
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            paint.setColorFilter(colorFilter);
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
