package com.termux.app;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;

/**
 * 中文优化版：配色方案管理。
 * 提供 8 套纯色主题 + 8 套混搭渐变主题，切换后终端背景、悬浮球、弹层立即生效。
 */
public class CnTheme {

    public static class Theme {
        public final String name;
        public final String desc;
        public final int topBar;
        public final int sheetTop;
        public final int sheetMid;
        public final int sheetBot;
        public final int card;
        public final int accent;
        public final int dot;
        /** 混搭渐变的两个颜色；都为 0 表示纯色主题。 */
        public final int gradStart;
        public final int gradEnd;

        public Theme(String name, String desc, int topBar, int sheetTop, int sheetMid,
                     int sheetBot, int card, int accent, int dot) {
            this(name, desc, topBar, sheetTop, sheetMid, sheetBot, card, accent, dot, 0, 0);
        }

        public Theme(String name, String desc, int topBar, int sheetTop, int sheetMid,
                     int sheetBot, int card, int accent, int dot, int gradStart, int gradEnd) {
            this.name = name;
            this.desc = desc;
            this.topBar = topBar;
            this.sheetTop = sheetTop;
            this.sheetMid = sheetMid;
            this.sheetBot = sheetBot;
            this.card = card;
            this.accent = accent;
            this.dot = dot;
            this.gradStart = gradStart;
            this.gradEnd = gradEnd;
        }

        public boolean hasGradient() {
            return gradStart != 0 || gradEnd != 0;
        }
    }

    private static final Theme[] THEMES = new Theme[]{
        // ---------------- 纯色主题 ----------------
        new Theme("晨昏", "纯色 · 墨蓝底",
            0xFF0D1524, 0xFF1C2740, 0xFF151E30, 0xFF111826, 0xFF1E2A42, 0xFF2E6BE6, 0xFFE8C79A),
        new Theme("纯黑", "纯色 · OLED 省电",
            0xFF000000, 0xFF161616, 0xFF0E0E0E, 0xFF080808, 0xFF1A1A1A, 0xFF5B8DEF, 0xFF9AA4B5),
        new Theme("纯青", "纯色 · 深青底",
            0xFF06201F, 0xFF0D2C2B, 0xFF0A2322, 0xFF071A19, 0xFF113532, 0xFF1FBFAE, 0xFF2BD4C1),
        new Theme("纯绿", "纯色 · 墨绿底",
            0xFF0A2214, 0xFF11301D, 0xFF0C2616, 0xFF081B10, 0xFF163A24, 0xFF2FA35F, 0xFF3FCB76),
        new Theme("纯紫", "纯色 · 深紫底",
            0xFF170F2A, 0xFF241A42, 0xFF1B1333, 0xFF140E25, 0xFF2A1F4C, 0xFF7C5CE0, 0xFF9C7DF0),
        new Theme("纯琥珀", "纯色 · 暖黑底",
            0xFF241A0A, 0xFF332611, 0xFF281D0D, 0xFF1C1408, 0xFF3A2C15, 0xFFCF8A1E, 0xFFE0A638),
        new Theme("纯蓝", "纯色 · 深蓝底",
            0xFF0B1730, 0xFF12224A, 0xFF0E1B3A, 0xFF0A142B, 0xFF172A55, 0xFF3B82F6, 0xFF5E9BFF),
        new Theme("纯玫瑰", "纯色 · 暗红底",
            0xFF2A0F1A, 0xFF3A1626, 0xFF2D1120, 0xFF220C17, 0xFF45202F, 0xFFD2507A, 0xFFE86B93),

        // ---------------- 混搭渐变主题 ----------------
        new Theme("紫罗兰", "混搭 · 紫罗兰渐变",
            0xFF241A3D, 0xFF3B2A63, 0xFF5A3B74, 0xFF7A4E78, 0x4D000000, 0xFFB58CFF, 0xFFC79AFF,
            0xFF3B2A63, 0xFF7A4E78),
        new Theme("鎏金", "混搭 · 暖金渐变",
            0xFF2A1E0C, 0xFF3E2D12, 0xFF63481C, 0xFF8C6524, 0x4A000000, 0xFFE3B24B, 0xFFF0C76B,
            0xFF3E2D12, 0xFF8C6524),
        new Theme("紫夜金", "混搭 · 紫金撞色",
            0xFF1C1530, 0xFF2A1E55, 0xFF4A3440, 0xFF6B4A20, 0x4A000000, 0xFFB79CFF, 0xFFD9B46A,
            0xFF2A1E55, 0xFF6B4A20),
        new Theme("夜读", "混搭 · 深蓝紫",
            0xFF0D1424, 0xFF16233D, 0xFF29263F, 0xFF3B2A52, 0x4A000000, 0xFF7D9BFF, 0xFF9BB4FF,
            0xFF16233D, 0xFF3B2A52),
        new Theme("苔绿", "混搭 · 森系绿",
            0xFF0C2016, 0xFF173B28, 0xFF31532C, 0xFF4C6B2F, 0x4A000000, 0xFF7BC96F, 0xFF9BE08F,
            0xFF173B28, 0xFF4C6B2F),
        new Theme("暮色", "混搭 · 暮光玫红",
            0xFF20101F, 0xFF3A1C3E, 0xFF5A2C44, 0xFF7A3B4A, 0x4A000000, 0xFFE07A9A, 0xFFF08CA8,
            0xFF3A1C3E, 0xFF7A3B4A),
        new Theme("松墨", "混搭 · 青墨渐变",
            0xFF0B1D22, 0xFF12303A, 0xFF213D41, 0xFF2F4A48, 0x4A000000, 0xFF5CC8B8, 0xFF7FE0D2,
            0xFF12303A, 0xFF2F4A48),
        new Theme("海盐", "混搭 · 海蓝渐变",
            0xFF0A1B25, 0xFF0F3242, 0xFF1D4758, 0xFF2A5C6E, 0x4A000000, 0xFF4FC3D9, 0xFF7AD8EA,
            0xFF0F3242, 0xFF2A5C6E)
    };

