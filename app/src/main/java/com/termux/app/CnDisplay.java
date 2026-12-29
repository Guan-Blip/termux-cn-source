package com.termux.app;

import android.content.Context;

import com.termux.R;
import com.termux.shared.logger.Logger;
import com.termux.shared.termux.TermuxConstants;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 中文优化版：终端“显示风格”与“命令计时”设置。
 *
 * 显示风格：
 * - 中文版（默认）：启动欢迎 + 单行提示符，带命令用时与 Git 分支；
 * - 优化版：启动欢迎 + 双行提示符，带命令用时与退出码标记；
 * - 原生 Termux：恢复经典英文欢迎语与 Termux 默认提示符。
 *
 * 启动欢迎：中文版与优化版各有独立排版，可在设置中开启或关闭，
 * 切换后即时预览，结果持久化到 welcome_style 文件。
 *
 * 命令计时：在提示符里显示上一条命令的运行时长，可选择每条 / 仅慢命令 / 关闭。
 */
public final class CnDisplay {

    private static final String LOG_TAG = "CnDisplay";

    public static final int MODE_OPTIMIZED = 0;
    public static final int MODE_CLASSIC = 1;
    public static final int MODE_NATIVE = 2;

    public static final int TIMER_ALL = 0;
    public static final int TIMER_SLOW = 1;
    public static final int TIMER_OFF = 2;

    public static final int WELCOME_ON = 0;
    public static final int WELCOME_OFF = 1;

    private static final String PREFS_CN = "cn_display_prefs";
    private static final String KEY_USER_CHOSEN = "user_chosen_mode";

    private static final String BLOCK_START = "# >>> termux-cn-prompt >>>";
    private static final String BLOCK_END = "# <<< termux-cn-prompt <<<";
    private static final String SOURCE_LINE =
        "[ -r \"$PREFIX/etc/termux-cn/shell_init.sh\" ] && . \"$PREFIX/etc/termux-cn/shell_init.sh\"";

    private CnDisplay() {}

    private static File cnDir() {
        return new File(TermuxConstants.TERMUX_PREFIX_DIR_PATH, "etc/termux-cn");
    }

    private static File modeFile() {
        return new File(cnDir(), "display_mode");
    }

    private static File timerFile() {
        return new File(cnDir(), "cmd_timer");
    }

    private static File welcomeFile() {
        return new File(cnDir(), "welcome_style");
    }

    private static File shellInitFile() {
        return new File(cnDir(), "shell_init.sh");
    }

    private static File motdFile() {
        return new File(TermuxConstants.TERMUX_PREFIX_DIR_PATH, "etc/motd");
    }

    private static File bashrcFile() {
        return new File(TermuxConstants.TERMUX_HOME_DIR_PATH, ".bashrc");
    }

    public static int getMode(Context context) {
        File f = modeFile();
        if (f.isFile()) {
            String mode = readText(f).trim();
            if ("native".equals(mode)) return MODE_NATIVE;
            if ("optimized".equals(mode)) return MODE_OPTIMIZED;
            if ("classic".equals(mode)) return MODE_CLASSIC;
        }
        return MODE_CLASSIC;
    }

    public static void setMode(Context context, int mode) {
        context.getSharedPreferences(PREFS_CN, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_USER_CHOSEN, true).apply();
        applyFiles(context, mode);
    }

    /**
     * 根据已保存的模式同步 shell_init.sh、motd 与 .bashrc（启动/初始化时调用）。
     * 注意：仅在用户主动切换过显示风格后，才尊重 display_mode 文件里记录的模式；
     * 否则一律按默认「中文版」显示，避免旧版残留 optimized 标记导致默认不是中文版。
     */
    public static void apply(Context context) {
        boolean userChosen = context.getSharedPreferences(PREFS_CN, Context.MODE_PRIVATE)
            .getBoolean(KEY_USER_CHOSEN, false);
        int mode = userChosen ? getMode(context) : MODE_CLASSIC;
        applyFiles(context, mode);
    }

    /**
     * 同步内置的 shell_init.sh（欢迎页 / 提示符 / 命令计时）。
     * 内容与当前版本一致时不重复写盘；必须在创建终端会话之前完成，
     * 否则首次启动会因为文件尚未生成而看不到欢迎页。
     */
    public static void ensureShellInit(Context context) {
        try {
            String tpl = readRaw(context, R.raw.cn_shell_init);
            if (tpl == null || tpl.isEmpty()) return;
            String content = tpl
                .replace("@TERMUX_PREFIX@", TermuxConstants.TERMUX_PREFIX_DIR_PATH)
                .replace("@TERMUX_HOME@", TermuxConstants.TERMUX_HOME_DIR_PATH);
            File f = shellInitFile();
            if (f.isFile() && content.equals(readText(f))) return;
            writeText(f, content);
            try {
                f.setReadable(true, false);
            } catch (Exception ignored) {
            }
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to sync shell_init.sh", e);
        }
    }

    public static int modeNameRes(int mode) {
        switch (mode) {
            case MODE_OPTIMIZED: return R.string.cn_settings_display_optimized;
            case MODE_NATIVE: return R.string.cn_settings_display_native;
            default: return R.string.cn_settings_display_classic;
        }
    }

