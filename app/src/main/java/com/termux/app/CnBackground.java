package com.termux.app;

import android.content.Context;

import com.termux.R;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import java.util.Random;

/**
 * 中文优化版: 终端全新背景。
 * 默认背景跟随配色主题；其余 10 套为自绘场景背景，均为深色调保证终端文字清晰可读。
 */
public class CnBackground {

    private static final String PREFS = "cn_background";
    private static final String KEY_INDEX = "index";

    /** 可选背景总数（含默认）。 */
    public static final int COUNT = 11;

    /** 每套背景配套的终端配色：背景、前景文字、光标、强调色与 16 色 ANSI。 */
    public static final class Palette {
        public final int background;
        public final int foreground;
        public final int cursor;
        public final int accent;
        public final int[] ansi;

        Palette(int background, int foreground, int cursor, int accent, int[] ansi) {
            this.background = background;
            this.foreground = foreground;
            this.cursor = cursor;
            this.accent = accent;
            this.ansi = ansi;
        }
    }

    private static Bitmap sCachedBitmap;
    private static int sCachedIndex = -1;
    private static int sCachedW;
    private static int sCachedH;

    public static int getIndex(Context context) {
        int i = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_INDEX, 0);
        return (i < 0 || i >= COUNT) ? 0 : i;
    }

    public static void setIndex(Context context, int index) {
        if (index < 0 || index >= COUNT) index = 0;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(KEY_INDEX, index).apply();
    }

    public static int nameRes(int index) {
        switch (index) {
            case 1: return R.string.cn_bg_aurora;
            case 2: return R.string.cn_bg_nebula;
            case 3: return R.string.cn_bg_dusk;
            case 4: return R.string.cn_bg_neon;
            case 5: return R.string.cn_bg_ink;
            case 6: return R.string.cn_bg_forest;
            case 7: return R.string.cn_bg_glass;
            case 8: return R.string.cn_bg_sunset;
            case 9: return R.string.cn_bg_snow;
            case 10: return R.string.cn_bg_rain;
            default: return R.string.cn_bg_default;
        }
    }

    public static int descRes(int index) {
        switch (index) {
            case 1: return R.string.cn_bg_aurora_desc;
            case 2: return R.string.cn_bg_nebula_desc;
            case 3: return R.string.cn_bg_dusk_desc;
            case 4: return R.string.cn_bg_neon_desc;
            case 5: return R.string.cn_bg_ink_desc;
            case 6: return R.string.cn_bg_forest_desc;
            case 7: return R.string.cn_bg_glass_desc;
            case 8: return R.string.cn_bg_sunset_desc;
            case 9: return R.string.cn_bg_snow_desc;
            case 10: return R.string.cn_bg_rain_desc;
            default: return R.string.cn_bg_default_desc;
        }
    }

    public static String name(Context context, int index) {
        return context.getString(nameRes(index));
    }

    public static String desc(Context context, int index) {
        return context.getString(descRes(index));
    }

    /** 每套背景对应的深色基调，用于状态栏、输入栏与窗口底色保持协调。 */
    public static int barColor(Context context, int index) {
        return palette(context, index).background;
    }

    public static int currentBarColor(Context context) {
        return barColor(context, getIndex(context));
    }

    private static int mixColor(int a, int b, float t) {
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int r = Math.round(ar + (br - ar) * t);
        int g = Math.round(ag + (bg - ag) * t);
        int bl = Math.round(ab + (bb - ab) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    private static int lightenColor(int c, float t) {
        return mixColor(c, 0xFFFFFFFF, t);
    }

    private static Palette themePalette(Context context) {
        CnTheme.Theme t = CnTheme.get(context);
        int accent = t.accent;
        int[] ansi = {
            0xFF10151F, 0xFFE06C75, 0xFF98C379, 0xFFE5C07B,
            accent, mixColor(accent, 0xFFC678DD, 0.55f), lightenColor(accent, 0.22f), 0xFFD7DEE8,
            0xFF5C6370, 0xFFFF7B86, 0xFFB5E890, 0xFFF5D48E,
            lightenColor(accent, 0.28f), mixColor(accent, 0xFFD88EF0, 0.5f),
            lightenColor(accent, 0.45f), 0xFFFFFFFF
        };
        return new Palette(t.topBar, 0xFFE6ECF5, accent, accent, ansi);
    }

    /**
     * 获取背景配套的终端配色。
     * index 0 跟随配色主题；其余场景各自带一套协调的前景、光标、强调色与 16 色 ANSI，
     * 切换背景时文字颜色不再固定为冷白，保证在任何场景上都清晰、耐看。
     */
    public static Palette palette(Context context, int index) {
        switch (index) {
            case 1:
                return new Palette(0xFF07111F, 0xFFE4F7EF, 0xFF6FFFD0, 0xFF3DFFB0, new int[]{
                    0xFF0C1B2A, 0xFFFF7A93, 0xFF6BE8A8, 0xFFF2E38A,
                    0xFF6FB7FF, 0xFFB58CFF, 0xFF5FE0DC, 0xFFD7E6F2,
                    0xFF4A6478, 0xFFFF9DB1, 0xFF9AF5C4, 0xFFFFF0A8,
                    0xFF98CCFF, 0xFFD0B3FF, 0xFF8FF0EC, 0xFFF4FAFF});
            case 2:
                return new Palette(0xFF070A18, 0xFFE8ECFF, 0xFFB9A6FF, 0xFF8A6BFF, new int[]{
                    0xFF120F2B, 0xFFFF6E9C, 0xFF6FE0B0, 0xFFF5D98A,
                    0xFF7AA6FF, 0xFFC08CFF, 0xFF6FD8F0, 0xFFDDE3F5,
                    0xFF4B4A75, 0xFFFF92B6, 0xFF96F0CB, 0xFFFFE8A6,
                    0xFFA3C2FF, 0xFFD9B3FF, 0xFF9BE8FA, 0xFFF7F9FF});
            case 3:
                return new Palette(0xFF1C0D24, 0xFFFFE8D8, 0xFFFFB07A, 0xFFFF9A5C, new int[]{
                    0xFF231326, 0xFFFF7D7D, 0xFFB8D48A, 0xFFFFC66B,
                    0xFF9B8CFF, 0xFFFF86C8, 0xFF7FD4E0, 0xFFFFDFC9,
                    0xFF5E3A55, 0xFFFF9F9F, 0xFFD2E6A8, 0xFFFFD98F,
                    0xFFB8ACFF, 0xFFFFA6DA, 0xFFA2E4EE, 0xFFFFF5EC});
            case 4:
                return new Palette(0xFF0B0518, 0xFFF4E9FF, 0xFFFF63AF, 0xFFE046C8, new int[]{
                    0xFF1A0B2B, 0xFFFF4D88, 0xFF3CF2B0, 0xFFFFE45C,
                    0xFF4DA6FF, 0xFFFF5CE0, 0xFF3CE8FF, 0xFFE9DDFA,
                    0xFF573A78, 0xFFFF74A3, 0xFF6BFFC8, 0xFFFFF08A,
                    0xFF7DC0FF, 0xFFFF86EC, 0xFF74F2FF, 0xFFFDF7FF});
            case 5:
                return new Palette(0xFF111318, 0xFFE9E6DC, 0xFFE2C58F, 0xFFE2C58F, new int[]{
                    0xFF1B1E24, 0xFFC96A5E, 0xFF8FAE7B, 0xFFD6B36A,
                    0xFF7E9BB8, 0xFFA98AB0, 0xFF7FA9A6, 0xFFD9D6CC,
                    0xFF555A63, 0xFFE0897C, 0xFFA9C596, 0xFFEBCB8B,
                    0xFF9AB5CF, 0xFFC4A8C9, 0xFF9CC4C0, 0xFFF4F1E8});
            case 6:
                return new Palette(0xFF061711, 0xFFE1F3E5, 0xFFFFE38A, 0xFF7BC96F, new int[]{
                    0xFF0D2318, 0xFFE06C6C, 0xFF7BC96F, 0xFFF0D97A,
                    0xFF6BC2D9, 0xFFB08FD9, 0xFF62C9B8, 0xFFD6E8D9,
                    0xFF3E5C49, 0xFFFF8E8E, 0xFF9BE08F, 0xFFFFED9E,
                    0xFF8FD9EC, 0xFFC9AEE9, 0xFF86E0D0, 0xFFF2FAF3});
            case 7:
                return new Palette(0xFF081828, 0xFFE6F4FF, 0xFF7AD8EA, 0xFF4FC3D9, new int[]{
                    0xFF10263A, 0xFFFF7E96, 0xFF63D9B5, 0xFFF2DE8C,
                    0xFF5FB6FF, 0xFFA98CF0, 0xFF5FD8EA, 0xFFD9E9F7,
                    0xFF44698A, 0xFFFF9FB1, 0xFF8AEBCB, 0xFFFFF0A8,
                    0xFF8ACEFF, 0xFFC4AEFF, 0xFF8CE9F5, 0xFFF4FAFF});
            case 8:
                return new Palette(0xFF1A0D12, 0xFFFFEBD2, 0xFFFF9E5E, 0xFFFF8A4C, new int[]{
                    0xFF241218, 0xFFFF6B6B, 0xFFB7C98A, 0xFFFFC15C,
                    0xFF8E9BFF, 0xFFFF7FB5, 0xFF6FD0D8, 0xFFFFDCC0,
                    0xFF6B3A3E, 0xFFFF9285, 0xFFD4E0A8, 0xFFFFD67F,
                    0xFFAEB6FF, 0xFFFFA3CC, 0xFF96E2E8, 0xFFFFF6EA});
            case 9:
                return new Palette(0xFF0E1724, 0xFFEEF4FF, 0xFFA9D7FF, 0xFF6FB7FF, new int[]{
                    0xFF162437, 0xFFE5767F, 0xFF7FC8A0, 0xFFEBD08A,
                    0xFF6FA9F0, 0xFFA98CE0, 0xFF6FC6D9, 0xFFDCE8F5,
                    0xFF4C6785, 0xFFFF99A2, 0xFF9EDEC0, 0xFFFFE6AB,
                    0xFF93C1FF, 0xFFC5AEFF, 0xFF93DCEC, 0xFFF8FBFF});
            case 10:
                return new Palette(0xFF080B12, 0xFFE3E9F5, 0xFF6FE0FF, 0xFF4FC3D9, new int[]{
                    0xFF121823, 0xFFFF6F86, 0xFF6BD6A0, 0xFFF0D479,
                    0xFF6FA8FF, 0xFFB58CFF, 0xFF62D6E8, 0xFFD5DEEA,
                    0xFF4A586B, 0xFFFF92A4, 0xFF8AE8B8, 0xFFFFE79B,
                    0xFF95BEFF, 0xFFD0B3FF, 0xFF8CE8F5, 0xFFF6F9FF});
            default:
                return themePalette(context);
        }
    }

    /** 终端背景 Drawable；index 0 返回主题纯色。结果会缓存当前尺寸的位图。 */
    public static Drawable drawable(Context context, int index, int w, int h) {
        if (index <= 0 || index >= COUNT) {
            return new android.graphics.drawable.ColorDrawable(CnTheme.get(context).topBar);
        }
        if (w <= 0) w = 720;
        if (h <= 0) h = 1280;
        Bitmap bmp;
        if (sCachedBitmap != null && sCachedIndex == index && sCachedW == w && sCachedH == h
            && !sCachedBitmap.isRecycled()) {
            bmp = sCachedBitmap;
        } else {
            bmp = render(context, index, w, h);
            if (sCachedBitmap != null && sCachedBitmap != bmp && !sCachedBitmap.isRecycled()) {
                // 不主动 recycle 正在被旧 Drawable 使用的位图，交给 GC 回收
            }
            sCachedBitmap = bmp;
            sCachedIndex = index;
            sCachedW = w;
            sCachedH = h;
        }
        return new BitmapDrawable(context.getResources(), bmp);
    }

    /** 设置面板里的小预览图，使用独立的较小位图，不占用终端缓存。 */
    public static Drawable previewDrawable(Context context, int index, int w, int h) {
        if (index <= 0) {
            Bitmap bmp = Bitmap.createBitmap(Math.max(1, w), Math.max(1, h), Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            drawDefaultPreview(context, canvas, bmp.getWidth(), bmp.getHeight());
            return new BitmapDrawable(context.getResources(), bmp);
        }
        if (w <= 0) w = 240;
        if (h <= 0) h = 140;
        return new BitmapDrawable(context.getResources(), render(context, index, w, h));
    }

    private static Bitmap render(Context context, int index, int w, int h) {
        Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        switch (index) {
            case 1: drawAurora(canvas, w, h); break;
            case 2: drawNebula(canvas, w, h); break;
            case 3: drawDusk(canvas, w, h); break;
            case 4: drawNeon(canvas, w, h); break;
            case 5: drawInk(canvas, w, h); break;
            case 6: drawForest(canvas, w, h); break;
            case 7: drawGlass(canvas, w, h); break;
            case 8: drawSunsetOcean(canvas, w, h); break;
            case 9: drawSnowDawn(canvas, w, h); break;
            case 10: drawRainNight(canvas, w, h); break;
            default: drawDefaultPreview(context, canvas, w, h); break;
        }
        if (index > 0 && index < COUNT) finishRealism(canvas, w, h);
        return bitmap;
    }

    /** 统一收尾：四周轻微暗角 + 细腻胶片颗粒，让场景更接近真实摄影的层次感。 */
    private static void finishRealism(Canvas canvas, int w, int h) {
        // 轻微压暗，保证浅色文字在亮部也能看清
        Paint scrim = new Paint();
        scrim.setColor(0x24000000);
        canvas.drawRect(0, 0, w, h, scrim);

        Paint vignette = new Paint(Paint.ANTI_ALIAS_FLAG);
        float radius = (float) Math.hypot(w * 0.5f, h * 0.5f) * 1.05f;
        vignette.setShader(new RadialGradient(w * 0.5f, h * 0.44f, radius,
            new int[]{0x00000000, 0x14000000, 0x5C000000},
            new float[]{0f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, vignette);

        Random rnd = new Random(20060816);
        int count = (int) Math.max(180, Math.min(3600, (long) w * h / 380));
        Paint grain = new Paint(Paint.ANTI_ALIAS_FLAG);
        grain.setStrokeWidth(Math.max(0.8f, w * 0.0011f));
        float maxLen = Math.max(1f, w * 0.004f);
        for (int i = 0; i < count; i++) {
            float x = rnd.nextFloat() * w;
            float y = rnd.nextFloat() * h;
            boolean light = rnd.nextBoolean();
            int alpha = 5 + rnd.nextInt(11);
            grain.setColor((alpha << 24) | (light ? 0xFFFFFF : 0x000000));
            canvas.drawLine(x, y, x + (rnd.nextFloat() - 0.5f) * maxLen,
                y + (rnd.nextFloat() - 0.5f) * maxLen, grain);
        }
    }

    /** 柔焦椭圆，用于云层、雾气、光斑等需要真实模糊感的元素。 */
    private static void softOval(Canvas canvas, float cx, float cy, float rx, float ry,
                                 int color, float blur) {
        if (rx <= 0 || ry <= 0) return;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setMaskFilter(new BlurMaskFilter(Math.max(0.6f, blur), BlurMaskFilter.Blur.NORMAL));
        canvas.save();
        canvas.scale(1f, ry / rx, cx, cy);
        canvas.drawCircle(cx, cy, rx, p);
        canvas.restore();
    }

    private static void drawDefaultPreview(Context context, Canvas canvas, int w, int h) {
        CnTheme.Theme t = CnTheme.get(context);
        Paint sky = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        if (t.hasGradient()) {
            sky.setShader(new LinearGradient(0, 0, w, h,
                new int[]{t.gradStart, t.gradEnd}, null, Shader.TileMode.CLAMP));
        } else {
            sky.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{(t.topBar & 0x00FFFFFF) | 0xFF000000, t.sheetTop},
                null, Shader.TileMode.CLAMP));
        }
        canvas.drawRect(0, 0, w, h, sky);
        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setShader(new RadialGradient(w * 0.78f, h * 0.18f, w * 0.55f,
            new int[]{(t.accent & 0x00FFFFFF) | 0x55000000, 0x00000000},
            new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, glow);
    }

    // ---------------------------------------------------------------------
    // 1. 极光
    // ---------------------------------------------------------------------
    private static void drawAurora(Canvas canvas, int w, int h) {
        Paint sky = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        sky.setShader(new LinearGradient(0, 0, 0, h,
            new int[]{0xFF040A16, 0xFF071627, 0xFF05111E, 0xFF030912},
            new float[]{0f, 0.42f, 0.74f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, sky);

        // 星星
        Random rnd = new Random(202601);
        Paint star = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < 110; i++) {
            float x = rnd.nextFloat() * w;
            float y = rnd.nextFloat() * h * 0.78f;
            float r = 0.5f + rnd.nextFloat() * (w / 480f);
            star.setColor((0x30 + rnd.nextInt(0x70)) << 24 | 0xE8F1FF);
            canvas.drawCircle(x, y, r, star);
        }

        // 极光光带（多层贝塞尔曲线 + 模糊）
        auroraRibbon(canvas, w, h, 0.27f, 0.12f, 0x993DFFB0, 0x6659D7FF, w * 0.15f, w * 0.055f);
        auroraRibbon(canvas, w, h, 0.37f, 0.10f, 0x7738E8C8, 0x668A6BFF, w * 0.11f, w * 0.045f);
        auroraRibbon(canvas, w, h, 0.47f, 0.08f, 0x5538B6FF, 0x4D8A6BFF, w * 0.08f, w * 0.035f);

        // 极光竖向光幕
        Paint curtain = new Paint(Paint.ANTI_ALIAS_FLAG);
        curtain.setStyle(Paint.Style.STROKE);
        curtain.setStrokeWidth(w * 0.012f);
        curtain.setStrokeCap(Paint.Cap.ROUND);
        curtain.setMaskFilter(new BlurMaskFilter(w * 0.02f, BlurMaskFilter.Blur.NORMAL));
        curtain.setShader(new LinearGradient(0, h * 0.07f, 0, h * 0.46f,
            new int[]{0x003DFFB0, 0x443DFFB0, 0x2E59D7FF, 0x00000000},
            new float[]{0f, 0.35f, 0.72f, 1f}, Shader.TileMode.CLAMP));
        Random ray = new Random(77);
        for (int i = 0; i < 14; i++) {
            float x = w * (0.04f + i * 0.072f);
            float top = h * (0.08f + ray.nextFloat() * 0.07f);
            float bottom = h * (0.32f + ray.nextFloat() * 0.12f);
            canvas.drawLine(x, top, x + w * 0.015f, bottom, curtain);
        }

        // 底部深色渐隐，保证终端文字清晰
        Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG);
        shade.setShader(new LinearGradient(0, h * 0.62f, 0, h,
            new int[]{0x00000000, 0x99000000}, null, Shader.TileMode.CLAMP));
        canvas.drawRect(0, h * 0.62f, w, h, shade);
    }

    private static void auroraRibbon(Canvas canvas, float w, float h, float yBase, float amp,
                                     int c1, int c2, float strokeW, float blur) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(strokeW);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setMaskFilter(new BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL));
        Path path = new Path();
        path.moveTo(-w * 0.1f, h * yBase);
        path.cubicTo(w * 0.18f, h * (yBase - amp), w * 0.36f, h * (yBase + amp * 0.9f),
            w * 0.56f, h * (yBase + 0.02f));
        path.cubicTo(w * 0.74f, h * (yBase - amp * 0.8f), w * 0.90f, h * (yBase + amp * 0.7f),
            w * 1.1f, h * (yBase - amp * 0.3f));
        p.setShader(new LinearGradient(0, h * (yBase - amp), w, h * (yBase + amp),
            new int[]{(c1 & 0x00FFFFFF), c1, c2, (c2 & 0x00FFFFFF)},
            new float[]{0f, 0.26f, 0.72f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawPath(path, p);
    }

    // ---------------------------------------------------------------------
    // 2. 星海
    // ---------------------------------------------------------------------
    private static void drawNebula(Canvas canvas, int w, int h) {
        Paint sky = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        sky.setShader(new LinearGradient(0, 0, 0, h,
            new int[]{0xFF04050D, 0xFF0B1536, 0xFF0A1028, 0xFF04050C},
            new float[]{0f, 0.40f, 0.72f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, sky);

        // 斜向银河带
        canvas.save();
        canvas.rotate(-26f, w * 0.5f, h * 0.42f);
        Paint band = new Paint(Paint.ANTI_ALIAS_FLAG);
        band.setShader(new LinearGradient(0, h * 0.22f, 0, h * 0.58f,
            new int[]{0x00000000, 0x1FA9C8FF, 0x269A7BFF, 0x14FF9ED8, 0x00000000},
            new float[]{0f, 0.28f, 0.52f, 0.76f, 1f}, Shader.TileMode.CLAMP));
        band.setMaskFilter(new BlurMaskFilter(w * 0.04f, BlurMaskFilter.Blur.NORMAL));
        canvas.drawRect(-w * 0.3f, h * 0.16f, w * 1.3f, h * 0.66f, band);
        canvas.restore();

        // 星云团
        nebulaBlob(canvas, w * 0.74f, h * 0.30f, w * 0.52f, 0x667B3FE4, 0x332D6CDF);
        nebulaBlob(canvas, w * 0.22f, h * 0.58f, w * 0.45f, 0x55D24C9B, 0x223B6DDF);
        nebulaBlob(canvas, w * 0.52f, h * 0.16f, w * 0.35f, 0x3A2D8FDF, 0x00000000);
        nebulaBlob(canvas, w * 0.88f, h * 0.72f, w * 0.36f, 0x3331B6A8, 0x00000000);

        // 星点
        Random rnd = new Random(9527);
        Paint star = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < 300; i++) {
            float x = rnd.nextFloat() * w;
            float y = rnd.nextFloat() * h * 0.88f;
            float r = 0.45f + rnd.nextFloat() * (w / 380f);
            int alpha = 40 + rnd.nextInt(190);
            int tint = rnd.nextInt(4);
            int color = tint == 0 ? 0xFFBFD4FF : tint == 1 ? 0xFFFFE6C2 : 0xFFEAF1FF;
            star.setColor((alpha << 24) | (color & 0x00FFFFFF));
            canvas.drawCircle(x, y, r, star);
        }

        // 亮星（带十字星芒）
        int[][] bright = {{16, 22}, {78, 14}, {64, 38}, {34, 47}, {88, 58}, {12, 68},
            {48, 76}, {72, 84}, {26, 12}, {92, 32}};
        for (int[] pos : bright) {
            float x = w * pos[0] / 100f;
            float y = h * pos[1] / 100f;
            float rr = w * 0.012f;
            Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
            halo.setShader(new RadialGradient(x, y, rr * 4.2f,
                new int[]{0xAAEAF2FF, 0x33A9C8FF, 0x00000000},
                new float[]{0f, 0.35f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawCircle(x, y, rr * 4.2f, halo);
            Paint flare = new Paint(Paint.ANTI_ALIAS_FLAG);
            flare.setColor(0xCCF2F7FF);
            flare.setStrokeWidth(Math.max(1f, w * 0.0018f));
            canvas.drawLine(x - rr * 3.2f, y, x + rr * 3.2f, y, flare);
            canvas.drawLine(x, y - rr * 3.2f, x, y + rr * 3.2f, flare);
            canvas.drawCircle(x, y, rr * 0.8f, flare);
        }

        // 流星
        Paint meteor = new Paint(Paint.ANTI_ALIAS_FLAG);
        meteor.setStrokeWidth(Math.max(1.2f, w * 0.0024f));
        meteor.setStrokeCap(Paint.Cap.ROUND);
        meteor.setShader(new LinearGradient(w * 0.16f, h * 0.12f, w * 0.28f, h * 0.19f,
            new int[]{0x00FFFFFF, 0xCCFFFFFF}, null, Shader.TileMode.CLAMP));
        canvas.drawLine(w * 0.16f, h * 0.12f, w * 0.28f, h * 0.19f, meteor);

        Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG);
        shade.setShader(new LinearGradient(0, h * 0.66f, 0, h,
            new int[]{0x00000000, 0xA6000000}, null, Shader.TileMode.CLAMP));
        canvas.drawRect(0, h * 0.66f, w, h, shade);
    }

    private static void nebulaBlob(Canvas canvas, float cx, float cy, float radius,
                                   int inner, int mid) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new RadialGradient(cx, cy, radius,
            new int[]{inner, mid, 0x00000000}, new float[]{0f, 0.5f, 1f},
            Shader.TileMode.CLAMP));
        p.setMaskFilter(new BlurMaskFilter(radius * 0.18f, BlurMaskFilter.Blur.NORMAL));
        canvas.drawCircle(cx, cy, radius, p);
    }

    // ---------------------------------------------------------------------
    // 3. 暮霞
    // ---------------------------------------------------------------------
    private static void drawDusk(Canvas canvas, int w, int h) {
        float fw = w, fh = h;
        Paint sky = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        sky.setShader(new LinearGradient(0, 0, 0, fh,
            new int[]{0xFF0B0618, 0xFF2B1038, 0xFF74274A, 0xFFC26A48, 0xFF5A2233, 0xFF120812},
            new float[]{0f, 0.30f, 0.58f, 0.76f, 0.84f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, fw, fh, sky);

        // 落日余晖
        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setShader(new RadialGradient(fw * 0.68f, fh * 0.66f, fw * 0.42f,
            new int[]{0x99FFC07A, 0x44FF8E4D, 0x00000000},
            new float[]{0f, 0.42f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, fw, fh, glow);

        // 太阳
        Paint sun = new Paint(Paint.ANTI_ALIAS_FLAG);
        sun.setColor(0xE6FFDFAE);
        sun.setMaskFilter(new BlurMaskFilter(fw * 0.008f, BlurMaskFilter.Blur.NORMAL));
        canvas.drawCircle(fw * 0.68f, fh * 0.655f, fw * 0.055f, sun);

        // 霞雾横带
        Random rnd = new Random(303);
        Paint haze = new Paint(Paint.ANTI_ALIAS_FLAG);
        haze.setMaskFilter(new BlurMaskFilter(fw * 0.012f, BlurMaskFilter.Blur.NORMAL));
        for (int i = 0; i < 7; i++) {
            float y = fh * (0.60f + i * 0.028f + rnd.nextFloat() * 0.01f);
            haze.setColor(i % 2 == 0 ? 0x26FFD2A6 : 0x1AFF9EB0);
            float left = fw * (0.05f + rnd.nextFloat() * 0.25f);
            canvas.drawRect(left, y, left + fw * (0.45f + rnd.nextFloat() * 0.4f),
                y + fh * 0.008f, haze);
        }

        // 远近山峦剪影
        drawDuskRidge(canvas, fw, fh, 0.745f, 0.055f, 0xFF2A1030, 0x66FFB27A, 11);
        drawDuskRidge(canvas, fw, fh, 0.815f, 0.070f, 0xFF170B1D, 0x33FF9E6B, 27);
        drawDuskRidge(canvas, fw, fh, 0.895f, 0.090f, 0xFF0A0510, 0x00000000, 41);

        Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG);
        shade.setShader(new LinearGradient(0, fh * 0.82f, 0, fh,
            new int[]{0x00000000, 0x8C000000}, null, Shader.TileMode.CLAMP));
        canvas.drawRect(0, fh * 0.82f, fw, fh, shade);
    }

    private static void drawDuskRidge(Canvas canvas, float w, float h, float baseY, float amp,
                                      int fillColor, int rimColor, int seed) {
        Random rnd = new Random(seed);
        Path ridge = new Path();
        ridge.moveTo(-w * 0.05f, h * (baseY + 0.03f));
        float x = -w * 0.05f;
        float y = h * baseY;
        ridge.lineTo(x, y);
        while (x < w * 1.05f) {
            float nx = x + w * (0.14f + rnd.nextFloat() * 0.14f);
            float ny = h * (baseY - amp * (rnd.nextFloat() - 0.35f) * 2f);
            float cx = (x + nx) * 0.5f;
            float cy = h * (baseY - amp * (0.3f + rnd.nextFloat() * 0.7f));
            ridge.quadTo(cx, cy, nx, ny);
            x = nx;
            y = ny;
        }
        Path closed = new Path(ridge);
        closed.lineTo(w * 1.05f, h);
        closed.lineTo(-w * 0.05f, h);
        closed.close();
        Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
        fp.setColor(fillColor);
        canvas.drawPath(closed, fp);
        if (rimColor != 0) {
            Paint rp = new Paint(Paint.ANTI_ALIAS_FLAG);
            rp.setStyle(Paint.Style.STROKE);
            rp.setStrokeWidth(Math.max(1f, h * 0.0014f));
            rp.setColor(rimColor);
            rp.setMaskFilter(new BlurMaskFilter(w * 0.003f, BlurMaskFilter.Blur.NORMAL));
            canvas.drawPath(ridge, rp);
        }
    }

    // ---------------------------------------------------------------------
    // 4. 霓虹
    // ---------------------------------------------------------------------
    private static void drawNeon(Canvas canvas, int w, int h) {
        float fw = w, fh = h;
        Paint sky = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        sky.setShader(new LinearGradient(0, 0, 0, fh,
            new int[]{0xFF070312, 0xFF150726, 0xFF1B0A2A, 0xFF080414},
            new float[]{0f, 0.40f, 0.58f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, fw, fh, sky);

        float horizonY = fh * 0.58f;

        // 地平线辉光
        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setShader(new RadialGradient(fw * 0.5f, horizonY, fw * 0.62f,
            new int[]{0x66E046C8, 0x3338E8FF, 0x00000000},
            new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(fw * 0.5f, horizonY, fw * 0.62f, glow);

        // 落日
        float sunCy = horizonY - fh * 0.065f;
        float sunR = fw * 0.20f;
        Paint sun = new Paint(Paint.ANTI_ALIAS_FLAG);
        sun.setShader(new RadialGradient(fw * 0.5f, sunCy, sunR,
            new int[]{0xFFFFE58F, 0xFFFF63AF, 0x66FF2E9A, 0x00000000},
            new float[]{0f, 0.55f, 0.82f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(fw * 0.5f, sunCy, sunR, sun);

        // 落日横向切割条纹
        Paint cut = new Paint(Paint.ANTI_ALIAS_FLAG);
        cut.setColor(0xE6100720);
        for (int i = 0; i < 6; i++) {
            float yy = sunCy + sunR * (0.10f + i * 0.15f);
            float hh = fh * (0.003f + i * 0.0016f) + 1f;
            canvas.drawRect(fw * 0.28f, yy, fw * 0.72f, yy + hh, cut);
        }

        // 透视网格
        Paint gridH = new Paint(Paint.ANTI_ALIAS_FLAG);
        gridH.setStyle(Paint.Style.STROKE);
        gridH.setStrokeWidth(Math.max(1f, fw * 0.002f));
        gridH.setShader(new LinearGradient(0, horizonY, 0, fh,
            new int[]{0x0038E8FF, 0x5538E8FF, 0x9938E8FF, 0x66E046C8},
            new float[]{0f, 0.25f, 0.72f, 1f}, Shader.TileMode.CLAMP));
        for (int i = 1; i <= 14; i++) {
            float t = i / 14f;
            float yy = horizonY + (fh - horizonY) * (float) Math.pow(t, 2.05f);
            canvas.drawLine(0, yy, fw, yy, gridH);
        }
        Paint gridV = new Paint(Paint.ANTI_ALIAS_FLAG);
        gridV.setStyle(Paint.Style.STROKE);
        gridV.setStrokeWidth(Math.max(1f, fw * 0.002f));
        gridV.setShader(new LinearGradient(0, horizonY, 0, fh,
            new int[]{0x00E046C8, 0x55E046C8, 0x77E046C8},
            new float[]{0f, 0.3f, 1f}, Shader.TileMode.CLAMP));
        for (int i = -4; i <= 11; i++) {
            float bx = fw * (0.5f + i * 0.16f);
            canvas.drawLine(fw * 0.5f, horizonY, bx, fh, gridV);
        }

        // 地平线亮线
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Math.max(1.5f, fw * 0.004f));
        line.setColor(0xCCFF8FE2);
        line.setMaskFilter(new BlurMaskFilter(fw * 0.012f, BlurMaskFilter.Blur.NORMAL));
        canvas.drawLine(0, horizonY, fw, horizonY, line);

        // 底部压暗
        Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG);
        shade.setShader(new LinearGradient(0, fh * 0.74f, 0, fh,
            new int[]{0x00000000, 0x99000000}, null, Shader.TileMode.CLAMP));
        canvas.drawRect(0, fh * 0.74f, fw, fh, shade);
    }

    // ---------------------------------------------------------------------
    // 5. 墨韵
    // ---------------------------------------------------------------------
    private static void drawInk(Canvas canvas, int w, int h) {
        float fw = w, fh = h;
        Paint sky = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        sky.setShader(new LinearGradient(0, 0, 0, fh,
            new int[]{0xFF0B0D11, 0xFF15191F, 0xFF0E1116, 0xFF08090C},
            new float[]{0f, 0.42f, 0.76f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, fw, fh, sky);

        // 水墨晕染
        drawInkBlot(canvas, fw * 0.22f, fh * 0.28f, fw * 0.36f, 0x24AFC2D6, 0x0AAFC2D6, 9);
        drawInkBlot(canvas, fw * 0.78f, fh * 0.22f, fw * 0.30f, 0x1FB9C6D8, 0x081FB9C6, 0);
        drawInkBlot(canvas, fw * 0.56f, fh * 0.62f, fw * 0.42f, 0x18A9BACC, 0x08A9BACC, 0);
        drawInkBlot(canvas, fw * 0.10f, fh * 0.74f, fw * 0.28f, 0x1A93A6BA, 0x0893A6BA, 0);

        // 纸纹颗粒
        Random grain = new Random(1717);
        Paint gp = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < 420; i++) {
            float x = grain.nextFloat() * fw;
            float y = grain.nextFloat() * fh;
            gp.setColor((4 + grain.nextInt(10)) << 24 | 0xE8ECF2);
            gp.setStrokeWidth(Math.max(0.7f, fw * 0.0012f));
            float len = fw * (0.004f + grain.nextFloat() * 0.012f);
            canvas.drawLine(x, y, x + len, y + (grain.nextFloat() - 0.5f) * 2f, gp);
        }

        // 月
        Paint moonGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        moonGlow.setShader(new RadialGradient(fw * 0.76f, fh * 0.20f, fw * 0.20f,
            new int[]{0x55F2D9A0, 0x22F2D9A0, 0x00000000},
            new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(fw * 0.76f, fh * 0.20f, fw * 0.20f, moonGlow);
        Paint moon = new Paint(Paint.ANTI_ALIAS_FLAG);
        moon.setColor(0xD9FFE9BF);
        moon.setMaskFilter(new BlurMaskFilter(fw * 0.003f, BlurMaskFilter.Blur.NORMAL));
        canvas.drawCircle(fw * 0.76f, fh * 0.20f, fw * 0.052f, moon);

        // 远山近山（水墨层次）
        drawInkRidge(canvas, fw, fh, 0.72f, 0.075f, 0xFF1E242C, 0x44E2C58F, 51);
        drawInkRidge(canvas, fw, fh, 0.80f, 0.070f, 0xFF12161C, 0x33E2C58F, 82);
        drawInkRidge(canvas, fw, fh, 0.90f, 0.065f, 0xFF07090C, 0, 113);

        Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG);
        shade.setShader(new LinearGradient(0, fh * 0.80f, 0, fh,
            new int[]{0x00000000, 0x99000000}, null, Shader.TileMode.CLAMP));
        canvas.drawRect(0, fh * 0.80f, fw, fh, shade);
    }

    private static void drawInkBlot(Canvas canvas, float cx, float cy, float radius,
                                    int inner, int edge, int ringCount) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new RadialGradient(cx, cy, radius,
            new int[]{inner, edge, 0x00000000},
            new float[]{0f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        p.setMaskFilter(new BlurMaskFilter(radius * 0.12f, BlurMaskFilter.Blur.NORMAL));
        canvas.drawCircle(cx, cy, radius, p);
        for (int i = 0; i < ringCount; i++) {
            float rr = radius * (0.32f + i * 0.09f);
            Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(Math.max(1f, radius * 0.008f));
            ring.setColor(0x10AFC2D6);
            ring.setMaskFilter(new BlurMaskFilter(radius * 0.05f, BlurMaskFilter.Blur.NORMAL));
            canvas.drawCircle(cx, cy, rr, ring);
        }
    }

    private static void drawInkRidge(Canvas canvas, float w, float h, float baseY, float amp,
                                     int fillColor, int rimColor, int seed) {
        Random rnd = new Random(seed);
        Path ridge = new Path();
        ridge.moveTo(-w * 0.05f, h * (baseY + 0.04f));
        ridge.lineTo(-w * 0.05f, h * baseY);
        float x = -w * 0.05f;
        while (x < w * 1.05f) {
            float nx = x + w * (0.16f + rnd.nextFloat() * 0.16f);
            float peak = h * (baseY - amp * (0.25f + rnd.nextFloat() * 0.75f));
            ridge.quadTo((x + nx) * 0.5f, peak, nx, h * (baseY - amp * rnd.nextFloat() * 0.3f));
            x = nx;
        }
        Path closed = new Path(ridge);
        closed.lineTo(w * 1.05f, h);
        closed.lineTo(-w * 0.05f, h);
        closed.close();
        Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
        fp.setColor(fillColor);
        canvas.drawPath(closed, fp);
        if (rimColor != 0) {
            Paint rp = new Paint(Paint.ANTI_ALIAS_FLAG);
            rp.setStyle(Paint.Style.STROKE);
            rp.setStrokeWidth(Math.max(1f, h * 0.0012f));
            rp.setColor(rimColor);
            rp.setMaskFilter(new BlurMaskFilter(w * 0.002f, BlurMaskFilter.Blur.NORMAL));
            canvas.drawPath(ridge, rp);
        }
    }

    // ---------------------------------------------------------------------
    // 6. 松林
    // ---------------------------------------------------------------------
    private static void drawForest(Canvas canvas, int w, int h) {
        float fw = w, fh = h;
        Paint sky = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        sky.setShader(new LinearGradient(0, 0, 0, fh,
            new int[]{0xFF03100B, 0xFF08231A, 0xFF0A2A1E, 0xFF04130D},
            new float[]{0f, 0.42f, 0.68f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, fw, fh, sky);

        // 月光
        Paint moonGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        moonGlow.setShader(new RadialGradient(fw * 0.74f, fh * 0.20f, fw * 0.30f,
            new int[]{0x4DCDE8C8, 0x1FCDE8C8, 0x00000000},
            new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(fw * 0.74f, fh * 0.20f, fw * 0.30f, moonGlow);
        Paint moon = new Paint(Paint.ANTI_ALIAS_FLAG);
        moon.setColor(0xBFEAF7DC);
        moon.setMaskFilter(new BlurMaskFilter(fw * 0.004f, BlurMaskFilter.Blur.NORMAL));
        canvas.drawCircle(fw * 0.74f, fh * 0.20f, fw * 0.04f, moon);

        // 薄雾
        Random mist = new Random(616);
        Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
        mp.setMaskFilter(new BlurMaskFilter(fw * 0.025f, BlurMaskFilter.Blur.NORMAL));
        for (int i = 0; i < 5; i++) {
            float y = fh * (0.50f + i * 0.065f);
            mp.setColor(i % 2 == 0 ? 0x1FC7F0DD : 0x14C7F0DD);
            float left = fw * (rndRange(mist, 0f, 0.3f));
            canvas.drawRect(left, y, left + fw * rndRange(mist, 0.55f, 1.05f),
                y + fh * 0.025f, mp);
        }

        // 三层松林剪影
        drawPineLayer(canvas, fw, fh, 0.745f, 0.17f, 0xCC0B2C20, 21, 0.075f);
        drawPineLayer(canvas, fw, fh, 0.845f, 0.23f, 0xE6082017, 47, 0.085f);
        drawPineLayer(canvas, fw, fh, 0.965f, 0.31f, 0xFF04110B, 73, 0.095f);

        // 萤火虫
        Random ff = new Random(999);
        for (int i = 0; i < 30; i++) {
            float x = ff.nextFloat() * fw;
            float y = fh * (0.42f + ff.nextFloat() * 0.45f);
            float r = 1.1f + ff.nextFloat() * (fw / 300f);
            float glowR = r * (5f + ff.nextFloat() * 5f);
            Paint g = new Paint(Paint.ANTI_ALIAS_FLAG);
            g.setShader(new RadialGradient(x, y, glowR,
                new int[]{0x55FFE38A, 0x22FFE38A, 0x00000000},
                new float[]{0f, 0.4f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawCircle(x, y, glowR, g);
            Paint d = new Paint(Paint.ANTI_ALIAS_FLAG);
            d.setColor(0xCCFFEFA8);
            canvas.drawCircle(x, y, r, d);
        }

        Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG);
        shade.setShader(new LinearGradient(0, fh * 0.84f, 0, fh,
            new int[]{0x00000000, 0x99000000}, null, Shader.TileMode.CLAMP));
        canvas.drawRect(0, fh * 0.84f, fw, fh, shade);
    }

    private static float rndRange(Random r, float min, float max) {
        return min + r.nextFloat() * (max - min);
    }

    private static void drawPineLayer(Canvas canvas, float w, float h, float baseYFrac,
                                      float heightFrac, int color, int seed, float stepFrac) {
        Random rnd = new Random(seed);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        float baseY = h * baseYFrac;
        float maxH = h * heightFrac;
        float x = -w * 0.04f;
        while (x < w * 1.05f) {
            float th = maxH * (0.68f + rnd.nextFloat() * 0.42f);
            drawPine(canvas, p, x, baseY, th);
            x += w * (stepFrac * (0.78f + rnd.nextFloat() * 0.5f));
        }
    }

    private static void drawPine(Canvas canvas, Paint p, float cx, float baseY, float th) {
        // 树干
        canvas.drawRect(cx - th * 0.028f, baseY - th * 0.30f, cx + th * 0.028f, baseY, p);
        // 层叠三角形树冠
        for (int k = 0; k < 6; k++) {
            float t = k / 5f;
            float top = baseY - th + th * 0.10f * t;
            float bottom = top + th * (0.38f - t * 0.04f);
            float half = th * (0.11f + 0.18f * t);
            Path pth = new Path();
            pth.moveTo(cx, top);
            pth.lineTo(cx - half, bottom);
            pth.lineTo(cx + half, bottom);
            pth.close();
            canvas.drawPath(pth, p);
        }
    }

    // ---------------------------------------------------------------------
    // 7. 琉璃
    // ---------------------------------------------------------------------
    private static void drawGlass(Canvas canvas, int w, int h) {
        float fw = w, fh = h;
        Paint sky = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        sky.setShader(new LinearGradient(0, 0, fw, fh,
            new int[]{0xFF06111E, 0xFF0B2236, 0xFF0D2A42, 0xFF050E1A},
            new float[]{0f, 0.38f, 0.66f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, fw, fh, sky);

        // 斜向光束
        canvas.save();
        canvas.rotate(-24f, fw * 0.5f, fh * 0.5f);
        Paint beam = new Paint(Paint.ANTI_ALIAS_FLAG);
        beam.setMaskFilter(new BlurMaskFilter(fw * 0.035f, BlurMaskFilter.Blur.NORMAL));
        beam.setColor(0x0EFFFFFF);
        canvas.drawRect(-fw * 0.4f, fh * 0.10f, fw * 1.4f, fh * 0.17f, beam);
        beam.setColor(0x0ABFEAFF);
        canvas.drawRect(-fw * 0.4f, fh * 0.56f, fw * 1.4f, fh * 0.64f, beam);
        canvas.restore();

        // 光斑玻璃球
        float[][] bokeh = {
            {0.16f, 0.20f, 0.13f}, {0.72f, 0.16f, 0.17f}, {0.87f, 0.42f, 0.10f},
            {0.30f, 0.55f, 0.15f}, {0.61f, 0.78f, 0.19f}, {0.10f, 0.84f, 0.12f},
            {0.44f, 0.32f, 0.065f}, {0.92f, 0.73f, 0.075f}, {0.52f, 0.46f, 0.045f}
        };
        for (int i = 0; i < bokeh.length; i++) {
            float cx = fw * bokeh[i][0];
            float cy = fh * bokeh[i][1];
            float radius = fw * bokeh[i][2];

            // 外发光
            Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
            halo.setShader(new RadialGradient(cx, cy, radius * 1.28f,
                new int[]{0x16A9D8FF, 0x00000000}, null, Shader.TileMode.CLAMP));
            halo.setMaskFilter(new BlurMaskFilter(radius * 0.16f, BlurMaskFilter.Blur.NORMAL));
            canvas.drawCircle(cx, cy, radius * 1.28f, halo);

            // 玻璃球本体
            Paint ball = new Paint(Paint.ANTI_ALIAS_FLAG);
            ball.setShader(new RadialGradient(cx - radius * 0.28f, cy - radius * 0.32f, radius * 1.45f,
                new int[]{0x22FFFFFF, 0x0CCFEAFF, 0x18A9D8FF, 0x33D6F0FF},
                new float[]{0f, 0.38f, 0.76f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, radius, ball);

            // 边缘高光
            Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
            rim.setStyle(Paint.Style.STROKE);
            rim.setStrokeWidth(Math.max(1f, fw * 0.0018f));
            rim.setColor(0x26D6F0FF);
            canvas.drawCircle(cx, cy, radius, rim);

            // 玻璃反光弧线
            Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
            arc.setStyle(Paint.Style.STROKE);
            arc.setStrokeWidth(Math.max(1.2f, fw * 0.0032f));
            arc.setStrokeCap(Paint.Cap.ROUND);
            arc.setColor(0x30FFFFFF);
            RectF rf = new RectF(cx - radius * 0.78f, cy - radius * 0.78f,
                cx + radius * 0.78f, cy + radius * 0.78f);
            canvas.drawArc(rf, -152f, 58f, false, arc);
        }

        // 细碎光点
        Random rnd = new Random(8201);
        for (int i = 0; i < 80; i++) {
            float x = rnd.nextFloat() * fw;
            float y = rnd.nextFloat() * fh * 0.9f;
            float r = 0.5f + rnd.nextFloat() * (fw / 440f);
            Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
            int alpha = 20 + rnd.nextInt(70);
            sp.setColor((alpha << 24) | 0xD6F0FF);
            canvas.drawCircle(x, y, r, sp);
        }

        Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG);
        shade.setShader(new LinearGradient(0, fh * 0.76f, 0, fh,
            new int[]{0x00000000, 0x99000000}, null, Shader.TileMode.CLAMP));
        canvas.drawRect(0, fh * 0.76f, fw, fh, shade);
    }

    // ---------------------------------------------------------------------
    // 8. 金辉夕阳（海面落日）
    // ---------------------------------------------------------------------
    private static void cloudBand(Canvas canvas, float cx, float cy, float rx, float ry,
                                  int body, int rim, float blur) {
        softOval(canvas, cx + rx * 0.04f, cy + ry * 0.60f, rx * 1.02f, ry * 0.95f, rim, blur);
        softOval(canvas, cx, cy, rx, ry, body, blur);
        softOval(canvas, cx - rx * 0.38f, cy - ry * 0.32f, rx * 0.52f, ry * 0.72f, body, blur);
    }

    private static void drawSunsetOcean(Canvas canvas, int w, int h) {
        float fw = w, fh = h;
        float horizon = fh * 0.60f;
        float sunX = fw * 0.54f;
        float sunR = fw * 0.095f;
        float sunY = horizon - sunR * 0.22f;

        // 天空：深靛蓝 -> 紫红 -> 橙金
        Paint sky = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        sky.setShader(new LinearGradient(0, 0, 0, horizon,
            new int[]{0xFF0A0A1F, 0xFF1D1033, 0xFF4A1F3F, 0xFF8B3343, 0xFFC9543A, 0xFFF18A45, 0xFFFFC26E},
            new float[]{0f, 0.24f, 0.46f, 0.64f, 0.80f, 0.92f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, fw, horizon, sky);

        // 高空暖色光晕
        Paint haze = new Paint(Paint.ANTI_ALIAS_FLAG);
        haze.setShader(new RadialGradient(sunX, sunY, fw * 0.80f,
            new int[]{0x88FFD9A6, 0x4DFF9A57, 0x1AFF5E3A, 0x00000000},
            new float[]{0f, 0.28f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        canvas.save();
        canvas.clipRect(0, 0, fw, horizon);
        canvas.drawCircle(sunX, sunY, fw * 0.80f, haze);
        canvas.restore();

        // 顶部稀疏星点
        Random starRnd = new Random(520);
        Paint star = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < 70; i++) {
            float sx = starRnd.nextFloat() * fw;
            float sy = starRnd.nextFloat() * horizon * 0.42f;
            float sr = 0.5f + starRnd.nextFloat() * (fw / 700f);
            int alpha = 24 + starRnd.nextInt(70);
            star.setColor((alpha << 24) | 0xF2F6FF);
            canvas.drawCircle(sx, sy, sr, star);
        }

        // 层次云：暗紫云体 + 被夕阳打亮的暖色云底
        cloudBand(canvas, fw * 0.20f, fh * 0.16f, fw * 0.30f, fh * 0.020f, 0x883A1E42, 0x66A34E63, fw * 0.035f);
        cloudBand(canvas, fw * 0.72f, fh * 0.12f, fw * 0.34f, fh * 0.018f, 0x8030183A, 0x66B0575E, fw * 0.040f);
        cloudBand(canvas, fw * 0.42f, fh * 0.27f, fw * 0.40f, fh * 0.016f, 0x8C3A1C3C, 0x77D06A4E, fw * 0.030f);
        cloudBand(canvas, fw * 0.82f, fh * 0.35f, fw * 0.30f, fh * 0.014f, 0x8C421E38, 0x88F08550, fw * 0.026f);
        cloudBand(canvas, fw * 0.14f, fh * 0.44f, fw * 0.34f, fh * 0.013f, 0x994A2036, 0x99FF9A58, fw * 0.024f);
        cloudBand(canvas, fw * 0.62f, fh * 0.50f, fw * 0.42f, fh * 0.011f, 0x99402030, 0xAAFFAE6A, fw * 0.020f);

        // 太阳：中心炽白、边缘金橙
        Paint sunHalo = new Paint(Paint.ANTI_ALIAS_FLAG);
        sunHalo.setShader(new RadialGradient(sunX, sunY, sunR * 2.7f,
            new int[]{0x99FFF1C4, 0x55FFB466, 0x00000000},
            new float[]{0.18f, 0.52f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(sunX, sunY, sunR * 2.7f, sunHalo);
        Paint sunDisk = new Paint(Paint.ANTI_ALIAS_FLAG);
        sunDisk.setShader(new RadialGradient(sunX - sunR * 0.12f, sunY - sunR * 0.10f, sunR * 1.15f,
            new int[]{0xFFFFF7DE, 0xFFFFE3A6, 0xFFFFB45F, 0xFFFF8A45},
            new float[]{0f, 0.42f, 0.80f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(sunX, sunY, sunR, sunDisk);

        // 穿过太阳的薄云带
        cloudBand(canvas, fw * 0.42f, horizon - fh * 0.030f, fw * 0.46f, fh * 0.005f, 0x99FFB068, 0x99FF9C55, fw * 0.008f);
        cloudBand(canvas, fw * 0.74f, horizon - fh * 0.060f, fw * 0.36f, fh * 0.006f, 0xAA4A2238, 0xAAFFB268, fw * 0.010f);

        // 远山剪影
        Paint hill = new Paint(Paint.ANTI_ALIAS_FLAG);
        hill.setShader(new LinearGradient(0, horizon - fh * 0.085f, 0, horizon,
            new int[]{0xFF351B33, 0xFF241326}, null, Shader.TileMode.CLAMP));
        Path headland = new Path();
        headland.moveTo(-fw * 0.02f, horizon + fh * 0.004f);
        headland.lineTo(-fw * 0.02f, horizon - fh * 0.045f);
        headland.quadTo(fw * 0.08f, horizon - fh * 0.085f, fw * 0.17f, horizon - fh * 0.040f);
        headland.quadTo(fw * 0.24f, horizon - fh * 0.062f, fw * 0.31f, horizon - fh * 0.012f);
        headland.lineTo(fw * 0.31f, horizon + fh * 0.004f);
        headland.close();
        canvas.drawPath(headland, hill);
        Path island = new Path();
        island.moveTo(fw * 0.80f, horizon + fh * 0.003f);
        island.quadTo(fw * 0.87f, horizon - fh * 0.032f, fw * 0.95f, horizon - fh * 0.014f);
        island.lineTo(fw * 1.03f, horizon + fh * 0.003f);
        island.close();
        canvas.drawPath(island, hill);

        // 海面
        Paint sea = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        sea.setShader(new LinearGradient(0, horizon, 0, fh,
            new int[]{0xFFBB5C3E, 0xFF7C3440, 0xFF3B1C32, 0xFF1A0E1E, 0xFF0B0710},
            new float[]{0f, 0.10f, 0.34f, 0.68f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, horizon, fw, fh, sea);

        // 海平线暖光
        Paint horizonGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        horizonGlow.setShader(new LinearGradient(0, horizon - fh * 0.03f, 0, horizon + fh * 0.035f,
            new int[]{0x00FFD08A, 0x99FFC178, 0x66FF9A55, 0x00FF8A4A},
            new float[]{0f, 0.48f, 0.56f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, horizon - fh * 0.03f, fw, horizon + fh * 0.035f, horizonGlow);

        // 海面金色光路：远处细碎、近处宽阔
        Random waveRnd = new Random(8808);
        Paint reflect = new Paint(Paint.ANTI_ALIAS_FLAG);
        reflect.setStrokeCap(Paint.Cap.ROUND);
        float seaH = fh - horizon;
        for (int i = 0; i < 88; i++) {
            float t = (float) Math.pow(waveRnd.nextFloat(), 1.35f);
            float y = horizon + seaH * t * 0.92f;
            float spread = fw * (0.028f + t * 0.22f);
            float cx = sunX + (waveRnd.nextFloat() - 0.5f) * spread;
            float len = fw * (0.018f + waveRnd.nextFloat() * 0.075f) * (0.5f + t);
            int alpha = (int) ((1.0f - t * 0.78f) * (70 + waveRnd.nextInt(120)));
            int color = mixColor(0xFFFFD27A, 0xFFFF7A3C, waveRnd.nextFloat() * 0.55f + t * 0.45f);
            reflect.setColor((Math.max(0, Math.min(230, alpha)) << 24) | (color & 0x00FFFFFF));
            reflect.setStrokeWidth(Math.max(1f, fw * (0.0016f + waveRnd.nextFloat() * 0.004f) * (0.6f + t)));
            canvas.drawLine(cx - len * 0.5f, y, cx + len * 0.5f, y, reflect);
        }

        // 海面横向波纹
        for (int i = 0; i < 46; i++) {
            float t = (float) Math.pow(waveRnd.nextFloat(), 1.6f);
            float y = horizon + seaH * (0.02f + t * 0.95f);
            float x = waveRnd.nextFloat() * fw;
            float len = fw * (0.08f + waveRnd.nextFloat() * 0.30f) * (0.4f + t);
            Paint ripple = new Paint(Paint.ANTI_ALIAS_FLAG);
            boolean warm = waveRnd.nextFloat() < 0.45f;
            int alpha = 10 + waveRnd.nextInt(24);
            ripple.setColor((alpha << 24) | (warm ? 0xFFC98A : 0x9DB4C8));
            ripple.setStrokeWidth(Math.max(0.8f, fw * (0.0009f + t * 0.0018f)));
            canvas.drawLine(x - len * 0.5f, y, x + len * 0.5f, y, ripple);
        }

        // 归鸟
        Paint bird = new Paint(Paint.ANTI_ALIAS_FLAG);
        bird.setStyle(Paint.Style.STROKE);
        bird.setColor(0xCC2A1020);
        bird.setStrokeWidth(Math.max(1f, fw * 0.0022f));
        bird.setStrokeCap(Paint.Cap.ROUND);
        float[][] birds = {{0.30f, 0.22f, 1.0f}, {0.35f, 0.18f, 0.8f}, {0.26f, 0.17f, 0.7f}, {0.39f, 0.24f, 0.6f}};
        for (float[] b : birds) {
            float bx = fw * b[0], by = fh * b[1], bs = fw * 0.018f * b[2];
            Path wing = new Path();
            wing.moveTo(bx - bs, by);
            wing.quadTo(bx - bs * 0.4f, by - bs * 0.55f, bx, by);
            wing.quadTo(bx + bs * 0.4f, by - bs * 0.55f, bx + bs, by);
            canvas.drawPath(wing, bird);
        }

        // 暮色压暗（让暖色场景更适合长时间看终端）
        Paint duskTint = new Paint();
        duskTint.setColor(0x3A0A0614);
        canvas.drawRect(0, 0, fw, fh, duskTint);

        // 底部压暗，保证终端文字可读
        Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG);
        shade.setShader(new LinearGradient(0, fh * 0.74f, 0, fh,
            new int[]{0x00000000, 0x99000000}, null, Shader.TileMode.CLAMP));
        canvas.drawRect(0, fh * 0.74f, fw, fh, shade);
    }

    // ---------------------------------------------------------------------
    // 9. 雪岭晨光
    // ---------------------------------------------------------------------
    private static void snowRidge(Canvas canvas, float w, float h, float baseY, float amp, int seed,
                                  int topColor, int midColor, int rockColor, int rimColor) {
        Random rnd = new Random(seed);
        Path ridge = new Path();
        float x = -w * 0.06f;
        ridge.moveTo(x, h * baseY);
        while (x < w * 1.06f) {
            float step = w * (0.07f + rnd.nextFloat() * 0.09f);
            float peak = h * (baseY - amp * (0.45f + rnd.nextFloat() * 0.55f));
            float nx = x + step;
            ridge.lineTo((x + nx) * 0.5f, peak);
            float valley = h * (baseY - amp * (rnd.nextFloat() * 0.22f));
            ridge.lineTo(nx, valley);
            x = nx;
        }
        Path closed = new Path(ridge);
        closed.lineTo(w * 1.06f, h);
        closed.lineTo(-w * 0.06f, h);
        closed.close();
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, h * (baseY - amp), 0, h * (baseY + 0.03f + amp * 0.25f),
            new int[]{topColor, midColor, rockColor}, new float[]{0f, 0.38f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawPath(closed, p);
        if (rimColor != 0) {
            Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
            rim.setStyle(Paint.Style.STROKE);
            rim.setStrokeWidth(Math.max(1f, w * 0.0015f));
            rim.setColor(rimColor);
            rim.setMaskFilter(new BlurMaskFilter(Math.max(1f, w * 0.0022f), BlurMaskFilter.Blur.NORMAL));
            canvas.drawPath(ridge, rim);
        }
    }

    private static void drawSnowDawn(Canvas canvas, int w, int h) {
        float fw = w, fh = h;
        float horizon = fh * 0.66f;
        float sunX = fw * 0.74f;
        float sunY = horizon - fh * 0.012f;

        // 黎明天空
        Paint sky = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        sky.setShader(new LinearGradient(0, 0, 0, horizon,
            new int[]{0xFF050B17, 0xFF0E1B32, 0xFF263A5C, 0xFF5E557F, 0xFFA66C7C, 0xFFE39A7A, 0xFFF6C08E},
            new float[]{0f, 0.26f, 0.48f, 0.66f, 0.80f, 0.92f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, fw, horizon, sky);

        // 稀疏残星
        Random sr = new Random(3107);
        Paint star = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < 60; i++) {
            float sx = sr.nextFloat() * fw;
            float sy = sr.nextFloat() * horizon * 0.40f;
            star.setColor(((30 + sr.nextInt(70)) << 24) | 0xEAF2FF);
            canvas.drawCircle(sx, sy, 0.5f + sr.nextFloat() * (fw / 760f), star);
        }

        // 晨光
        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setShader(new RadialGradient(sunX, sunY, fw * 0.72f,
            new int[]{0x88FFD0A2, 0x44FF9E72, 0x14FF7A6A, 0x00000000},
            new float[]{0f, 0.30f, 0.64f, 1f}, Shader.TileMode.CLAMP));
        canvas.save();
        canvas.clipRect(0, 0, fw, horizon);
        canvas.drawCircle(sunX, sunY, fw * 0.72f, glow);
        canvas.restore();
        Paint sun = new Paint(Paint.ANTI_ALIAS_FLAG);
        sun.setShader(new RadialGradient(sunX, sunY, fw * 0.045f,
            new int[]{0xFFFFFBE8, 0xFFFFE0AE, 0xFFFFB27A},
            new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(sunX, sunY, fw * 0.045f, sun);

        // 霞云
        cloudBand(canvas, fw * 0.26f, fh * 0.20f, fw * 0.32f, fh * 0.014f, 0x88374266, 0x66B8748A, fw * 0.032f);
        cloudBand(canvas, fw * 0.68f, fh * 0.16f, fw * 0.36f, fh * 0.012f, 0x80334060, 0x66C98A92, fw * 0.034f);
        cloudBand(canvas, fw * 0.46f, fh * 0.34f, fw * 0.44f, fh * 0.012f, 0x8C4A4566, 0x88F0A28A, fw * 0.028f);
        cloudBand(canvas, fw * 0.86f, fh * 0.46f, fw * 0.32f, fh * 0.010f, 0x9960526E, 0xAAFFBE96, fw * 0.022f);

        // 远山（带大气透视的蓝紫雪山）
        snowRidge(canvas, fw, fh, 0.615f, 0.105f, 11,
            0xFFB9C7E2, 0xFF7E91B4, 0xFF3B4A6A, 0x55FFD9C0);
        // 山间雾带
        softOval(canvas, fw * 0.40f, fh * 0.625f, fw * 0.55f, fh * 0.018f, 0x33C6D6EE, fw * 0.035f);
        // 中景雪山（受晨光照射的山脊）
        snowRidge(canvas, fw, fh, 0.70f, 0.17f, 27,
            0xFFF6F9FF, 0xFFB9C9E2, 0xFF2A3852, 0x99FFD2B2);
        softOval(canvas, fw * 0.60f, fh * 0.715f, fw * 0.62f, fh * 0.020f, 0x2EBDD0EA, fw * 0.04f);
        // 近景山体（背光，深蓝黑）
        snowRidge(canvas, fw, fh, 0.79f, 0.23f, 43,
            0xFFD6E2F4, 0xFF566B8A, 0xFF0B1422, 0x55FFC3A0);
        softOval(canvas, fw * 0.25f, fh * 0.80f, fw * 0.55f, fh * 0.022f, 0x26A9C2E2, fw * 0.045f);

        // 冰湖 / 雪原
        Paint lake = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        lake.setShader(new LinearGradient(0, fh * 0.80f, 0, fh,
            new int[]{0xFF1D2C44, 0xFF111C30, 0xFF08101E}, new float[]{0f, 0.46f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, fh * 0.80f, fw, fh, lake);

        // 湖面倒映晨光
        Paint iceGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        iceGlow.setShader(new RadialGradient(sunX, fh * 0.80f, fw * 0.26f,
            new int[]{0x44FFC08A, 0x1FFFA070, 0x00000000},
            new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        canvas.save();
        canvas.clipRect(0, fh * 0.80f, fw, fh);
        canvas.scale(1f, 1.9f, sunX, fh * 0.80f);
        canvas.drawCircle(sunX, fh * 0.80f, fw * 0.26f, iceGlow);
        canvas.restore();

        Random ice = new Random(608);
        Paint iceLine = new Paint(Paint.ANTI_ALIAS_FLAG);
        iceLine.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 34; i++) {
            float t = (float) Math.pow(ice.nextFloat(), 1.4f);
            float y = fh * (0.815f + t * 0.17f);
            float cx = sunX + (ice.nextFloat() - 0.5f) * fw * (0.10f + t * 0.46f);
            float len = fw * (0.04f + ice.nextFloat() * 0.16f) * (0.5f + t);
            boolean warm = ice.nextFloat() < 0.5f;
            iceLine.setColor(((14 + ice.nextInt(34)) << 24) | (warm ? 0xFFD6A4 : 0xB9CFE8));
            iceLine.setStrokeWidth(Math.max(0.8f, fw * (0.001f + t * 0.0018f)));
            canvas.drawLine(cx - len * 0.5f, y, cx + len * 0.5f, y, iceLine);
        }
        // 冰面裂纹
        Paint crack = new Paint(Paint.ANTI_ALIAS_FLAG);
        crack.setStyle(Paint.Style.STROKE);
        crack.setColor(0x1FD8E8FF);
        crack.setStrokeWidth(Math.max(0.8f, fw * 0.0011f));
        for (int i = 0; i < 6; i++) {
            float sx = ice.nextFloat() * fw;
            float sy = fh * (0.84f + ice.nextFloat() * 0.12f);
            Path p = new Path();
            p.moveTo(sx, sy);
            for (int k = 0; k < 3; k++) {
                p.lineTo(sx + (ice.nextFloat() - 0.5f) * fw * 0.22f,
                    sy + (ice.nextFloat() - 0.3f) * fh * 0.045f);
            }
            canvas.drawPath(p, crack);
        }

        // 底部压暗
        Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG);
        shade.setShader(new LinearGradient(0, fh * 0.82f, 0, fh,
            new int[]{0x00000000, 0xA6000000}, null, Shader.TileMode.CLAMP));
        canvas.drawRect(0, fh * 0.82f, fw, fh, shade);
    }

    // ---------------------------------------------------------------------
    // 10. 雨夜
    // ---------------------------------------------------------------------
    private static void drawRainNight(Canvas canvas, int w, int h) {
        float fw = w, fh = h;
        float baseY = fh * 0.62f;

        // 雨夜天空
        Paint sky = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        sky.setShader(new LinearGradient(0, 0, 0, fh,
            new int[]{0xFF05070E, 0xFF0A101C, 0xFF101A2A, 0xFF0A111D, 0xFF05070C},
            new float[]{0f, 0.30f, 0.58f, 0.80f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, fw, fh, sky);

        // 城市天际线剪影与窗灯
        Random bRnd = new Random(4412);
        Paint bPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        float x = -fw * 0.03f;
        while (x < fw * 1.03f) {
            float bw = fw * (0.07f + bRnd.nextFloat() * 0.09f);
            float bh = fh * (0.08f + bRnd.nextFloat() * 0.20f);
            bPaint.setColor(mixColor(0xFF0A101B, 0xFF121C2C, bRnd.nextFloat()));
            canvas.drawRect(x, baseY - bh, x + bw, baseY, bPaint);
            int cols = 2 + bRnd.nextInt(3), rows = 2 + bRnd.nextInt(5);
            for (int c = 0; c < cols; c++) {
                for (int r = 0; r < rows; r++) {
                    if (bRnd.nextFloat() < 0.42f) continue;
                    float wx = x + bw * (0.16f + c * 0.28f);
                    float wy = baseY - bh + bh * (0.12f + r * 0.16f);
                    Paint wp = new Paint(Paint.ANTI_ALIAS_FLAG);
                    int wc = bRnd.nextBoolean() ? 0xFFFFC46B : 0xFF8FD8FF;
                    wp.setColor(((40 + bRnd.nextInt(110)) << 24) | (wc & 0x00FFFFFF));
                    canvas.drawRect(wx, wy, wx + bw * 0.10f, wy + fh * 0.006f, wp);
                }
            }
            x += bw + fw * (0.005f + bRnd.nextFloat() * 0.02f);
        }

        // 湿路面
        Paint road = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        road.setShader(new LinearGradient(0, baseY, 0, fh,
            new int[]{0xE60A0F1A, 0xFF070B13, 0xFF04060A}, new float[]{0f, 0.35f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, baseY, fw, fh, road);

        // 虚焦霓虹灯光斑
        float[][] lights = {
            {0.13f, 0.44f, 0.070f, 0xFFFFB65C}, {0.26f, 0.48f, 0.042f, 0xFFFF7A6B},
            {0.40f, 0.40f, 0.085f, 0xFF5CE0E0}, {0.56f, 0.35f, 0.050f, 0xFF6FA8FF},
            {0.68f, 0.46f, 0.075f, 0xFFFFB65C}, {0.83f, 0.38f, 0.058f, 0xFFE07AD0},
            {0.93f, 0.50f, 0.066f, 0xFF6FA8FF}, {0.33f, 0.56f, 0.036f, 0xFFFFD58A},
            {0.60f, 0.55f, 0.046f, 0xFFFF8E7A}, {0.78f, 0.56f, 0.042f, 0xFF5CE0E0}
        };
        for (float[] l : lights) {
            float lx = fw * l[0], ly = fh * l[1], lr = fw * l[2];
            int lc = (int) l[3];
            Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
            halo.setShader(new RadialGradient(lx, ly, lr * 2.3f,
                new int[]{(lc & 0x00FFFFFF) | 0x55, (lc & 0x00FFFFFF) | 0x1F, 0x00000000},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawCircle(lx, ly, lr * 2.3f, halo);
            softOval(canvas, lx, ly, lr, lr * 0.94f,
                (lc & 0x00FFFFFF) | 0x66, lr * 0.18f);
            softOval(canvas, lx, ly, lr * 0.48f, lr * 0.46f,
                (lc & 0x00FFFFFF) | 0xA6, lr * 0.12f);
        }

        // 路面倒影：灯光被雨水拉成长长的竖向光带
        for (float[] l : lights) {
            float lx = fw * l[0], ly = fh * l[1], lr = fw * l[2];
            int lc = (int) l[3];
            float top = baseY + (baseY - ly) * 0.05f;
            float len = fh * (0.10f + (1f - l[1]) * 0.22f);
            softOval(canvas, lx, top + len * 0.5f, lr * 0.55f, len * 0.55f,
                (lc & 0x00FFFFFF) | 0x30, lr * 0.55f);
            for (int k = 0; k < 4; k++) {
                float yy = top + len * (0.12f + k * 0.20f);
                float ww = lr * (0.95f - k * 0.14f);
                softOval(canvas, lx + (k % 2 == 0 ? 1 : -1) * lr * 0.10f, yy, ww, fh * 0.008f,
                    (lc & 0x00FFFFFF) | 0x26, lr * 0.3f);
            }
        }

        // 积水涟漪
        Random rr = new Random(7331);
        Paint rip = new Paint(Paint.ANTI_ALIAS_FLAG);
        rip.setStyle(Paint.Style.STROKE);
        rip.setColor(0x33BFE0FF);
        for (int i = 0; i < 16; i++) {
            float cx = rr.nextFloat() * fw;
            float cy = fh * (0.68f + rr.nextFloat() * 0.27f);
            float rx = fw * (0.015f + rr.nextFloat() * 0.045f) * (0.6f + (cy / fh));
            float ry = rx * 0.26f;
            rip.setStrokeWidth(Math.max(0.8f, fw * (0.001f + rr.nextFloat() * 0.0012f)));
            rip.setAlpha(20 + rr.nextInt(36));
            canvas.drawOval(cx - rx, cy - ry, cx + rx, cy + ry, rip);
        }

        // 雨丝：远处细密 + 近处几道更亮的雨痕
        Random rain = new Random(9091);
        Paint rainPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        rainPaint.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 200; i++) {
            float rx = rain.nextFloat() * fw * 1.12f - fw * 0.06f;
            float ry = rain.nextFloat() * fh;
            float len = fh * (0.025f + rain.nextFloat() * 0.045f);
            int alpha = 12 + rain.nextInt(40);
            rainPaint.setColor((alpha << 24) | 0xC8DCFF);
            rainPaint.setStrokeWidth(Math.max(0.8f, fw * 0.0011f));
            canvas.drawLine(rx, ry, rx - len * 0.16f, ry + len, rainPaint);
        }
        for (int i = 0; i < 16; i++) {
            float rx = rain.nextFloat() * fw * 1.1f - fw * 0.05f;
            float ry = rain.nextFloat() * fh * 0.95f;
            float len = fh * (0.08f + rain.nextFloat() * 0.05f);
            int alpha = 44 + rain.nextInt(46);
            rainPaint.setColor((alpha << 24) | 0xDCEBFF);
            rainPaint.setStrokeWidth(Math.max(1.2f, fw * 0.0022f));
            canvas.drawLine(rx, ry, rx - len * 0.17f, ry + len, rainPaint);
        }

        // 底部压暗
        Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG);
        shade.setShader(new LinearGradient(0, fh * 0.80f, 0, fh,
            new int[]{0x00000000, 0xA6000000}, null, Shader.TileMode.CLAMP));
        canvas.drawRect(0, fh * 0.80f, fw, fh, shade);
    }
}
