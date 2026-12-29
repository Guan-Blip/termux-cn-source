package com.termux.app;

import android.content.Context;

import androidx.annotation.NonNull;

import com.termux.R;
import com.termux.shared.logger.Logger;
import com.termux.shared.shell.command.ExecutionCommand;
import com.termux.shared.shell.command.runner.app.AppShell;
import com.termux.shared.termux.TermuxConstants;
import com.termux.shared.termux.shell.TermuxShellManager;
import com.termux.shared.termux.shell.command.environment.TermuxShellEnvironment;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * Termux 中文版初始化器。
 *
 * 负责在首次启动时执行 App 内置的初始化脚本，完成以下工作：
 * <ul>
 *     <li>配置三档显示风格（优化版/经典中文版/原生）与命令计时</li>
 *     <li>配置 12 个国内镜像源</li>
 *     <li>安装 termux-cn-speedtest / termux-cn-source / termux-cn-repair 快捷命令</li>
 *     <li>初始化后 10 秒后台自检并修复常见软件包异常</li>
 *     <li>清理旧版按键配置</li>
 * </ul>
 *
 * 注意：所有可能耗时的操作（启动 bash 进程等）都在后台线程执行，
 * 不会阻塞界面线程；中文欢迎语是纯文件写入，耗时可以忽略。
 */
public final class TermuxCNSetup {

    private static final String LOG_TAG = "TermuxCNSetup";

    /** 标记文件，用于确保初始化只执行一次（v11：12 个国内源 + 启动自检修复 OpenSSL/OpenSSH/ffmpeg 等异常）。 */
    private static final String SETUP_MARKER_PATH =
        TermuxConstants.TERMUX_PREFIX_DIR_PATH + "/etc/.cn_setup_done_v11";

    private TermuxCNSetup() {}

    /**
     * 如果尚未初始化，则在后台执行中文优化初始化脚本。
     * 该方法可在界面线程调用，不会阻塞。
     *
     * @param context The {@link Context} for operations.
     */
    public static void setupIfNeeded(@NonNull Context context) {
        // 0. 每次启动都同步显示相关文件（shell_init.sh、motd、~/.bashrc），
        //    纯文件写入，很快；确保首次安装/升级后欢迎页和提示符立即可用。
        CnDisplay.apply(context);

        // 已初始化：每次启动都在后台做一次轻量巡检，发现依赖错位/包异常时自动修复
        if (new File(SETUP_MARKER_PATH).exists()) {
            runAutoCheck(context);
            Logger.logDebug(LOG_TAG, "CN setup already done, skipping.");
            return;
        }

        // 2. 其余初始化在后台线程通过 bash 执行
        String script = readRawResourceAsString(context, R.raw.cn_setup_script);
        if (script == null || script.isEmpty()) {
            Logger.logError(LOG_TAG, "Failed to read CN setup script resource.");
            return;
        }

        // 替换占位符为实际路径
        script = script.replace(Pattern.quote("@TERMUX_PREFIX@"), TermuxConstants.TERMUX_PREFIX_DIR_PATH);
        script = script.replace(Pattern.quote("@TERMUX_HOME@"), TermuxConstants.TERMUX_HOME_DIR_PATH);

        ExecutionCommand executionCommand = new ExecutionCommand(
            TermuxShellManager.getNextShellId(),
            TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + "/bash",
            null, script, null,
            ExecutionCommand.Runner.APP_SHELL.getName(), false);
        executionCommand.commandLabel = "CN Setup Command";
        executionCommand.backgroundCustomLogLevel = Logger.LOG_LEVEL_OFF;

        // isSynchronous = false: 在后台线程执行，绝不阻塞界面线程
        AppShell.execute(context, executionCommand, null,
            new TermuxShellEnvironment(), null, false);

        Logger.logInfo(LOG_TAG, "CN setup script launched in background.");
    }