    private static final String PREFS = "cn_theme";
    private static final String KEY_INDEX = "index";

    public static int count() {
        return THEMES.length;
    }

    public static Theme at(int index) {
        if (index < 0 || index >= THEMES.length) index = 0;
        return THEMES[index];
    }

    public static int getIndex(Context context) {
        int i = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_INDEX, 0);
        return (i < 0 || i >= THEMES.length) ? 0 : i;
    }

    public static Theme get(Context context) {
        return at(getIndex(context));
    }

    public static void setIndex(Context context, int index) {
        if (index < 0 || index >= THEMES.length) index = 0;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY_INDEX, index).apply();
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    /** 面板/卡片背景：纯色主题用底色，混搭主题用对角渐变。 */
    public static GradientDrawable panelBackground(Context context, int radiusDp, int strokeColor) {
        Theme t = get(context);
        GradientDrawable g;
        if (t.hasGradient()) {
            int a = (t.gradStart & 0x00FFFFFF) | 0xF2000000;
            int b = (t.gradEnd & 0x00FFFFFF) | 0xF2000000;
            g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{a, b});
        } else {
            g = new GradientDrawable();
            g.setColor((t.sheetTop & 0x00FFFFFF) | 0xF5000000);
        }
        g.setCornerRadius(dp(context, radiusDp));
        if (strokeColor != 0) g.setStroke(dp(context, 1), strokeColor);
        return g;
    }

    /** 底部弹层的圆角顶部渐变背景。 */
    public static GradientDrawable sheetBackground(Context context) {
        Theme t = get(context);
        float r = dp(context, 24);
        GradientDrawable g;
        if (t.hasGradient()) {
            g = new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{t.gradEnd, t.sheetMid, t.gradStart});
        } else {
            g = new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{t.sheetBot, t.sheetMid, t.sheetTop});
        }
        g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        g.setStroke(dp(context, 1), t.card);
        return g;
    }

}