    // ---------------------------------------------------------------------
    // 启动欢迎开关（写入文件，shell 启动欢迎即时读取）
    // ---------------------------------------------------------------------

    public static int getWelcomeStyle(Context context) {
        File f = welcomeFile();
        if (f.isFile() && "off".equals(readText(f).trim())) {
            return WELCOME_OFF;
        }
        return WELCOME_ON;
    }

    public static void setWelcomeStyle(Context context, int style) {
        try {
            File f = welcomeFile();
            File dir = f.getParentFile();
            if (dir != null && !dir.exists()) dir.mkdirs();
            writeText(f, (style == WELCOME_OFF ? "off" : "dashboard") + "\n");
            ensureShellInit(context);
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to set welcome style", e);
        }
    }

    public static int welcomeNameRes(int style) {
        return style == WELCOME_OFF ? R.string.cn_welcome_off : R.string.cn_welcome_on;
    }

    // ---------------------------------------------------------------------
    // 命令计时设置（写入文件，shell 提示符每次刷新时读取）
    // ---------------------------------------------------------------------

    public static int getTimerMode(Context context) {
        File f = timerFile();
        if (f.isFile()) {
            String v = readText(f).trim();
            if ("slow".equals(v)) return TIMER_SLOW;
            if ("off".equals(v)) return TIMER_OFF;
        }
        return TIMER_ALL;
    }

    public static void setTimerMode(Context context, int mode) {
        try {
            File f = timerFile();
            File dir = f.getParentFile();
            if (dir != null && !dir.exists()) dir.mkdirs();
            String v = mode == TIMER_SLOW ? "slow" : (mode == TIMER_OFF ? "off" : "all");
            writeText(f, v + "\n");
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to set timer mode", e);
        }
    }

    public static int timerNameRes(int timer) {
        switch (timer) {
            case TIMER_SLOW: return R.string.cn_timer_slow;
            case TIMER_OFF: return R.string.cn_timer_off;
            default: return R.string.cn_timer_all;
        }
    }

    // ---------------------------------------------------------------------
    // 文件同步
    // ---------------------------------------------------------------------

    private static void applyFiles(Context context, int mode) {
        try {
            File modeF = modeFile();
            File dir = modeF.getParentFile();
            if (dir != null && !dir.exists()) dir.mkdirs();

            String modeValue = mode == MODE_NATIVE ? "native"
                : (mode == MODE_CLASSIC ? "classic" : "optimized");
            writeText(modeF, modeValue + "\n");

            // 1. motd：优化版/经典版欢迎页由 shell_init.sh 动态输出，这里清空避免重复；
            //    原生模式写回经典 Termux 英文欢迎语。
            File motd = motdFile();
            File etc = motd.getParentFile();
            if (etc != null && !etc.exists()) etc.mkdirs();
            if (mode == MODE_NATIVE) {
                String stock = readRaw(context, R.raw.cn_motd_stock);
                if (stock == null) stock = "Welcome to Termux!\n";
                writeText(motd, stock);
            } else {
                writeText(motd, "");
            }

            // 2. ~/.bashrc：优化版/经典版插入受控引用，原生模式整段移除。
            updateBashrc(mode != MODE_NATIVE);

            // 3. 同步内置 shell_init.sh，保证新建会话立即可用
            ensureShellInit(context);
            Logger.logInfo(LOG_TAG, "Applied display mode: " + modeValue);
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to apply display mode", e);
        }
    }

    private static void updateBashrc(boolean loadCnInit) throws Exception {
        File bashrc = bashrcFile();
        File home = bashrc.getParentFile();
        if (home != null && !home.exists()) home.mkdirs();

        List<String> kept = new ArrayList<>();
        if (bashrc.isFile()) {
            String content = readText(bashrc);
            boolean skipping = false;
            for (String line : content.split("\n", -1)) {
                String t = line.trim();
                if (t.equals(BLOCK_START)) {
                    skipping = true;
                    continue;
                }
                if (t.equals(BLOCK_END)) {
                    skipping = false;
                    continue;
                }
                if (!skipping) kept.add(line);
            }
            // split 会产生末尾空串，去掉后再按需补换行
            while (!kept.isEmpty() && kept.get(kept.size() - 1).isEmpty()) {
                kept.remove(kept.size() - 1);
            }
        }

        if (loadCnInit) {
            kept.add(BLOCK_START);
            kept.add(SOURCE_LINE);
            kept.add(BLOCK_END);
        }

        StringBuilder sb = new StringBuilder();
        for (String line : kept) {
            sb.append(line).append('\n');
        }
        writeText(bashrc, sb.toString());
    }

    private static String readText(File f) {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(
            new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
            String line;
            boolean first = true;
            while ((line = br.readLine()) != null) {
                if (!first) sb.append('\n');
                sb.append(line);
                first = false;
            }
        } catch (Exception ignored) {
        }
        return sb.toString();
    }

    private static void writeText(File f, String text) throws Exception {
        File parent = f.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        try (BufferedWriter w = new BufferedWriter(
            new OutputStreamWriter(new FileOutputStream(f), StandardCharsets.UTF_8))) {
            w.write(text);
        }
    }

    private static String readRaw(Context context, int resId) {
        try (InputStream in = context.getResources().openRawResource(resId)) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }
}