    /**
     * 每次启动后在后台执行一次软件包巡检脚本（脚本内部 10 秒后开始检查，
     * 发现 dpkg 异常、ffmpeg / OpenSSL / OpenSSH 动态库错位或缺少 SSH 主机密钥时自动修复）。
     */
    private static void runAutoCheck(@NonNull Context context) {
        try {
            File autocheck = new File(TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH, "termux-cn-autocheck");
            if (!autocheck.isFile()) return;
            ExecutionCommand cmd = new ExecutionCommand(
                TermuxShellManager.getNextShellId(),
                TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + "/bash",
                null, "exec " + autocheck.getAbsolutePath(), null,
                ExecutionCommand.Runner.APP_SHELL.getName(), false);
            cmd.commandLabel = "CN Auto Check";
            cmd.backgroundCustomLogLevel = Logger.LOG_LEVEL_OFF;
            AppShell.execute(context, cmd, null, new TermuxShellEnvironment(), null, false);
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to launch CN auto check", e);
        }
    }

    /**
     * 清理旧版写入的中文虚拟按键配置，并关闭终端响铃震动。
     * 在 Activity 加载属性前调用，改动立即生效。
     */
    public static void cleanupLegacyProperties() {
        try {
            File termuxDir = new File(TermuxConstants.TERMUX_HOME_DIR_PATH, ".termux");
            if (!termuxDir.exists() && !termuxDir.mkdirs()) {
                Logger.logError(LOG_TAG, "Failed to create .termux directory for properties.");
                return;
            }
            File propFile = new File(termuxDir, "termux.properties");

            java.util.List<String> kept = new java.util.ArrayList<>();
            boolean changed = false;
            boolean hasBell = false;
            boolean hasHideKeyboard = false;

            if (propFile.exists()) {
                try (java.io.BufferedReader reader = new java.io.BufferedReader(
                    new java.io.InputStreamReader(new java.io.FileInputStream(propFile), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        // 旧版由脚本写入的中文按键配置（如 制表/行首/行尾/上页/下页）
                        if (line.contains("中文优化版虚拟按键") || line.contains("制表") || line.contains("行首")
                            || line.contains("行尾") || line.contains("上页") || line.contains("下页")) {
                            changed = true;
                            continue;
                        }
                        String trimmed = line.trim();
                        if (trimmed.startsWith("bell-character")) hasBell = true;
                        if (trimmed.startsWith("hide-soft-keyboard-on-startup")) {
                            // 只补默认值，不覆盖用户自己改过的设置
                            hasHideKeyboard = true;
                            kept.add(line);
                            continue;
                        }
                        kept.add(line);
                    }
                }
            } else {
                changed = true;
            }

            if (!hasBell) {
                kept.add("");
                kept.add("# 关闭终端响铃震动，避免误触按键时震动");
                kept.add("bell-character = ignore");
                changed = true;
            }

            if (!hasHideKeyboard) {
                kept.add("");
                kept.add("# 启动时不自动弹出输入法，点一下终端或输入框再弹出");
                kept.add("hide-soft-keyboard-on-startup = true");
                changed = true;
            }

            if (!changed) return;

            try (java.io.BufferedWriter writer = new java.io.BufferedWriter(
                new java.io.OutputStreamWriter(new java.io.FileOutputStream(propFile), StandardCharsets.UTF_8))) {
                for (String line : kept) {
                    writer.write(line);
                    writer.newLine();
                }
            }
            Logger.logInfo(LOG_TAG, "Updated termux.properties: extra keys, bell and startup keyboard.");
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Failed to cleanup legacy properties", e);
        }
    }

    /** 读取 raw 资源文件内容为字符串。 */
    private static String readRawResourceAsString(Context context, int resourceId) {
        try (InputStream inputStream = context.getResources().openRawResource(resourceId);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int read;
            while ((read = inputStream.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            Logger.logError(LOG_TAG, "Failed to read raw resource: " + e.getMessage());
            return null;
        }
    }
}
