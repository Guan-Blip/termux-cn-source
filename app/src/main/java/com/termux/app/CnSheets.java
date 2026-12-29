package com.termux.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.termux.R;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 中文版：统一使用“贴边悬浮小卡片”代替底部大弹层。
 * 卡片宽度较窄、无遮罩、可滚动，点卡片外任意位置关闭，尽量不遮挡终端内容。
 */
public class CnSheets {

    /** 文件选择请求码：导入包名 / 导出包名清单。 */
    public static final int REQUEST_IMPORT_PACKAGES_FILE = 8811;
    public static final int REQUEST_EXPORT_PACKAGES_FILE = 8812;
    private static CommandSender sImportSender;
    private static boolean sExportJson;

    public interface CommandSender {
        void send(String command, boolean pressEnter);
    }

    public interface MirrorSwitcher {
        void switchTo(Mirror mirror);
    }

    public interface ThemePicked {
        void onPicked(int index);
    }

    public interface PanelBuilder {
        void build(LinearLayout content);
    }

    public static class MenuItem {
        public final String icon;
        public final String title;
        public final String subtitle;
        public final int color;
        public final Runnable action;

        public MenuItem(String icon, String title, String subtitle, int color, Runnable action) {
            this.icon = icon;
            this.title = title;
            this.subtitle = subtitle;
            this.color = color;
            this.action = action;
        }
    }

    public static class Mirror {
        public final String name;
        public final String shortName;
        public final String url;
        public final int color;

        public Mirror(String name, String shortName, String url, int color) {
            this.name = name;
            this.shortName = shortName;
            this.url = url;
            this.color = color;
        }
    }

    public static class PackageInfo {
        public final String name;
        public final String desc;

        public PackageInfo(String name, String desc) {
            this.name = name;
            this.desc = desc;
        }
    }

    public static class PackageSection {
        public final String title;
        public final List<PackageInfo> packages;

        public PackageSection(String title, List<PackageInfo> packages) {
            this.title = title;
            this.packages = packages;
        }
    }

    public static class SettingRow {
        public final String title;
        public final String subtitle;
        public final String value;
        public final Runnable action;
        public final String icon;
        public final int color;

        public SettingRow(String title, String subtitle, String value, Runnable action) {
            this(title, subtitle, value, action, null, 0);
        }

        public SettingRow(String title, String subtitle, String value, Runnable action,
                          String icon, int color) {
            this.title = title;
            this.subtitle = subtitle;
            this.value = value;
            this.action = action;
            this.icon = icon;
            this.color = color;
        }
    }

    public static class SettingGroup {
        public final String title;
        public final List<SettingRow> rows;

        public SettingGroup(String title, List<SettingRow> rows) {
            this.title = title;
            this.rows = rows;
        }
    }

    public static List<Mirror> defaultMirrors() {
        List<Mirror> list = new ArrayList<>();
        list.add(new Mirror("清华大学", "清", "https://mirrors.tuna.tsinghua.edu.cn/termux/apt/termux-main", 0xFF6A4BB8));
        list.add(new Mirror("中国科学技术大学", "中", "https://mirrors.ustc.edu.cn/termux/termux-main", 0xFF2A6DD9));
        list.add(new Mirror("北京外国语大学", "外", "https://mirrors.bfsu.edu.cn/termux/apt/termux-main", 0xFF1B8A72));
        list.add(new Mirror("上海交通大学", "交", "https://mirror.sjtu.edu.cn/termux/termux-main", 0xFFC0392B));
        list.add(new Mirror("南京大学", "南", "https://mirrors.nju.edu.cn/termux/apt/termux-main", 0xFFB0741B));
        list.add(new Mirror("北京大学", "北", "https://mirrors.pku.edu.cn/termux/apt/termux-main", 0xFF8C1D2F));
        list.add(new Mirror("浙江大学", "浙", "https://mirrors.zju.edu.cn/termux/apt/termux-main", 0xFF1F5EA8));
        list.add(new Mirror("腾讯云", "腾", "https://mirrors.cloud.tencent.com/termux/apt/termux-main", 0xFF0284C7));
        list.add(new Mirror("华中科技大学", "华", "https://mirrors.hust.edu.cn/termux/apt/termux-main", 0xFF0D9488));
        list.add(new Mirror("南方科技大学", "科", "https://mirrors.sustech.edu.cn/termux/apt/termux-main", 0xFFDB2777));
        list.add(new Mirror("哈尔滨工业大学", "哈", "https://mirrors.hit.edu.cn/termux/apt/termux-main", 0xFF4F46E5));
        list.add(new Mirror("山东大学", "山", "https://mirrors.sdu.edu.cn/termux/apt/termux-main", 0xFF65A30D));
        return list;
    }

    /** 推荐软件包清单（技术层面值得装上的常用包）。 */
    public static List<PackageSection> defaultPackageSections(Context ctx) {
        List<PackageSection> sections = new ArrayList<>();

        // 我的导入（设置里手动导入的包名）
        List<String> imported = loadImportedPackages(ctx);
        if (!imported.isEmpty()) {
            List<PackageInfo> mine = new ArrayList<>();
            for (String name : imported) {
                mine.add(new PackageInfo(name, ctx.getString(R.string.cn_pkg_imported_desc)));
            }
            sections.add(new PackageSection(ctx.getString(R.string.cn_pkg_section_imported), mine));
        }

        List<PackageInfo> basic = new ArrayList<>();
        basic.add(new PackageInfo("git", "版本控制，克隆 GitHub 仓库必备"));
        basic.add(new PackageInfo("curl", "下载网页 / 文件、调试接口"));
        basic.add(new PackageInfo("wget", "稳定的文件下载工具"));
        basic.add(new PackageInfo("aria2", "多线程下载，支持断点续传"));
        basic.add(new PackageInfo("unzip", "解压 zip 压缩包"));
        basic.add(new PackageInfo("zip", "创建 zip 压缩包"));
        basic.add(new PackageInfo("tar", "打包 / 解压 tar.gz"));
        basic.add(new PackageInfo("xz-utils", "高压缩率 .xz 解压工具"));
        basic.add(new PackageInfo("unrar", "解压 RAR 压缩包"));
        basic.add(new PackageInfo("7zip", "7z 高压缩比归档"));
        basic.add(new PackageInfo("zstd", "现代高速压缩 / 解压工具"));
        basic.add(new PackageInfo("openssh", "ssh / scp 远程登录与传文件"));
        basic.add(new PackageInfo("tmux", "终端多窗口，断线会话不丢"));
        basic.add(new PackageInfo("screen", "老牌会话保持工具"));
        basic.add(new PackageInfo("htop", "实时查看进程与资源占用"));
        basic.add(new PackageInfo("tree", "树状显示目录结构"));
        basic.add(new PackageInfo("less", "分页查看大文件"));
        basic.add(new PackageInfo("file", "识别文件类型"));
        basic.add(new PackageInfo("rsync", "增量同步文件，备份好用"));
        basic.add(new PackageInfo("pv", "管道传输进度条"));
        basic.add(new PackageInfo("git-lfs", "Git 大文件存储支持"));
        basic.add(new PackageInfo("gnupg", "GPG 加密、签名与校验"));
        basic.add(new PackageInfo("openssl-tool", "证书查看与加解密小工具"));
        basic.add(new PackageInfo("busybox", "精简版常用命令合集"));
        sections.add(new PackageSection(ctx.getString(R.string.cn_pkg_section_basic), basic));

        List<PackageInfo> editor = new ArrayList<>();
        editor.add(new PackageInfo("vim", "经典终端编辑器，熟练后效率很高"));
        editor.add(new PackageInfo("neovim", "现代版 Vim，插件生态丰富"));
        editor.add(new PackageInfo("nano", "新手友好的文本编辑器"));
        editor.add(new PackageInfo("micro", "上手简单的终端编辑器"));
        editor.add(new PackageInfo("emacs", "可扩展的老牌编辑器"));
        editor.add(new PackageInfo("helix", "现代模态终端编辑器"));
        editor.add(new PackageInfo("zsh", "更强的交互式 shell"));
        editor.add(new PackageInfo("fish", "开箱即用的友好 shell"));
        editor.add(new PackageInfo("bash-completion", "Bash 命令补全增强"));
        editor.add(new PackageInfo("starship", "高颜值跨 shell 提示符"));
        editor.add(new PackageInfo("neofetch", "终端里显示系统信息"));
        editor.add(new PackageInfo("bat", "带语法高亮的 cat"));
        editor.add(new PackageInfo("fzf", "模糊查找文件与历史命令"));
        editor.add(new PackageInfo("ripgrep", "超快文本搜索（命令 rg）"));
        editor.add(new PackageInfo("fd", "更快的 find，语法更简单"));
        editor.add(new PackageInfo("jq", "命令行格式化 / 解析 JSON"));
        editor.add(new PackageInfo("glow", "终端里渲染 Markdown 文档"));
        editor.add(new PackageInfo("mc", "双栏终端文件管理器"));
        editor.add(new PackageInfo("ranger", "三栏式终端文件管理器"));
        editor.add(new PackageInfo("lf", "轻量的终端文件管理器"));
        editor.add(new PackageInfo("eza", "现代版 ls，带图标与颜色"));
        editor.add(new PackageInfo("zoxide", "智能目录跳转，cd 替代"));
        editor.add(new PackageInfo("lazygit", "Git 操作的终端图形界面"));
        editor.add(new PackageInfo("gitui", "快速的 Git TUI 客户端"));
        editor.add(new PackageInfo("taskwarrior", "命令行待办 / 任务管理"));
        sections.add(new PackageSection(ctx.getString(R.string.cn_pkg_section_editor), editor));

        List<PackageInfo> dev = new ArrayList<>();
        dev.add(new PackageInfo("python", "Python 3 运行环境"));
        dev.add(new PackageInfo("uv", "极速 Python 包管理器"));
        dev.add(new PackageInfo("ruff", "极快的 Python 检查 / 格式化"));
        dev.add(new PackageInfo("nodejs", "Node.js 与 npm"));
        dev.add(new PackageInfo("nodejs-lts", "Node.js 长期支持版"));
        dev.add(new PackageInfo("deno", "现代 TypeScript / JS 运行时"));
        dev.add(new PackageInfo("bun", "超快的 JS / TS 运行时与包管理"));
        dev.add(new PackageInfo("clang", "C / C++ 编译器"));
        dev.add(new PackageInfo("make", "构建工具，编译项目必备"));
        dev.add(new PackageInfo("cmake", "跨平台构建配置工具"));
        dev.add(new PackageInfo("ninja", "高速构建系统"));
        dev.add(new PackageInfo("pkg-config", "查询库的编译 / 链接参数"));
        dev.add(new PackageInfo("autoconf", "生成 configure 脚本"));
        dev.add(new PackageInfo("automake", "GNU 构建规则生成"));
        dev.add(new PackageInfo("libtool", "可移植库构建工具"));
        dev.add(new PackageInfo("just", "命令运行器，Make 的替代"));
        dev.add(new PackageInfo("gdb", "GNU 调试器"));
        dev.add(new PackageInfo("strace", "跟踪系统调用与信号"));
        dev.add(new PackageInfo("valgrind", "内存泄漏与性能分析"));
        dev.add(new PackageInfo("shellcheck", "Shell 脚本静态检查"));
        dev.add(new PackageInfo("golang", "Go 语言工具链"));
        dev.add(new PackageInfo("rust", "Rust 编译器与 cargo"));
        dev.add(new PackageInfo("zig", "Zig 语言与 C/C++ 交叉编译"));
        dev.add(new PackageInfo("nim", "Nim 语言编译器"));
        dev.add(new PackageInfo("ruby", "Ruby 运行环境"));
        dev.add(new PackageInfo("php", "PHP 运行环境"));
        dev.add(new PackageInfo("composer", "PHP 依赖管理"));
        dev.add(new PackageInfo("perl", "Perl 语言运行环境"));
        dev.add(new PackageInfo("lua54", "Lua 5.4 解释器"));
        dev.add(new PackageInfo("openjdk-17", "Java 17 运行与编译环境"));
        dev.add(new PackageInfo("kotlin", "Kotlin 编译器"));
        dev.add(new PackageInfo("gradle", "Java / Android 项目构建"));
        dev.add(new PackageInfo("sqlite", "轻量本地数据库"));
        dev.add(new PackageInfo("mariadb", "MySQL 兼容数据库"));
        dev.add(new PackageInfo("redis", "内存键值数据库"));
        dev.add(new PackageInfo("postgresql", "PostgreSQL 数据库"));
        dev.add(new PackageInfo("nginx", "轻量 Web 服务器"));
        dev.add(new PackageInfo("lighttpd", "轻量级 Web 服务器"));
        dev.add(new PackageInfo("caddy", "自动 HTTPS 的现代 Web 服务器"));
        sections.add(new PackageSection(ctx.getString(R.string.cn_pkg_section_dev), dev));

        List<PackageInfo> network = new ArrayList<>();
        network.add(new PackageInfo("nmap", "端口扫描与网络探测"));
        network.add(new PackageInfo("tcpdump", "抓包分析网络流量"));
        network.add(new PackageInfo("whois", "查询域名注册信息"));
        network.add(new PackageInfo("mtr", "路由追踪 + 丢包统计"));
        network.add(new PackageInfo("dnsutils", "dig / nslookup 域名解析"));
        network.add(new PackageInfo("doggo", "现代 DNS 查询工具"));
        network.add(new PackageInfo("netcat-openbsd", "nc 网络调试工具"));
        network.add(new PackageInfo("socat", "通用数据管道 / 端口转发"));
        network.add(new PackageInfo("iperf3", "局域网 / 网络带宽测速"));
        network.add(new PackageInfo("httpie", "友好的命令行 HTTP 客户端"));
        network.add(new PackageInfo("lynx", "轻量文本浏览器"));
        network.add(new PackageInfo("w3m", "终端网页浏览器"));
        network.add(new PackageInfo("proxychains-ng", "让命令行程序走代理"));
        network.add(new PackageInfo("tor", "Tor 匿名网络"));
        network.add(new PackageInfo("sshpass", "非交互式 ssh 登录"));
        network.add(new PackageInfo("yt-dlp", "下载在线视频音频"));
        network.add(new PackageInfo("rclone", "同步网盘 / 云存储"));
        sections.add(new PackageSection(ctx.getString(R.string.cn_pkg_section_network), network));

        List<PackageInfo> media = new ArrayList<>();
        media.add(new PackageInfo("ffmpeg", "音视频转码 / 剪辑"));
        media.add(new PackageInfo("imagemagick", "图片处理与格式转换"));
        media.add(new PackageInfo("chafa", "在终端里显示图片"));
        media.add(new PackageInfo("exiftool", "读写图片 EXIF 元数据"));
        media.add(new PackageInfo("sox", "音频处理与格式转换"));
        media.add(new PackageInfo("mediainfo", "查看音视频详细参数"));
        media.add(new PackageInfo("flac", "FLAC 无损音频编解码"));
        media.add(new PackageInfo("lame", "MP3 编码器"));
        media.add(new PackageInfo("opus-tools", "Opus 音频编解码"));
        media.add(new PackageInfo("mpg123", "MP3 播放与解码"));
        media.add(new PackageInfo("vorbis-tools", "OGG Vorbis 工具集"));
        media.add(new PackageInfo("mpv", "轻量终端视频播放器"));
        media.add(new PackageInfo("cmus", "轻量终端音乐播放器"));
        media.add(new PackageInfo("ncmpcpp", "MPD 终端音乐播放前端"));
        media.add(new PackageInfo("tesseract", "OCR 图片文字识别"));
        media.add(new PackageInfo("pandoc", "文档格式互转（md / docx / pdf）"));
        media.add(new PackageInfo("poppler", "PDF 查看与提取工具"));
        media.add(new PackageInfo("qpdf", "PDF 合并 / 拆分 / 加密"));
        media.add(new PackageInfo("ghostscript", "PostScript / PDF 处理"));
        media.add(new PackageInfo("termux-api", "调用手机硬件：电量、剪贴板、通知等"));
        sections.add(new PackageSection(ctx.getString(R.string.cn_pkg_section_media), media));

        List<PackageInfo> adv = new ArrayList<>();
        adv.add(new PackageInfo("proot-distro", "在 Termux 里装完整 Linux 发行版"));
        adv.add(new PackageInfo("tsu", "获取 root 权限（需已 root 设备）"));
        adv.add(new PackageInfo("termux-services", "让 sshd 等服务后台常驻"));
        adv.add(new PackageInfo("cmatrix", "矩阵雨屏保，摸鱼用"));
        adv.add(new PackageInfo("cowsay", "让奶牛替你说话"));
        adv.add(new PackageInfo("figlet", "把文字变成大号字符画"));
        adv.add(new PackageInfo("toilet", "彩色字符画标题"));
        adv.add(new PackageInfo("boxes", "给文字加 ASCII 艺术边框"));
        adv.add(new PackageInfo("cbonsai", "会生长的终端盆栽动画"));
        adv.add(new PackageInfo("nyancat", "彩虹猫动画"));
        adv.add(new PackageInfo("tty-clock", "终端大字时钟"));
        adv.add(new PackageInfo("fortune", "随机名言 / 段子"));
        adv.add(new PackageInfo("sl", "跑错命令时的小火车动画"));
        sections.add(new PackageSection(ctx.getString(R.string.cn_pkg_section_extra), adv));

        return sections;
    }

    // ---------------------------------------------------------------------
    // 自定义导入的包名
    // ---------------------------------------------------------------------

    private static final String PREFS_PACKAGES = "cn_packages";
    private static final String KEY_IMPORTED = "imported_pkgs";

    public static List<String> loadImportedPackages(Context ctx) {
        List<String> list = new ArrayList<>();
        String raw = ctx.getSharedPreferences(PREFS_PACKAGES, Context.MODE_PRIVATE)
            .getString(KEY_IMPORTED, "");
        if (raw != null && !raw.isEmpty()) {
            for (String s : raw.split("\n")) {
                s = s.trim();
                if (!s.isEmpty() && !list.contains(s)) list.add(s);
            }
        }
        return list;
    }

    private static void addImportedPackages(Context ctx, List<String> names) {
        List<String> all = loadImportedPackages(ctx);
        for (String n : names) {
            if (!all.contains(n)) all.add(n);
        }
        StringBuilder sb = new StringBuilder();
        for (String n : all) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(n);
        }
        ctx.getSharedPreferences(PREFS_PACKAGES, Context.MODE_PRIVATE)
            .edit().putString(KEY_IMPORTED, sb.toString()).apply();
    }

    /** 解析用户输入的包名（支持空格、逗号、分号、顿号分隔）。 */
    private static List<String> parsePackageNames(String raw) {
        List<String> out = new ArrayList<>();
        if (raw == null) return out;
        for (String piece : raw.split("[\\s,，;；、]+")) {
            String p = piece.trim();
            if (p.isEmpty()) continue;
            if (!p.matches("[A-Za-z0-9][A-Za-z0-9._+-]*")) continue;
            if (!out.contains(p)) out.add(p);
        }
        return out;
    }

    private static int dp(Activity a, int value) {
        return Math.round(value * a.getResources().getDisplayMetrics().density);
    }

    // ---------------------------------------------------------------------
    // 悬浮面板基础设施
    // ---------------------------------------------------------------------

    private static View sPanelOverlay;
    private static View sPopupOverlay;
    private static WeakReference<View> sAnchor;
    private static boolean sAnchorHiddenByOverlay;

    /** 面板打开时暂时隐藏悬浮球，避免和卡片重叠显得别扭。 */
    private static void hideAnchorForOverlay() {
        View anchor = sAnchor != null ? sAnchor.get() : null;
        if (anchor == null) return;
        if (anchor.getVisibility() == View.VISIBLE) {
            anchor.setVisibility(View.INVISIBLE);
            sAnchorHiddenByOverlay = true;
        }
    }

    /** 面板关闭后恢复悬浮球（若之前是用户用音量键隐藏的，则保持隐藏）。 */
    private static void restoreAnchorAfterOverlay() {
        if (!sAnchorHiddenByOverlay) return;
        sAnchorHiddenByOverlay = false;
        View anchor = sAnchor != null ? sAnchor.get() : null;
        // 仅当悬浮球是被面板临时隐藏(INVISIBLE)时才恢复；
        // 若期间用户用音量键把它隐藏了(GONE)，则保持隐藏。
        if (anchor != null && anchor.getVisibility() == View.INVISIBLE)
            anchor.setVisibility(View.VISIBLE);
    }

    /** 悬浮球位置，用于让面板贴近它弹出。 */
    public static void setAnchor(View anchor) {
        sAnchor = anchor == null ? null : new WeakReference<>(anchor);
    }

    private static void dismissPopup() {
        if (sPopupOverlay != null) {
            ViewParent parent = sPopupOverlay.getParent();
            if (parent instanceof ViewGroup) {
                try {
                    ((ViewGroup) parent).removeView(sPopupOverlay);
                } catch (Exception ignored) {
                }
            }
            sPopupOverlay = null;
        }
        restoreAnchorAfterOverlay();
    }

    public static void dismissPanel() {
        if (sPanelOverlay != null) {
            ViewParent parent = sPanelOverlay.getParent();
            if (parent instanceof ViewGroup) {
                try {
                    ((ViewGroup) parent).removeView(sPanelOverlay);
                } catch (Exception ignored) {
                }
            }
            sPanelOverlay = null;
        }
        restoreAnchorAfterOverlay();
    }

    private static GradientDrawable roundedBg(Activity a, int color, int radiusDp, int strokeColor, int strokeDp) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(a, radiusDp));
        g.setColor(color);
        if (strokeDp > 0) g.setStroke(dp(a, strokeDp), strokeColor);
        return g;
    }

    /** 通用悬浮面板：右侧贴边小卡片，无遮罩、可滚动，点击空白处关闭。 */
    public static void showPanel(final Activity activity, String title, String subtitle, int widthDp,
                                 final PanelBuilder builder) {
        dismissPanel();
        dismissPopup();
        ViewGroup rootContent = activity.findViewById(android.R.id.content);
        if (rootContent == null) return;
        final CnTheme.Theme theme = CnTheme.get(activity);

        FrameLayout overlay = new FrameLayout(activity);
        overlay.setLayoutParams(new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        overlay.setClickable(true);
        overlay.setOnClickListener(v -> dismissPanel());

        final LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(activity, 4), dp(activity, 4), dp(activity, 4), dp(activity, 6));
        card.setBackground(CnTheme.panelBackground(activity, 16,
            (theme.accent & 0x00FFFFFF) | 0x99000000));
        card.setElevation(dp(activity, 12));
        card.setClickable(true);

        // 标题栏
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(activity, 8), dp(activity, 6), dp(activity, 2), dp(activity, 2));

        LinearLayout titles = new LinearLayout(activity);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView titleView = new TextView(activity);
        titleView.setText(title);
        titleView.setTextColor(theme.dot);
        titleView.setTextSize(15f);
        titleView.getPaint().setFakeBoldText(true);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titles.addView(titleView);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView sub = new TextView(activity);
            sub.setText(subtitle);
            sub.setTextColor(0xFF8FA3C4);
            sub.setTextSize(10.5f);
            sub.setMaxLines(2);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.topMargin = dp(activity, 1);
            sub.setLayoutParams(slp);
            titles.addView(sub);
        }
        header.addView(titles);

        TextView close = new TextView(activity);
        close.setText("✕");
        close.setTextColor(0xFF9FB0CC);
        close.setTextSize(14f);
        close.setGravity(Gravity.CENTER);
        int closeSize = dp(activity, 30);
        close.setLayoutParams(new LinearLayout.LayoutParams(closeSize, closeSize));
        close.setBackgroundResource(R.drawable.cn_item_ripple);
        close.setClickable(true);
        close.setOnClickListener(v -> dismissPanel());
        header.addView(close);

        card.addView(header, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 内容区
        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(activity, 4), dp(activity, 2), dp(activity, 4), dp(activity, 4));
        builder.build(content);

        final ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.addView(content, new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(scroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        int contentW = rootContent.getWidth() > 0 ? rootContent.getWidth()
            : activity.getResources().getDisplayMetrics().widthPixels;
        final int contentH = rootContent.getHeight() > 0 ? rootContent.getHeight()
            : activity.getResources().getDisplayMetrics().heightPixels;
        int cardWidth = Math.min(dp(activity, widthDp), contentW - dp(activity, 44));

        int top = (int) (contentH * 0.12f);
        View anchor = sAnchor != null ? sAnchor.get() : null;
        if (anchor != null && anchor.getParent() != null) {
            int[] a = new int[2];
            int[] c = new int[2];
            anchor.getLocationInWindow(a);
            rootContent.getLocationInWindow(c);
            top = Math.max(dp(activity, 12), a[1] - c[1]);
        }
        if (top > contentH / 3) top = contentH / 3;

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
            cardWidth, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
        lp.rightMargin = dp(activity, 6);
        lp.topMargin = top;
        overlay.addView(card, lp);

        card.setAlpha(0f);
        card.setScaleX(0.94f);
        card.setScaleY(0.94f);
        card.setPivotX(cardWidth);
        card.setPivotY(0f);

        try {
            rootContent.addView(overlay);
        } catch (Exception e) {
            return;
        }
        sPanelOverlay = overlay;
        hideAnchorForOverlay();

        card.post(() -> {
            int maxH = (int) (contentH * 0.66f);
            if (card.getHeight() > maxH) {
                int headerH = card.getChildAt(0).getHeight();
                ViewGroup.LayoutParams slp = scroll.getLayoutParams();
                slp.height = Math.max(dp(activity, 120), maxH - headerH);
                scroll.setLayoutParams(slp);
            }
            card.post(() -> {
                FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) card.getLayoutParams();
                int cardH = card.getHeight();
                int maxTop = Math.max(dp(activity, 12), contentH - cardH - dp(activity, 12));
                if (p.topMargin > maxTop) {
                    p.topMargin = maxTop;
                    card.setLayoutParams(p);
                }
            });
            card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(130).start();
        });
    }

    // ---------------------------------------------------------------------
    // 紧凑行构建
    // ---------------------------------------------------------------------

    private static View addIconRow(Activity activity, LinearLayout parent, String iconText, String title,
                                   String subtitle, String rightText, int rightColor, int iconColor,
                                   Runnable action) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(activity, (subtitle != null && !subtitle.isEmpty()) ? 48 : 42));
        row.setPadding(dp(activity, 8), dp(activity, 5), dp(activity, 8), dp(activity, 5));
        row.setBackgroundResource(R.drawable.cn_item_ripple);
        row.setClickable(true);
        row.setFocusable(true);

        TextView icon = new TextView(activity);
        int iconSize = dp(activity, 26);
        icon.setLayoutParams(new LinearLayout.LayoutParams(iconSize, iconSize));
        icon.setGravity(Gravity.CENTER);
        icon.setTextSize(12f);
        icon.setTextColor(0xFFFFFFFF);
        icon.setText(iconText);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(iconColor);
        icon.setBackground(bg);
        row.addView(icon);

        LinearLayout texts = new LinearLayout(activity);
        texts.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMarginStart(dp(activity, 9));
        texts.setLayoutParams(tlp);

        TextView titleView = new TextView(activity);
        titleView.setText(title);
        titleView.setTextColor(0xFFF0F5FF);
        titleView.setTextSize(13f);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(titleView);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView sub = new TextView(activity);
            sub.setText(subtitle);
            sub.setTextColor(0xFF8FA3C4);
            sub.setTextSize(10f);
            sub.setSingleLine(true);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.topMargin = dp(activity, 1);
            sub.setLayoutParams(slp);
            texts.addView(sub);
        }
        row.addView(texts);

        if (rightText != null && !rightText.isEmpty()) {
            TextView right = new TextView(activity);
            right.setText(rightText);
            right.setTextColor(rightColor);
            right.setTextSize(11f);
            right.setSingleLine(true);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.setMarginStart(dp(activity, 6));
            right.setLayoutParams(rlp);
            row.addView(right);
        } else {
            TextView arrow = new TextView(activity);
            arrow.setText("›");
            arrow.setTextColor(0xFF5D7091);
            arrow.setTextSize(14f);
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            alp.setMarginStart(dp(activity, 4));
            arrow.setLayoutParams(alp);
            row.addView(arrow);
        }

        if (action != null) {
            row.setOnClickListener(v -> action.run());
        }
        parent.addView(row, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private static View addSectionLabel(Activity activity, LinearLayout parent, String text, CnTheme.Theme theme) {
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(activity, 4), dp(activity, 10), 0, dp(activity, 3));
        header.setLayoutParams(lp);

        View bar = new View(activity);
        bar.setLayoutParams(new LinearLayout.LayoutParams(dp(activity, 3), dp(activity, 10)));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(activity, 2));
        bg.setColor(theme.accent);
        bar.setBackground(bg);
        header.addView(bar);

        TextView tv = new TextView(activity);
        tv.setText(text);
        tv.setTextColor(0xFF8FA3C4);
        tv.setTextSize(11f);
        tv.getPaint().setFakeBoldText(true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.setMarginStart(dp(activity, 6));
        tv.setLayoutParams(tlp);
        header.addView(tv);
        parent.addView(header);
        return header;
    }

    // ---------------------------------------------------------------------
    // 主菜单（紧凑悬浮菜单）
    // ---------------------------------------------------------------------

    /** 贴边悬浮小菜单：宽度固定，垂直排列，点击空白处即消失。 */
    public static void showPopupMenu(final Activity activity, List<MenuItem> items, View anchor) {
        dismissPopup();
        dismissPanel();
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content == null) {
            showList(activity, activity.getString(R.string.cn_menu_title), null, items);
            return;
        }
        CnTheme.Theme theme = CnTheme.get(activity);

        FrameLayout overlay = new FrameLayout(activity);
        overlay.setLayoutParams(new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        overlay.setClickable(true);
        overlay.setOnClickListener(v -> dismissPopup());

        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(activity, 5), dp(activity, 5), dp(activity, 5), dp(activity, 5));
        card.setBackground(CnTheme.panelBackground(activity, 16,
            (theme.accent & 0x00FFFFFF) | 0x99000000));
        card.setElevation(dp(activity, 12));
        card.setClickable(true);

        LayoutInflater inflater = LayoutInflater.from(activity);
        for (MenuItem item : items) {
            View row = inflater.inflate(R.layout.cn_popup_item, card, false);
            TextView icon = row.findViewById(R.id.cn_pop_icon);
            icon.setText(item.icon);
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(item.color);
            icon.setBackground(bg);
            ((TextView) row.findViewById(R.id.cn_pop_title)).setText(item.title);
            row.setOnClickListener(v -> {
                dismissPopup();
                if (item.action != null) item.action.run();
            });
            card.addView(row);
        }

        int cardWidth = dp(activity, 196);
        int rowHeight = dp(activity, 44);
        int pad = dp(activity, 10);
        int estimatedHeight = items.size() * rowHeight + pad * 2;
        int contentH = content.getHeight() > 0 ? content.getHeight() : 1920;

        int anchorY = contentH / 5;
        int anchorH = 0;
        if (anchor != null) {
            int[] a = new int[2];
            int[] c = new int[2];
            anchor.getLocationInWindow(a);
            content.getLocationInWindow(c);
            anchorY = a[1] - c[1];
            anchorH = anchor.getHeight() > 0 ? anchor.getHeight() : dp(activity, 42);
        }
        int top = anchorY + anchorH + dp(activity, 8);
        if (top + estimatedHeight > contentH - dp(activity, 8)) {
            top = anchorY - estimatedHeight - dp(activity, 8);
        }
        if (top < dp(activity, 8)) top = dp(activity, 8);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
            cardWidth, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
        lp.rightMargin = dp(activity, 8);
        lp.topMargin = top;
        overlay.addView(card, lp);

        card.setAlpha(0f);
        card.setScaleX(0.92f);
        card.setScaleY(0.92f);
        card.setPivotX(cardWidth);
        card.setPivotY(0f);

        try {
            content.addView(overlay);
        } catch (Exception e) {
            showList(activity, activity.getString(R.string.cn_menu_title), null, items);
            return;
        }
        hideAnchorForOverlay();
        sPopupOverlay = overlay;
        card.post(() -> {
            int h = card.getHeight();
            if (h > 0) {
                FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) card.getLayoutParams();
                int maxTop = Math.max(dp(activity, 8), content.getHeight() - h - dp(activity, 8));
                if (p.topMargin > maxTop) {
                    p.topMargin = maxTop;
                    card.setLayoutParams(p);
                }
            }
            card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(130).start();
        });
    }

    /** 通用列表（字体大小等），改为悬浮小卡片。 */
    public static void showList(final Activity activity, String title, String subtitle, final List<MenuItem> items) {
        showPanel(activity, title, subtitle, 250, content -> {
            for (final MenuItem item : items) {
                String right = (item.subtitle != null && !item.subtitle.isEmpty()) ? item.subtitle : null;
                addIconRow(activity, content, item.icon, item.title, null, right, 0xFF7EE2A8,
                    item.color, () -> {
                        dismissPanel();
                        if (item.action != null) item.action.run();
                    });
            }
        });
    }

    // ---------------------------------------------------------------------
    // 自定义快捷指令存储
    // ---------------------------------------------------------------------

    private static final String PREFS_QUICK = "cn_quick_commands";
    private static final String KEY_CUSTOM = "custom";

    private static List<String> loadCustomCommands(Context context) {
        List<String> list = new ArrayList<>();
        String raw = context.getSharedPreferences(PREFS_QUICK, Context.MODE_PRIVATE).getString(KEY_CUSTOM, "");
        if (raw != null && !raw.isEmpty()) {
            for (String s : raw.split("\n")) {
                s = s.trim();
                if (!s.isEmpty()) list.add(s);
            }
        }
        return list;
    }

    private static void saveCustomCommands(Context context, List<String> commands) {
        StringBuilder sb = new StringBuilder();
        for (String s : commands) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(s);
        }
        context.getSharedPreferences(PREFS_QUICK, Context.MODE_PRIVATE)
            .edit().putString(KEY_CUSTOM, sb.toString()).apply();
    }

    /** 快捷指令面板：悬浮小卡片，顶部输入命令，下方自定义与常用指令。 */
    public static void showQuickSheet(final Activity activity, final CommandSender sender,
                                      final List<MenuItem> quickItems) {
        showPanel(activity, activity.getString(R.string.cn_quick_title),
            activity.getString(R.string.cn_quick_subtitle), 268, content -> {
                final EditText input = new EditText(activity);
                input.setBackgroundResource(R.drawable.cn_input_bg);
                input.setHint(R.string.cn_quick_input_hint);
                input.setTextColor(0xFFF2F6FF);
                input.setHintTextColor(0xFF6C7F9E);
                input.setTextSize(13f);
                input.setSingleLine(true);
                input.setMaxLines(1);
                input.setPadding(dp(activity, 10), 0, dp(activity, 10), 0);
                input.setImeOptions(EditorInfo.IME_ACTION_SEND);
                input.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 40));
                ilp.setMargins(dp(activity, 4), dp(activity, 2), dp(activity, 4), 0);
                content.addView(input, ilp);

                LinearLayout btnRow = new LinearLayout(activity);
                btnRow.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams brlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                brlp.setMargins(dp(activity, 4), dp(activity, 6), dp(activity, 4), 0);
                btnRow.setLayoutParams(brlp);

                final TextView send = new TextView(activity);
                send.setText(R.string.cn_quick_send);
                send.setTextColor(0xFFFFFFFF);
                send.setTextSize(13f);
                send.setGravity(Gravity.CENTER);
                send.setBackgroundResource(R.drawable.cn_send_btn_bg);
                send.setClickable(true);
                LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, dp(activity, 34), 1f);
                slp.setMarginEnd(dp(activity, 4));
                send.setLayoutParams(slp);
                btnRow.addView(send);

                final TextView save = new TextView(activity);
                save.setText(R.string.cn_quick_save);
                save.setTextColor(0xFFB4C6E2);
                save.setTextSize(13f);
                save.setGravity(Gravity.CENTER);
                save.setBackgroundResource(R.drawable.cn_pill_dark);
                save.setClickable(true);
                LinearLayout.LayoutParams svlp = new LinearLayout.LayoutParams(0, dp(activity, 34), 1f);
                svlp.setMarginStart(dp(activity, 4));
                save.setLayoutParams(svlp);
                btnRow.addView(save);
                content.addView(btnRow);

                TextView section = new TextView(activity);
                section.setText(R.string.cn_quick_section);
                section.setTextColor(0xFF7C8FB0);
                section.setTextSize(11f);
                section.getPaint().setFakeBoldText(true);
                LinearLayout.LayoutParams seclp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                seclp.setMargins(dp(activity, 6), dp(activity, 12), 0, dp(activity, 3));
                section.setLayoutParams(seclp);
                content.addView(section);

                final LinearLayout listBox = new LinearLayout(activity);
                listBox.setOrientation(LinearLayout.VERTICAL);
                content.addView(listBox);

                Runnable submit = () -> {
                    String cmd = input.getText().toString().trim();
                    if (cmd.isEmpty()) {
                        Toast.makeText(activity, R.string.cn_quick_input_hint, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    dismissPanel();
                    sender.send(cmd, true);
                };
                send.setOnClickListener(v -> submit.run());
                save.setOnClickListener(v -> {
                    String cmd = input.getText().toString().trim();
                    if (cmd.isEmpty()) {
                        Toast.makeText(activity, R.string.cn_quick_input_hint, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    List<String> list = loadCustomCommands(activity);
                    if (!list.contains(cmd)) {
                        list.add(0, cmd);
                        saveCustomCommands(activity, list);
                        View row = addIconRow(activity, listBox, "★", cmd, null, null, 0,
                            0xFF6A4BB8, null);
                        row.setOnLongClickListener(click -> {
                            List<String> cur = loadCustomCommands(activity);
                            cur.remove(cmd);
                            saveCustomCommands(activity, cur);
                            listBox.removeView(row);
                            Toast.makeText(activity, R.string.cn_quick_removed_toast, Toast.LENGTH_SHORT).show();
                            return true;
                        });
                        row.setOnClickListener(click -> {
                            dismissPanel();
                            sender.send(cmd, true);
                        });
                        listBox.removeView(row);
                        listBox.addView(row, 0);
                        Toast.makeText(activity, R.string.cn_quick_saved_toast, Toast.LENGTH_SHORT).show();
                    }
                    input.setText("");
                });
                input.setOnEditorActionListener((v, actionId, event) -> {
                    if (actionId == EditorInfo.IME_ACTION_SEND || actionId == EditorInfo.IME_ACTION_DONE) {
                        submit.run();
                        return true;
                    }
                    return false;
                });

                for (final String cmd : loadCustomCommands(activity)) {
                    View row = addIconRow(activity, listBox, "★", cmd, null, null, 0,
                        0xFF6A4BB8, null);
                    row.setOnLongClickListener(v -> {
                        List<String> cur = loadCustomCommands(activity);
                        cur.remove(cmd);
                        saveCustomCommands(activity, cur);
                        listBox.removeView(row);
                        Toast.makeText(activity, R.string.cn_quick_removed_toast, Toast.LENGTH_SHORT).show();
                        return true;
                    });
                    row.setOnClickListener(v -> {
                        dismissPanel();
                        sender.send(cmd, true);
                    });
                }
                for (final MenuItem item : quickItems) {
                    addIconRow(activity, listBox, item.icon, item.title, null, null, 0,
                        item.color, () -> {
                            dismissPanel();
                            if (item.action != null) item.action.run();
                        });
                }
            });
    }

    /**
     * 国内源面板：12 个国内镜像源，打开即并发真实下载测速（不是 ping 延迟），
     * 右侧显示实测下载速度；点击任意一行立即切换，顶部可自动选最快。
     */
    public static void showMirrorSheet(final Activity activity, final List<Mirror> mirrors,
                                       final String currentUrl, final MirrorSwitcher switcher) {
        showPanel(activity, activity.getString(R.string.cn_mirror_sheet_title),
            activity.getString(R.string.cn_mirror_sheet_subtitle), 286, content -> {
                final Handler mainHandler = new Handler(Looper.getMainLooper());
                final int count = mirrors.size();
                final long[] speeds = new long[count];
                final boolean[] finished = new boolean[count];
                final boolean[] isCurrent = new boolean[count];
                final TextView[] badges = new TextView[count];
                final boolean[] autoWait = {false};
                final boolean[] testing = {false};
                final int[] doneCount = {0};
                final Runnable[] pickBestRef = new Runnable[1];
                final Runnable[] startTestRef = new Runnable[1];

                final TextView autoBadge = new TextView(activity);
                autoBadge.setTextSize(10f);
                autoBadge.setGravity(Gravity.CENTER);
                autoBadge.setSingleLine(true);
                autoBadge.setMinWidth(dp(activity, 54));
                autoBadge.setPadding(dp(activity, 6), dp(activity, 3), dp(activity, 6), dp(activity, 3));
                autoBadge.setBackgroundResource(R.drawable.cn_badge_bg);
                autoBadge.setText(R.string.cn_mirror_testing);
                autoBadge.setTextColor(0xFF9FB0CC);
                LinearLayout.LayoutParams ablp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                ablp.setMarginStart(dp(activity, 6));
                autoBadge.setLayoutParams(ablp);

                // 顶部“自动测速并选最快”
                LinearLayout autoRow = new LinearLayout(activity);
                autoRow.setOrientation(LinearLayout.HORIZONTAL);
                autoRow.setGravity(Gravity.CENTER_VERTICAL);
                autoRow.setMinimumHeight(dp(activity, 48));
                autoRow.setPadding(dp(activity, 8), dp(activity, 5), dp(activity, 8), dp(activity, 5));
                autoRow.setBackgroundResource(R.drawable.cn_item_ripple);
                autoRow.setClickable(true);
                autoRow.setFocusable(true);

                TextView autoIcon = new TextView(activity);
                int iconSize = dp(activity, 26);
                autoIcon.setLayoutParams(new LinearLayout.LayoutParams(iconSize, iconSize));
                autoIcon.setGravity(Gravity.CENTER);
                autoIcon.setTextSize(12f);
                autoIcon.setTextColor(0xFFFFFFFF);
                autoIcon.setText("⚡");
                GradientDrawable autoIconBg = new GradientDrawable();
                autoIconBg.setShape(GradientDrawable.OVAL);
                autoIconBg.setColor(0xFF2F74E0);
                autoIcon.setBackground(autoIconBg);
                autoRow.addView(autoIcon);

                LinearLayout autoTexts = new LinearLayout(activity);
                autoTexts.setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams atlp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                atlp.setMarginStart(dp(activity, 9));
                autoTexts.setLayoutParams(atlp);
                TextView autoTitle = new TextView(activity);
                autoTitle.setText(R.string.cn_mirror_auto);
                autoTitle.setTextColor(0xFFF0F5FF);
                autoTitle.setTextSize(12.5f);
                autoTitle.setSingleLine(true);
                autoTexts.addView(autoTitle);
                TextView autoSub = new TextView(activity);
                autoSub.setText(R.string.cn_mirror_auto_sub);
                autoSub.setTextColor(0xFF8FA3C4);
                autoSub.setTextSize(9.5f);
                autoSub.setSingleLine(true);
                autoSub.setEllipsize(TextUtils.TruncateAt.END);
                autoTexts.addView(autoSub);
                autoRow.addView(autoTexts);
                autoRow.addView(autoBadge);
                content.addView(autoRow, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                for (int i = 0; i < count; i++) {
                    final int idx = i;
                    final Mirror mirror = mirrors.get(i);
                    LinearLayout row = new LinearLayout(activity);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setMinimumHeight(dp(activity, 46));
                    row.setPadding(dp(activity, 8), dp(activity, 5), dp(activity, 8), dp(activity, 5));
                    row.setBackgroundResource(R.drawable.cn_item_ripple);
                    row.setClickable(true);
                    row.setFocusable(true);

                    TextView icon = new TextView(activity);
                    int is = dp(activity, 26);
                    icon.setLayoutParams(new LinearLayout.LayoutParams(is, is));
                    icon.setGravity(Gravity.CENTER);
                    icon.setTextSize(12f);
                    icon.setTextColor(0xFFFFFFFF);
                    icon.getPaint().setFakeBoldText(true);
                    icon.setText(mirror.shortName);
                    GradientDrawable ibg = new GradientDrawable();
                    ibg.setShape(GradientDrawable.OVAL);
                    ibg.setColor(mirror.color);
                    icon.setBackground(ibg);
                    row.addView(icon);

                    LinearLayout texts = new LinearLayout(activity);
                    texts.setOrientation(LinearLayout.VERTICAL);
                    LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    tlp.setMarginStart(dp(activity, 9));
                    texts.setLayoutParams(tlp);

                    TextView name = new TextView(activity);
                    name.setText(mirror.name);
                    name.setTextColor(0xFFF0F5FF);
                    name.setTextSize(12.5f);
                    name.setSingleLine(true);
                    name.setEllipsize(TextUtils.TruncateAt.END);
                    texts.addView(name);

                    TextView url = new TextView(activity);
                    url.setText(mirror.url.replace("https://", "").replace("http://", ""));
                    url.setTextColor(0xFF7F93B3);
                    url.setTextSize(9f);
                    url.setSingleLine(true);
                    url.setEllipsize(TextUtils.TruncateAt.MIDDLE);
                    LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    ulp.topMargin = dp(activity, 1);
                    url.setLayoutParams(ulp);
                    texts.addView(url);
                    row.addView(texts);

                    final TextView delay = new TextView(activity);
                    delay.setTextSize(9.5f);
                    delay.setGravity(Gravity.CENTER);
                    delay.setSingleLine(true);
                    delay.setMinWidth(dp(activity, 50));
                    delay.setPadding(dp(activity, 6), dp(activity, 3), dp(activity, 6), dp(activity, 3));
                    delay.setBackgroundResource(R.drawable.cn_badge_bg);
                    LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    dlp.setMarginStart(dp(activity, 6));
                    delay.setLayoutParams(dlp);

                    boolean cur = currentUrl != null
                        && (currentUrl.equals(mirror.url) || sameMirrorHost(currentUrl, mirror.url));
                    isCurrent[i] = cur;
                    if (cur) {
                        delay.setText(R.string.cn_mirror_current);
                        delay.setTextColor(0xFF7EE2A8);
                    } else {
                        delay.setText(R.string.cn_mirror_testing);
                        delay.setTextColor(0xFF9FB0CC);
                    }
                    badges[i] = delay;
                    row.addView(delay);
                    row.setOnClickListener(v -> {
                        dismissPanel();
                        switcher.switchTo(mirror);
                    });
                    content.addView(row, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                }

                pickBestRef[0] = () -> {
                    if (testing[0]) {
                        autoWait[0] = true;
                        autoBadge.setText(R.string.cn_mirror_testing);
                        autoBadge.setTextColor(0xFF9FB0CC);
                        return;
                    }
                    int best = -1;
                    long bestSpeed = 0;
                    for (int i = 0; i < count; i++) {
                        if (finished[i] && speeds[i] > bestSpeed) {
                            bestSpeed = speeds[i];
                            best = i;
                        }
                    }
                    if (best < 0) {
                        Toast.makeText(activity, R.string.cn_mirror_all_failed, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    dismissPanel();
                    switcher.switchTo(mirrors.get(best));
                };
                autoRow.setOnClickListener(v -> pickBestRef[0].run());

                startTestRef[0] = () -> {
                    testing[0] = true;
                    autoWait[0] = false;
                    doneCount[0] = 0;
                    autoBadge.setText(R.string.cn_mirror_testing);
                    autoBadge.setTextColor(0xFF9FB0CC);
                    for (int i = 0; i < count; i++) {
                        final int idx = i;
                        finished[idx] = false;
                        speeds[idx] = 0;
                        TextView b = badges[idx];
                        if (b != null && !isCurrent[idx]) {
                            b.setText(R.string.cn_mirror_testing);
                            b.setTextColor(0xFF9FB0CC);
                        }
                        new Thread(() -> {
                            final long sp = measureSpeed(mirrors.get(idx).url);
                            mainHandler.post(() -> {
                                if (finished[idx]) return;
                                finished[idx] = true;
                                speeds[idx] = sp;
                                TextView badge = badges[idx];
                                if (badge != null && !isCurrent[idx]) {
                                    if (sp <= 0) {
                                        badge.setText(R.string.cn_mirror_timeout);
                                        badge.setTextColor(0xFFFF9E8F);
                                    } else {
                                        badge.setText(formatSpeed(sp));
                                        badge.setTextColor(sp >= 1024 * 1024 ? 0xFF7EE2A8
                                            : (sp >= 350 * 1024 ? 0xFFFFCE73 : 0xFFFF9E8F));
                                    }
                                }
                                doneCount[0]++;
                                if (doneCount[0] >= count) {
                                    testing[0] = false;
                                    autoBadge.setText(R.string.cn_mirror_auto_ready);
                                    autoBadge.setTextColor(0xFF7EE2A8);
                                    if (autoWait[0]) {
                                        autoWait[0] = false;
                                        if (pickBestRef[0] != null) pickBestRef[0].run();
                                    }
                                }
                            });
                        }, "cn-mirror-speed-" + idx).start();
                    }
                };
                startTestRef[0].run();
            });
    }

    /** 推荐软件包面板：悬浮小卡片，顶部搜索，分组列出包名 + 说明，点击即安装。 */
    public static void showPackagesSheet(final Activity activity, final List<PackageSection> sections,
                                         final CommandSender sender) {
        showPanel(activity, activity.getString(R.string.cn_pkg_title),
            activity.getString(R.string.cn_pkg_subtitle), 286, content -> {
                final CnTheme.Theme theme = CnTheme.get(activity);

                // 搜索框
                final EditText search = new EditText(activity);
                search.setBackgroundResource(R.drawable.cn_input_bg);
                search.setHint(R.string.cn_pkg_search_hint);
                search.setTextColor(0xFFF2F6FF);
                search.setHintTextColor(0xFF6C7F9E);
                search.setTextSize(12.5f);
                search.setSingleLine(true);
                search.setMaxLines(1);
                search.setPadding(dp(activity, 10), 0, dp(activity, 10), 0);
                search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
                search.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
                LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 38));
                slp.setMargins(dp(activity, 4), dp(activity, 2), dp(activity, 4), dp(activity, 3));
                content.addView(search, slp);

                final LinearLayout listBox = new LinearLayout(activity);
                listBox.setOrientation(LinearLayout.VERTICAL);
                content.addView(listBox, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                final int[] palette = {0xFF2A6DD9, 0xFF1B8A72, 0xFFB0741B, 0xFF6A4BB8, 0xFFC0392B};
                final String[] query = {""};
                final Runnable[] renderRef = new Runnable[1];

                renderRef[0] = () -> {
                    String q = query[0].trim().toLowerCase(Locale.ROOT);
                    listBox.removeAllViews();
                    int idx = 0;
                    int shown = 0;
                    for (final PackageSection section : sections) {
                        List<PackageInfo> matched = new ArrayList<>();
                        for (PackageInfo pkg : section.packages) {
                            if (q.isEmpty()
                                || pkg.name.toLowerCase(Locale.ROOT).contains(q)
                                || (pkg.desc != null && pkg.desc.toLowerCase(Locale.ROOT).contains(q))) {
                                matched.add(pkg);
                            }
                        }
                        if (matched.isEmpty()) continue;
                        addSectionLabel(activity, listBox, section.title, theme);
                        for (final PackageInfo pkg : matched) {
                            addPackageRow(activity, listBox, pkg, palette[idx++ % palette.length], sender);
                            shown++;
                        }
                    }
                    if (shown == 0) {
                        TextView empty = new TextView(activity);
                        empty.setText(R.string.cn_pkg_empty);
                        empty.setTextColor(0xFF8FA3C4);
                        empty.setTextSize(11.5f);
                        empty.setGravity(Gravity.CENTER);
                        empty.setPadding(dp(activity, 8), dp(activity, 22), dp(activity, 8), dp(activity, 22));
                        listBox.addView(empty);
                    }
                };
                renderRef[0].run();

                search.addTextChangedListener(new android.text.TextWatcher() {
                    @Override
                    public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                    }

                    @Override
                    public void onTextChanged(CharSequence s, int start, int before, int count) {
                    }

                    @Override
                    public void afterTextChanged(android.text.Editable s) {
                        query[0] = s == null ? "" : s.toString();
                        renderRef[0].run();
                    }
                });
            });
    }

    private static void addPackageRow(final Activity activity, LinearLayout parent,
                                      final PackageInfo pkg, int color, final CommandSender sender) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(activity, 46));
        row.setPadding(dp(activity, 8), dp(activity, 5), dp(activity, 8), dp(activity, 5));
        row.setBackgroundResource(R.drawable.cn_item_ripple);
        row.setClickable(true);

        TextView icon = new TextView(activity);
        int is = dp(activity, 26);
        icon.setLayoutParams(new LinearLayout.LayoutParams(is, is));
        icon.setGravity(Gravity.CENTER);
        icon.setTextSize(12f);
        icon.setTextColor(0xFFFFFFFF);
        icon.getPaint().setFakeBoldText(true);
        icon.setText(pkg.name.substring(0, 1).toUpperCase(Locale.US));
        GradientDrawable ibg = new GradientDrawable();
        ibg.setShape(GradientDrawable.OVAL);
        ibg.setColor(color);
        icon.setBackground(ibg);
        row.addView(icon);

        LinearLayout texts = new LinearLayout(activity);
        texts.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMarginStart(dp(activity, 9));
        texts.setLayoutParams(tlp);

        TextView name = new TextView(activity);
        name.setText(pkg.name);
        name.setTextColor(0xFFF0F5FF);
        name.setTextSize(12.5f);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(name);

        TextView desc = new TextView(activity);
        desc.setText(pkg.desc);
        desc.setTextColor(0xFF8FA3C4);
        desc.setTextSize(9.5f);
        desc.setMaxLines(2);
        desc.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = dp(activity, 1);
        desc.setLayoutParams(dlp);
        texts.addView(desc);
        row.addView(texts);

        TextView install = new TextView(activity);
        install.setText(R.string.cn_pkg_install);
        install.setTextColor(0xFF7FB3FF);
        install.setTextSize(10.5f);
        install.setGravity(Gravity.CENTER);
        install.setPadding(dp(activity, 8), 0, dp(activity, 8), 0);
        install.setBackgroundResource(R.drawable.cn_install_btn);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, dp(activity, 26));
        blp.setMarginStart(dp(activity, 6));
        install.setLayoutParams(blp);
        row.addView(install);

        View.OnClickListener click = v -> {
            dismissPanel();
            sender.send("pkg install " + pkg.name, true);
        };
        row.setOnClickListener(click);
        install.setOnClickListener(click);
        parent.addView(row, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    /** 导入包名面板：手动输入 / TXT 文件 / JSON 文件，可保存到推荐面板或立即安装，并可导出清单。 */
    public static void showImportPackagesSheet(final Activity activity, final CommandSender sender,
                                               String prefill) {
        sImportSender = sender;
        showPanel(activity, activity.getString(R.string.cn_import_title),
            activity.getString(R.string.cn_import_sub), 268, content -> {
                final EditText input = new EditText(activity);
                input.setBackgroundResource(R.drawable.cn_input_bg);
                input.setHint(R.string.cn_import_hint);
                input.setTextColor(0xFFF2F6FF);
                input.setHintTextColor(0xFF6C7F9E);
                input.setTextSize(13f);
                input.setSingleLine(true);
                input.setMaxLines(1);
                input.setPadding(dp(activity, 10), 0, dp(activity, 10), 0);
                input.setImeOptions(EditorInfo.IME_ACTION_DONE);
                input.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
                if (prefill != null && !prefill.isEmpty()) input.setText(prefill);
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 40));
                ilp.setMargins(dp(activity, 4), dp(activity, 2), dp(activity, 4), 0);
                content.addView(input, ilp);

                // 从 TXT / JSON 文件导入
                final TextView fromFile = new TextView(activity);
                fromFile.setText(R.string.cn_import_from_file);
                fromFile.setTextColor(0xFFE8F0FF);
                fromFile.setTextSize(12.5f);
                fromFile.setGravity(Gravity.CENTER);
                fromFile.setBackgroundResource(R.drawable.cn_send_btn_bg);
                fromFile.setClickable(true);
                LinearLayout.LayoutParams fflp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 36));
                fflp.setMargins(dp(activity, 4), dp(activity, 6), dp(activity, 4), 0);
                fromFile.setLayoutParams(fflp);
                content.addView(fromFile);

                LinearLayout btnRow = new LinearLayout(activity);
                btnRow.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams brlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                brlp.setMargins(dp(activity, 4), dp(activity, 6), dp(activity, 4), 0);
                btnRow.setLayoutParams(brlp);

                final TextView save = new TextView(activity);
                save.setText(R.string.cn_import_save);
                save.setTextColor(0xFFB4C6E2);
                save.setTextSize(12.5f);
                save.setGravity(Gravity.CENTER);
                save.setBackgroundResource(R.drawable.cn_pill_dark);
                save.setClickable(true);
                LinearLayout.LayoutParams svlp = new LinearLayout.LayoutParams(0, dp(activity, 34), 1f);
                svlp.setMarginEnd(dp(activity, 4));
                save.setLayoutParams(svlp);
                btnRow.addView(save);

                final TextView install = new TextView(activity);
                install.setText(R.string.cn_import_install);
                install.setTextColor(0xFFFFFFFF);
                install.setTextSize(12.5f);
                install.setGravity(Gravity.CENTER);
                install.setBackgroundResource(R.drawable.cn_send_btn_bg);
                install.setClickable(true);
                LinearLayout.LayoutParams ilp2 = new LinearLayout.LayoutParams(0, dp(activity, 34), 1f);
                ilp2.setMarginStart(dp(activity, 4));
                install.setLayoutParams(ilp2);
                btnRow.addView(install);
                content.addView(btnRow);

                // 导出当前清单（方便开源分享 / 备份）
                LinearLayout expRow = new LinearLayout(activity);
                expRow.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams erlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                erlp.setMargins(dp(activity, 4), dp(activity, 5), dp(activity, 4), 0);
                expRow.setLayoutParams(erlp);

                final TextView expTxt = new TextView(activity);
                expTxt.setText(R.string.cn_export_txt);
                expTxt.setTextColor(0xFF8FA3C4);
                expTxt.setTextSize(11f);
                expTxt.setGravity(Gravity.CENTER);
                expTxt.setBackgroundResource(R.drawable.cn_pill_dark);
                expTxt.setClickable(true);
                LinearLayout.LayoutParams etlp = new LinearLayout.LayoutParams(0, dp(activity, 30), 1f);
                etlp.setMarginEnd(dp(activity, 4));
                expTxt.setLayoutParams(etlp);
                expRow.addView(expTxt);

                final TextView expJson = new TextView(activity);
                expJson.setText(R.string.cn_export_json);
                expJson.setTextColor(0xFF8FA3C4);
                expJson.setTextSize(11f);
                expJson.setGravity(Gravity.CENTER);
                expJson.setBackgroundResource(R.drawable.cn_pill_dark);
                expJson.setClickable(true);
                LinearLayout.LayoutParams ejlp = new LinearLayout.LayoutParams(0, dp(activity, 30), 1f);
                ejlp.setMarginStart(dp(activity, 4));
                expJson.setLayoutParams(ejlp);
                expRow.addView(expJson);
                content.addView(expRow);

                final TextView tip = new TextView(activity);
                tip.setText(R.string.cn_import_tip);
                tip.setTextColor(0xFF7C8FB0);
                tip.setTextSize(10f);
                tip.setPadding(dp(activity, 6), dp(activity, 6), dp(activity, 6), dp(activity, 2));
                tip.setLineSpacing(0f, 1.15f);
                content.addView(tip);

                fromFile.setOnClickListener(v -> pickImportFile(activity, sender));
                expTxt.setOnClickListener(v -> exportImportedPackages(activity, false));
                expJson.setOnClickListener(v -> exportImportedPackages(activity, true));

                Runnable submitSave = () -> {
                    List<String> names = parsePackageNames(input.getText() != null ? input.getText().toString() : "");
                    if (names.isEmpty()) {
                        Toast.makeText(activity, R.string.cn_import_empty, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    addImportedPackages(activity, names);
                    dismissPanel();
                    Toast.makeText(activity,
                        activity.getString(R.string.cn_import_saved, names.size()), Toast.LENGTH_SHORT).show();
                };
                Runnable submitInstall = () -> {
                    List<String> names = parsePackageNames(input.getText() != null ? input.getText().toString() : "");
                    if (names.isEmpty()) {
                        Toast.makeText(activity, R.string.cn_import_empty, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    addImportedPackages(activity, names);
                    dismissPanel();
                    sender.send("pkg install " + TextUtils.join(" ", names), true);
                };
                save.setOnClickListener(v -> submitSave.run());
                install.setOnClickListener(v -> submitInstall.run());
            });
    }

    public static void showImportPackagesSheet(final Activity activity, final CommandSender sender) {
        showImportPackagesSheet(activity, sender, "");
    }

    /** 调起系统文档选择器，选择 TXT / JSON 包清单文件。 */
    public static void pickImportFile(Activity activity, CommandSender sender) {
        sImportSender = sender;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES,
            new String[]{"text/plain", "application/json", "application/octet-stream"});
        try {
            activity.startActivityForResult(intent, REQUEST_IMPORT_PACKAGES_FILE);
        } catch (Exception e) {
            Toast.makeText(activity, R.string.cn_import_no_picker, Toast.LENGTH_SHORT).show();
        }
    }

    /** 读取导入文件并自动识别 TXT / JSON，把解析结果预填回导入面板。 */
    public static void handleImportFileResult(Activity activity, Uri uri) {
        String content = readUriText(activity, uri);
        List<String> names = parseImportedContent(content);
        if (names.isEmpty()) {
            Toast.makeText(activity, R.string.cn_import_parse_empty, Toast.LENGTH_SHORT).show();
            showImportPackagesSheet(activity, sImportSender, "");
            return;
        }
        Toast.makeText(activity,
            activity.getString(R.string.cn_import_parsed, names.size()), Toast.LENGTH_SHORT).show();
        showImportPackagesSheet(activity, sImportSender, TextUtils.join(" ", names));
    }

    /** 导出当前「我的导入」包名清单为 TXT 或 JSON 文件。 */
    public static void exportImportedPackages(Activity activity, boolean json) {
        sExportJson = json;
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(json ? "application/json" : "text/plain");
        intent.putExtra(Intent.EXTRA_TITLE,
            json ? "termux-cn-packages.json" : "termux-cn-packages.txt");
        try {
            activity.startActivityForResult(intent, REQUEST_EXPORT_PACKAGES_FILE);
        } catch (Exception e) {
            Toast.makeText(activity, R.string.cn_export_failed, Toast.LENGTH_SHORT).show();
        }
    }

    public static void handleExportFileResult(Activity activity, Uri uri) {
        try {
            List<String> names = loadImportedPackages(activity);
            StringBuilder sb = new StringBuilder();
            if (sExportJson) {
                sb.append("{\n  \"name\": \"termux-cn-packages\",\n  \"packages\": [\n");
                for (int i = 0; i < names.size(); i++) {
                    sb.append("    \"").append(names.get(i)).append("\"");
                    if (i < names.size() - 1) sb.append(',');
                    sb.append('\n');
                }
                sb.append("  ]\n}\n");
            } else {
                for (String n : names) sb.append(n).append('\n');
            }
            try (OutputStream os = activity.getContentResolver().openOutputStream(uri)) {
                if (os == null) throw new IllegalStateException("no output stream");
                os.write(sb.toString().getBytes(StandardCharsets.UTF_8));
            }
            Toast.makeText(activity,
                activity.getString(R.string.cn_export_saved, names.size()), Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(activity, R.string.cn_export_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private static String readUriText(Activity activity, Uri uri) {
        try (InputStream in = activity.getContentResolver().openInputStream(uri)) {
            if (in == null) return "";
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            long total = 0;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
                total += n;
                if (total > 2 * 1024 * 1024) break;
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    /** 解析导入文件内容：自动识别 JSON 数组 / 对象，否则按 TXT 逐行解析。 */
    public static List<String> parseImportedContent(String content) {
        List<String> out = new ArrayList<>();
        if (content == null) return out;
        String text = content.trim();
        if (text.isEmpty()) return out;

        if (text.startsWith("[") || text.startsWith("{")) {
            List<String> fromJson = extractJsonPackageNames(text);
            if (!fromJson.isEmpty()) return fromJson;
        }
        for (String line : text.split("\\r?\\n")) {
            String l = line.trim();
            if (l.isEmpty() || l.startsWith("#") || l.startsWith("//")) continue;
            int ci = l.indexOf(" #");
            if (ci > 0) l = l.substring(0, ci).trim();
            for (String p : parsePackageNames(l)) {
                if (!out.contains(p)) out.add(p);
            }
        }
        return out;
    }

    private static List<String> extractJsonPackageNames(String text) {
        List<String> out = new ArrayList<>();
        try {
            collectJsonNames(new org.json.JSONTokener(text).nextValue(), out, 0);
        } catch (Exception ignored) {
        }
        return out;
    }

    private static void collectJsonNames(Object node, List<String> out, int depth) {
        if (node == null || depth > 8) return;
        if (node instanceof org.json.JSONArray) {
            org.json.JSONArray arr = (org.json.JSONArray) node;
            for (int i = 0; i < arr.length(); i++) {
                Object item = arr.opt(i);
                if (item instanceof String) {
                    addValidPkg((String) item, out);
                } else {
                    collectJsonNames(item, out, depth + 1);
                }
            }
        } else if (node instanceof org.json.JSONObject) {
            org.json.JSONObject obj = (org.json.JSONObject) node;
            String[] containers = {"packages", "pkgs", "names", "list", "items", "data", "content", "apps"};
            for (String key : containers) {
                if (obj.has(key)) {
                    collectJsonNames(obj.opt(key), out, depth + 1);
                    return;
                }
            }
            boolean known = false;
            String[] nameKeys = {"name", "package", "pkg", "id"};
            for (String key : nameKeys) {
                if (obj.has(key)) {
                    known = true;
                    Object v = obj.opt(key);
                    if (v instanceof String) addValidPkg((String) v, out);
                    else collectJsonNames(v, out, depth + 1);
                }
            }
            if (!known) {
                java.util.Iterator<String> it = obj.keys();
                while (it.hasNext()) {
                    Object v = obj.opt(it.next());
                    if (v instanceof String) addValidPkg((String) v, out);
                    else collectJsonNames(v, out, depth + 1);
                }
            }
        }
    }

    private static void addValidPkg(String s, List<String> out) {
        if (s == null) return;
        s = s.trim();
        if (s.length() > 64 || !s.matches("[A-Za-z0-9][A-Za-z0-9._+-]*")) return;
        if (!out.contains(s)) out.add(s);
    }

    // ---------------------------------------------------------------------
    // 设置中心
    // ---------------------------------------------------------------------

    private static void addSettingRow(Activity activity, LinearLayout parent, final SettingRow row,
                                      final CnTheme.Theme theme) {
        LinearLayout rowView = new LinearLayout(activity);
        rowView.setOrientation(LinearLayout.HORIZONTAL);
        rowView.setGravity(Gravity.CENTER_VERTICAL);
        rowView.setMinimumHeight(dp(activity, 44));
        rowView.setPadding(dp(activity, 10), dp(activity, 6), dp(activity, 8), dp(activity, 6));
        rowView.setBackgroundResource(R.drawable.cn_item_ripple);
        rowView.setClickable(true);
        rowView.setFocusable(true);

        LinearLayout texts = new LinearLayout(activity);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView title = new TextView(activity);
        title.setText(row.title);
        title.setTextColor(0xFFF0F5FF);
        title.setTextSize(12.5f);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(title);

        if (row.subtitle != null && !row.subtitle.isEmpty()) {
            TextView sub = new TextView(activity);
            sub.setText(row.subtitle);
            sub.setTextColor(0xFF7C8FB0);
            sub.setTextSize(9.5f);
            sub.setSingleLine(true);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.topMargin = dp(activity, 1);
            sub.setLayoutParams(slp);
            texts.addView(sub);
        }
        rowView.addView(texts);

        if (row.value != null && !row.value.isEmpty()) {
            TextView value = new TextView(activity);
            value.setText(row.value);
            value.setTextColor(0xFF9FB0CC);
            value.setTextSize(10.5f);
            value.setSingleLine(true);
            LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            vlp.setMarginStart(dp(activity, 5));
            value.setLayoutParams(vlp);
            rowView.addView(value);
        }

        TextView arrow = new TextView(activity);
        arrow.setText("›");
        arrow.setTextColor(0xFF5D7091);
        arrow.setTextSize(14f);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.setMarginStart(dp(activity, 3));
        arrow.setLayoutParams(alp);
        rowView.addView(arrow);

        rowView.setOnClickListener(v -> {
            dismissPanel();
            if (row.action != null) row.action.run();
        });
        parent.addView(rowView, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    /** 中文版：控制中心式设置面板——顶部主题大卡片 + 双列功能方块。 */
    public static void showSettingsSheet(final Activity activity, final List<SettingGroup> groups,
                                         final String footer) {
        showPanel(activity, activity.getString(R.string.cn_settings_title), null, 292, content -> {
            final CnTheme.Theme theme = CnTheme.get(activity);
            final String themeTitle = activity.getString(R.string.cn_settings_theme);

            Runnable themeAction = null;
            final List<SettingRow> tiles = new ArrayList<>();
            for (SettingGroup group : groups) {
                for (SettingRow row : group.rows) {
                    if (themeTitle.equals(row.title)) {
                        themeAction = row.action;
                    } else {
                        tiles.add(row);
                    }
                }
            }

            // 1. 主题主卡片
            LinearLayout hero = new LinearLayout(activity);
            hero.setOrientation(LinearLayout.VERTICAL);
            GradientDrawable heroBg;
            if (theme.hasGradient()) {
                heroBg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{
                    (theme.gradStart & 0x00FFFFFF) | 0xF2000000,
                    (theme.gradEnd & 0x00FFFFFF) | 0xF2000000});
            } else {
                heroBg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{
                    (theme.sheetTop & 0x00FFFFFF) | 0xF2000000,
                    (theme.accent & 0x00FFFFFF) | 0xB8000000});
            }
            heroBg.setCornerRadius(dp(activity, 16));
            heroBg.setStroke(dp(activity, 1), (theme.dot & 0x00FFFFFF) | 0x66000000);
            hero.setBackground(rippleWrap(heroBg));
            hero.setPadding(dp(activity, 13), dp(activity, 11), dp(activity, 12), dp(activity, 12));
            hero.setClickable(true);

            LinearLayout heroTop = new LinearLayout(activity);
            heroTop.setOrientation(LinearLayout.HORIZONTAL);
            heroTop.setGravity(Gravity.CENTER_VERTICAL);

            TextView label = new TextView(activity);
            label.setText(R.string.cn_settings_theme_current_label);
            label.setTextColor(0xD9FFFFFF);
            label.setTextSize(10f);
            heroTop.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            int[] previewColors = new int[]{theme.topBar, theme.card, theme.accent, theme.dot};
            for (int pc : previewColors) {
                View dot = new View(activity);
                int ds = dp(activity, 13);
                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ds, ds);
                dlp.setMarginStart(dp(activity, 4));
                dot.setLayoutParams(dlp);
                GradientDrawable dbg = new GradientDrawable();
                dbg.setShape(GradientDrawable.OVAL);
                dbg.setColor(pc);
                dbg.setStroke(Math.max(1, dp(activity, 1)), 0x66FFFFFF);
                dot.setBackground(dbg);
                heroTop.addView(dot);
            }
            hero.addView(heroTop);

            TextView heroName = new TextView(activity);
            heroName.setText(theme.name);
            heroName.setTextColor(0xFFFFFFFF);
            heroName.setTextSize(21f);
            heroName.getPaint().setFakeBoldText(true);
            heroName.setSingleLine(true);
            LinearLayout.LayoutParams hnlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            hnlp.topMargin = dp(activity, 5);
            heroName.setLayoutParams(hnlp);
            hero.addView(heroName);

            TextView heroHint = new TextView(activity);
            heroHint.setText(theme.desc + " · " + activity.getString(R.string.cn_settings_theme_switch_hint));
            heroHint.setTextColor(0xCCFFFFFF);
            heroHint.setTextSize(10f);
            heroHint.setSingleLine(true);
            heroHint.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams hhlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            hhlp.topMargin = dp(activity, 2);
            heroHint.setLayoutParams(hhlp);
            hero.addView(heroHint);

            final Runnable heroAction = themeAction;
            if (heroAction != null) {
                hero.setOnClickListener(v -> {
                    dismissPanel();
                    heroAction.run();
                });
            }
            content.addView(hero, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            // 2. 双列功能方块
            for (int i = 0; i < tiles.size(); i += 2) {
                LinearLayout rowLayout = new LinearLayout(activity);
                rowLayout.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.topMargin = dp(activity, 8);
                rowLayout.setLayoutParams(rlp);

                View left = buildSettingTile(activity, tiles.get(i), theme);
                LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
                llp.setMarginEnd(dp(activity, 4));
                rowLayout.addView(left, llp);

                if (i + 1 < tiles.size()) {
                    View right = buildSettingTile(activity, tiles.get(i + 1), theme);
                    LinearLayout.LayoutParams rrp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
                    rrp.setMarginStart(dp(activity, 4));
                    rowLayout.addView(right, rrp);
                } else {
                    View spacer = new View(activity);
                    LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
                    sp.setMarginStart(dp(activity, 4));
                    rowLayout.addView(spacer, sp);
                }
                content.addView(rowLayout);
            }

            TextView footerTv = new TextView(activity);
            footerTv.setText(footer);
            footerTv.setTextColor(0xFF6E82A3);
            footerTv.setTextSize(10f);
            footerTv.setGravity(Gravity.CENTER);
            footerTv.setLineSpacing(dp(activity, 1), 1f);
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            flp.setMargins(dp(activity, 4), dp(activity, 12), dp(activity, 4), dp(activity, 4));
            footerTv.setLayoutParams(flp);
            content.addView(footerTv);
        });
    }

    private static android.graphics.drawable.Drawable rippleWrap(GradientDrawable content) {
        return new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x33FFFFFF), content, null);
    }

    private static View buildSettingTile(Activity activity, final SettingRow row, CnTheme.Theme theme) {
        LinearLayout tile = new LinearLayout(activity);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setPadding(dp(activity, 10), dp(activity, 10), dp(activity, 10), dp(activity, 9));
        tile.setMinimumHeight(dp(activity, 80));

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(activity, 14));
        bg.setColor((theme.card & 0x00FFFFFF) | 0xB8000000);
        bg.setStroke(Math.max(1, dp(activity, 1)), 0x1FFFFFFF);
        tile.setBackground(rippleWrap(bg));
        tile.setClickable(true);

        TextView icon = new TextView(activity);
        int is = dp(activity, 30);
        icon.setLayoutParams(new LinearLayout.LayoutParams(is, is));
        icon.setGravity(Gravity.CENTER);
        icon.setText(row.icon == null ? "·" : row.icon);
        icon.setTextColor(0xFFFFFFFF);
        icon.setTextSize(row.icon != null && row.icon.length() > 2 ? 10f : 13f);
        icon.getPaint().setFakeBoldText(true);
        GradientDrawable ibg = new GradientDrawable();
        ibg.setCornerRadius(dp(activity, 9));
        int ic = row.color != 0 ? row.color : theme.accent;
        ibg.setColor((ic & 0x00FFFFFF) | 0xCC000000);
        icon.setBackground(ibg);
        tile.addView(icon);

        TextView title = new TextView(activity);
        title.setText(row.title);
        title.setTextColor(0xFF9BADC9);
        title.setTextSize(10.5f);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(activity, 8);
        title.setLayoutParams(tlp);
        tile.addView(title);

        TextView value = new TextView(activity);
        String shown = row.value != null && !row.value.isEmpty() ? row.value
            : (row.subtitle != null ? row.subtitle : "");
        value.setText(shown);
        value.setTextColor(0xFFF3F7FF);
        value.setTextSize(13f);
        value.getPaint().setFakeBoldText(true);
        value.setSingleLine(true);
        value.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.topMargin = dp(activity, 1);
        value.setLayoutParams(vlp);
        tile.addView(value);

        tile.setOnClickListener(v -> {
            dismissPanel();
            if (row.action != null) row.action.run();
        });
        return tile;
    }

    // ---------------------------------------------------------------------
    // 配色方案选择
    // ---------------------------------------------------------------------

    public static void showThemeSheet(final Activity activity, final int currentIndex,
                                      final int currentBgIndex, final ThemePicked callback,
                                      final Runnable onOpenBackground) {
        showPanel(activity, activity.getString(R.string.cn_settings_theme),
            activity.getString(R.string.cn_settings_theme_sub), 246, content -> {
                for (int i = 0; i < CnTheme.count(); i++) {
                    final int idx = i;
                    final CnTheme.Theme t = CnTheme.at(i);
                    LinearLayout row = new LinearLayout(activity);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setMinimumHeight(dp(activity, 46));
                    row.setPadding(dp(activity, 8), dp(activity, 5), dp(activity, 8), dp(activity, 5));
                    row.setBackgroundResource(R.drawable.cn_item_ripple);
                    row.setClickable(true);

                    View dot = new View(activity);
                    dot.setLayoutParams(new LinearLayout.LayoutParams(dp(activity, 18), dp(activity, 18)));
                    GradientDrawable dbg = new GradientDrawable();
                    dbg.setShape(GradientDrawable.OVAL);
                    if (t.hasGradient()) {
                        dbg.setOrientation(GradientDrawable.Orientation.TL_BR);
                        dbg.setColors(new int[]{t.gradStart, t.gradEnd});
                    } else {
                        dbg.setColor(t.dot);
                    }
                    dot.setBackground(dbg);
                    row.addView(dot);

                    LinearLayout texts = new LinearLayout(activity);
                    texts.setOrientation(LinearLayout.VERTICAL);
                    LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    tlp.setMarginStart(dp(activity, 10));
                    texts.setLayoutParams(tlp);

                    TextView name = new TextView(activity);
                    name.setText(t.name);
                    name.setTextColor(0xFFF0F5FF);
                    name.setTextSize(12.5f);
                    texts.addView(name);

                    TextView desc = new TextView(activity);
                    desc.setText(t.desc);
                    desc.setTextColor(0xFF7C8FB0);
                    desc.setTextSize(9.5f);
                    desc.setSingleLine(true);
                    desc.setEllipsize(TextUtils.TruncateAt.END);
                    LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    slp.topMargin = dp(activity, 1);
                    desc.setLayoutParams(slp);
                    texts.addView(desc);
                    row.addView(texts);

                    TextView mark = new TextView(activity);
                    mark.setTextSize(11f);
                    if (i == currentIndex) {
                        mark.setText(R.string.cn_mirror_current);
                        mark.setTextColor(0xFF7EE2A8);
                    } else {
                        mark.setText("›");
                        mark.setTextColor(0xFF5D7091);
                        mark.setTextSize(14f);
                    }
                    LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    mlp.setMarginStart(dp(activity, 4));
                    mark.setLayoutParams(mlp);
                    row.addView(mark);

                    row.setOnClickListener(v -> {
                        dismissPanel();
                        if (callback != null) callback.onPicked(idx);
                    });
                    content.addView(row, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                }

                // 场景背景作为次级入口：默认背景直接跟随配色，需要写实场景时再进这里
                if (onOpenBackground != null) {
                    View divider = new View(activity);
                    divider.setBackgroundColor(0x1AFFFFFF);
                    divider.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 1));
                    content.addView(divider);

                    LinearLayout scene = new LinearLayout(activity);
                    scene.setOrientation(LinearLayout.HORIZONTAL);
                    scene.setGravity(Gravity.CENTER_VERTICAL);
                    scene.setMinimumHeight(dp(activity, 46));
                    scene.setPadding(dp(activity, 8), dp(activity, 6), dp(activity, 8), dp(activity, 6));
                    scene.setBackgroundResource(R.drawable.cn_item_ripple);
                    scene.setClickable(true);

                    TextView icon = new TextView(activity);
                    icon.setText("🖼");
                    icon.setTextSize(15f);
                    scene.addView(icon);

                    LinearLayout sceneTexts = new LinearLayout(activity);
                    sceneTexts.setOrientation(LinearLayout.VERTICAL);
                    LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    stlp.setMarginStart(dp(activity, 10));
                    sceneTexts.setLayoutParams(stlp);

                    TextView sName = new TextView(activity);
                    sName.setText(R.string.cn_theme_scene_entry);
                    sName.setTextColor(0xFFF0F5FF);
                    sName.setTextSize(12.5f);
                    sceneTexts.addView(sName);

                    TextView sDesc = new TextView(activity);
                    sDesc.setText(currentBgIndex == 0
                        ? activity.getString(R.string.cn_theme_scene_default)
                        : CnBackground.name(activity, currentBgIndex));
                    sDesc.setTextColor(0xFF7C8FB0);
                    sDesc.setTextSize(9.5f);
                    sDesc.setSingleLine(true);
                    sDesc.setEllipsize(TextUtils.TruncateAt.END);
                    LinearLayout.LayoutParams sslp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    sslp.topMargin = dp(activity, 1);
                    sDesc.setLayoutParams(sslp);
                    sceneTexts.addView(sDesc);
                    scene.addView(sceneTexts);

                    TextView arrow = new TextView(activity);
                    arrow.setText("›");
                    arrow.setTextColor(0xFF5D7091);
                    arrow.setTextSize(16f);
                    scene.addView(arrow);

                    scene.setOnClickListener(v -> {
                        dismissPanel();
                        onOpenBackground.run();
                    });
                    content.addView(scene, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                }
            });
    }

    // ---------------------------------------------------------------------
    // 终端背景选择（默认 + 全新场景背景）
    // ---------------------------------------------------------------------

    public static void showBackgroundSheet(final Activity activity, final int currentIndex,
                                           final ThemePicked callback) {
        showPanel(activity, activity.getString(R.string.cn_bg_title),
            activity.getString(R.string.cn_bg_sub), 286, content -> {
                final CnTheme.Theme theme = CnTheme.get(activity);
                LinearLayout rowLayout = null;
                for (int i = 0; i < CnBackground.COUNT; i++) {
                    final int idx = i;
                    if (i % 2 == 0) {
                        rowLayout = new LinearLayout(activity);
                        rowLayout.setOrientation(LinearLayout.HORIZONTAL);
                        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                        rlp.topMargin = i == 0 ? dp(activity, 2) : dp(activity, 7);
                        rowLayout.setLayoutParams(rlp);
                        content.addView(rowLayout);
                    }

                    LinearLayout card = new LinearLayout(activity);
                    card.setOrientation(LinearLayout.VERTICAL);
                    card.setPadding(dp(activity, 6), dp(activity, 6), dp(activity, 6), dp(activity, 7));
                    card.setClickable(true);

                    GradientDrawable cbg = new GradientDrawable();
                    cbg.setCornerRadius(dp(activity, 12));
                    cbg.setColor(i == currentIndex
                        ? (theme.accent & 0x00FFFFFF) | 0x33000000
                        : (theme.card & 0x00FFFFFF) | 0xB3000000);
                    cbg.setStroke(Math.max(1, dp(activity, i == currentIndex ? 2 : 1)),
                        i == currentIndex ? theme.accent : 0x26FFFFFF);
                    card.setBackground(cbg);

                    android.widget.ImageView preview = new android.widget.ImageView(activity);
                    GradientDrawable pv = new GradientDrawable();
                    pv.setCornerRadius(dp(activity, 9));
                    pv.setColor(0xFF0B1018);
                    preview.setBackground(pv);
                    preview.setClipToOutline(true);
                    preview.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
                    preview.setImageDrawable(CnBackground.previewDrawable(activity, i, 240, 144));
                    LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 62));
                    preview.setLayoutParams(plp);
                    card.addView(preview);

                    android.widget.LinearLayout nameRow = new android.widget.LinearLayout(activity);
                    nameRow.setOrientation(LinearLayout.HORIZONTAL);
                    nameRow.setGravity(Gravity.CENTER_VERTICAL);
                    LinearLayout.LayoutParams nrlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    nrlp.topMargin = dp(activity, 5);
                    nameRow.setLayoutParams(nrlp);

                    TextView name = new TextView(activity);
                    name.setText(CnBackground.name(activity, i));
                    name.setTextColor(i == currentIndex ? theme.dot : 0xFFF0F5FF);
                    name.setTextSize(11.5f);
                    name.getPaint().setFakeBoldText(i == currentIndex);
                    name.setSingleLine(true);
                    name.setEllipsize(TextUtils.TruncateAt.END);
                    name.setLayoutParams(new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    nameRow.addView(name);

                    if (i == currentIndex) {
                        TextView cur = new TextView(activity);
                        cur.setText("✓");
                        cur.setTextColor(0xFF7EE2A8);
                        cur.setTextSize(11f);
                        nameRow.addView(cur);
                    }
                    card.addView(nameRow);

                    TextView desc = new TextView(activity);
                    desc.setText(CnBackground.desc(activity, i));
                    desc.setTextColor(0xFF8497B5);
                    desc.setTextSize(9f);
                    desc.setSingleLine(true);
                    desc.setEllipsize(TextUtils.TruncateAt.END);
                    LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    dlp.topMargin = dp(activity, 1);
                    desc.setLayoutParams(dlp);
                    card.addView(desc);

                    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    if (i % 2 == 0) {
                        clp.setMarginEnd(dp(activity, 4));
                    } else {
                        clp.setMarginStart(dp(activity, 4));
                    }
                    card.setLayoutParams(clp);
                    card.setOnClickListener(v -> {
                        dismissPanel();
                        if (callback != null) callback.onPicked(idx);
                    });
                    rowLayout.addView(card);

                    if (i % 2 == 1) {
                        rowLayout = null;
                    }
                }
                if (rowLayout != null) {
                    View spacer = new View(activity);
                    LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                        0, 1, 1f);
                    slp.setMarginStart(dp(activity, 4));
                    spacer.setLayoutParams(slp);
                    rowLayout.addView(spacer);
                }
            });
    }

    // ---------------------------------------------------------------------
    // 关于（保留原作者署名与开源协议）
    // ---------------------------------------------------------------------

    public static void showAboutSheet(final Activity activity, final String version) {
        final String[][] rows = new String[][]{
            {activity.getString(R.string.cn_about_project_label), activity.getString(R.string.cn_about_project_value)},
            {activity.getString(R.string.cn_about_author_label), activity.getString(R.string.cn_about_author_value)},
            {activity.getString(R.string.cn_about_cn_author_label), activity.getString(R.string.cn_about_cn_author_value)},
            {activity.getString(R.string.cn_about_license_label), activity.getString(R.string.cn_about_license_value)},
            {activity.getString(R.string.cn_about_exceptions_label), activity.getString(R.string.cn_about_exceptions_value)},
            {activity.getString(R.string.cn_about_version_label), activity.getString(R.string.cn_about_version_value, version)}
        };
        showPanel(activity, activity.getString(R.string.cn_about_title),
            activity.getString(R.string.cn_about_subtitle), 330, content -> {
                for (String[] pair : rows) {
                    LinearLayout row = new LinearLayout(activity);
                    row.setOrientation(LinearLayout.VERTICAL);
                    row.setPadding(dp(activity, 8), dp(activity, 6), dp(activity, 8), dp(activity, 6));
                    TextView label = new TextView(activity);
                    label.setText(pair[0]);
                    label.setTextColor(0xFF7C8FB0);
                    label.setTextSize(10f);
                    row.addView(label);
                    TextView value = new TextView(activity);
                    value.setText(pair[1]);
                    value.setTextColor(0xFFF0F5FF);
                    value.setTextSize(12.5f);
                    LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    vlp.topMargin = dp(activity, 1);
                    value.setLayoutParams(vlp);
                    row.addView(value);
                    content.addView(row, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                }

                TextView note = new TextView(activity);
                note.setText(R.string.cn_about_note);
                note.setTextColor(0xFF8FA3C4);
                note.setTextSize(10.5f);
                note.setLineSpacing(dp(activity, 1), 1f);
                LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                nlp.setMargins(dp(activity, 8), dp(activity, 8), dp(activity, 8), dp(activity, 4));
                note.setLayoutParams(nlp);
                content.addView(note);

                addIconRow(activity, content, "§", activity.getString(R.string.cn_about_view_license),
                    "GNU General Public License v3.0", null, 0, 0xFF6A4BB8, () -> {
                        dismissPanel();
                        showLicenseSheet(activity);
                    });
                addIconRow(activity, content, "M", activity.getString(R.string.cn_about_view_shared_license),
                    "MIT + Exceptions (GPLv3 / Classpath / Apache 2.0)", null, 0, 0xFF2A9D8F, () -> {
                        dismissPanel();
                        showSharedLicenseSheet(activity);
                    });
                addIconRow(activity, content, "A", activity.getString(R.string.cn_about_view_apache_license),
                    "Android-Terminal-Emulator · Apache License 2.0", null, 0, 0xFFD97706, () -> {
                        dismissPanel();
                        showApacheLicenseSheet(activity);
                    });
                addIconRow(activity, content, "U", activity.getString(R.string.cn_about_repo_official),
                    "github.com/termux/termux-app", null, 0, 0xFF2E86AB, () -> {
                        dismissPanel();
                        openUrl(activity, "https://github.com/termux/termux-app");
                    });
                addIconRow(activity, content, "G", activity.getString(R.string.cn_about_repo_cn),
                    "github.com/Guan-Blip/termux-cn-source", null, 0, 0xFF8B5CF6, () -> {
                        dismissPanel();
                        openUrl(activity, "https://github.com/Guan-Blip/termux-cn-source");
                    });
            });
    }

    /** 用系统浏览器打开仓库链接。 */
    private static void openUrl(Activity activity, String url) {
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Toast.makeText(activity, url, Toast.LENGTH_LONG).show();
        }
    }

    /** 读取 assets 中的 GPLv3 协议全文并以可滚动悬浮卡片展示。 */
    public static void showLicenseSheet(final Activity activity) {
        showAssetSheet(activity, R.string.cn_license_title,
            R.string.cn_about_license_value, "CN_LICENSE.txt");
    }

    /** termux-shared 模块许可证（MIT + 例外声明）。 */
    public static void showSharedLicenseSheet(final Activity activity) {
        showAssetSheet(activity, R.string.cn_shared_license_title,
            R.string.cn_shared_license_sub, "CN_TERMUX_SHARED_LICENSE.txt");
    }

    /** Apache 2.0 声明（terminal-view / terminal-emulator 中源自 Android-Terminal-Emulator 的代码）。 */
    public static void showApacheLicenseSheet(final Activity activity) {
        showAssetSheet(activity, R.string.cn_apache_license_title,
            R.string.cn_apache_license_sub, "CN_APACHE_LICENSE.txt");
    }

    /** 读取 assets 中的协议文本并以可滚动悬浮卡片展示。 */
    private static void showAssetSheet(final Activity activity, int titleRes, int subtitleRes,
                                       final String assetName) {
        final String license = readAsset(activity, assetName);
        showPanel(activity, activity.getString(titleRes),
            activity.getString(subtitleRes), 296, content -> {
                TextView body = new TextView(activity);
                body.setText(license);
                body.setTextColor(0xFFC9D6EC);
                body.setTextSize(10.5f);
                body.setLineSpacing(dp(activity, 1), 1f);
                body.setTypeface(android.graphics.Typeface.MONOSPACE);
                body.setPadding(dp(activity, 6), dp(activity, 4), dp(activity, 6), dp(activity, 4));
                content.addView(body, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            });
    }

    private static String readAsset(Context context, String name) {
        java.io.InputStream in = null;
        try {
            in = context.getAssets().open(name);
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } catch (Exception e) {
            return "";
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    /** 仅比较主机名，忽略末尾斜杠或镜像新旧路径差异。 */
    private static boolean sameMirrorHost(String a, String b) {
        try {
            String ha = new URL(a).getHost();
            String hb = new URL(b).getHost();
            return ha != null && ha.equalsIgnoreCase(hb);
        } catch (Exception e) {
            return false;
        }
    }

    /** 测速时对应 Termux 仓库的架构名。 */
    private static String termuxArch() {
        try {
            String[] abis = android.os.Build.SUPPORTED_ABIS;
            String abi = (abis != null && abis.length > 0) ? abis[0] : "";
            if (abi.startsWith("arm64")) return "aarch64";
            if (abi.startsWith("armeabi")) return "arm";
            if (abi.startsWith("x86_64")) return "x86_64";
            if (abi.startsWith("x86")) return "i686";
        } catch (Throwable ignored) {
        }
        return "aarch64";
    }

    // ---------------------------------------------------------------------
    // 测速频率保护：3 分钟滑动窗口内最多发起 20 次实测请求。
    // 达到上限后不再请求镜像站，静默复用该源上次实测结果；
    // 界面不出现“限速”字样，规则见 README_CN.md。
    // ---------------------------------------------------------------------
    private static final long SPEED_GUARD_WINDOW_MS = 3 * 60 * 1000L;
    private static final int SPEED_GUARD_MAX = 20;
    private static final java.util.ArrayDeque<Long> sSpeedRequestTimes = new java.util.ArrayDeque<>();
    private static final java.util.HashMap<String, Long> sSpeedCache = new java.util.HashMap<>();

    private static synchronized boolean takeSpeedSlot() {
        long now = android.os.SystemClock.elapsedRealtime();
        while (!sSpeedRequestTimes.isEmpty()
            && now - sSpeedRequestTimes.peekFirst() >= SPEED_GUARD_WINDOW_MS) {
            sSpeedRequestTimes.pollFirst();
        }
        if (sSpeedRequestTimes.size() >= SPEED_GUARD_MAX) return false;
        sSpeedRequestTimes.addLast(now);
        return true;
    }

    private static synchronized long lastMeasuredSpeed(String baseUrl) {
        Long v = sSpeedCache.get(baseUrl);
        return v != null ? v : -1;
    }

    private static synchronized void rememberMeasuredSpeed(String baseUrl, long bytesPerSec) {
        if (bytesPerSec > 0) sSpeedCache.put(baseUrl, bytesPerSec);
    }

    /**
     * 测速入口：先过频率保护（3 分钟最多 20 次真实请求），再真实下载测速。
     * 超过上限时不请求镜像站，直接复用该源最近一次实测速度。
     */
    private static long measureSpeed(String baseUrl) {
        if (!takeSpeedSlot()) return lastMeasuredSpeed(baseUrl);
        long sp = measureSpeedReal(baseUrl);
        if (sp > 0) rememberMeasuredSpeed(baseUrl, sp);
        return sp;
    }

    /**
     * 真实下载测速：拉取 Packages.gz 的前 256KB，返回字节/秒；失败返回 -1。
     * 只统计建立连接后实际收数据的速度，避免 DNS/TLS 握手拖慢数字造成“假延迟”。
     */
    private static long measureSpeedReal(String baseUrl) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(baseUrl + "/dists/stable/main/binary-" + termuxArch() + "/Packages.gz");
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(4500);
            conn.setReadTimeout(5000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("Range", "bytes=0-262143");
            conn.setRequestProperty("Accept-Encoding", "identity");
            conn.setRequestProperty("Connection", "close");
            conn.setRequestProperty("User-Agent", "TermuxCN/1.0");
            int code = conn.getResponseCode();
            if (code != 200 && code != 206) return -1;

            long headDone = System.nanoTime();
            long total = 0;
            long limit = 262144;
            byte[] buf = new byte[8192];
            try (java.io.InputStream in = conn.getInputStream()) {
                int r;
                while (total < limit) {
                    int want = (int) Math.min(buf.length, limit - total);
                    r = in.read(buf, 0, want);
                    if (r <= 0) break;
                    total += r;
                }
            }
            long elapsedNs = System.nanoTime() - headDone;
            if (total < 8192) return -1;
            long us = Math.max(elapsedNs / 1000, 1);
            return total * 1_000_000L / us;
        } catch (Exception e) {
            return -1;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String formatSpeed(long bytesPerSec) {
        if (bytesPerSec >= 1024 * 1024) {
            return String.format(Locale.US, "%.1fMB/s", bytesPerSec / 1048576f);
        }
        long kbps = Math.max(1, bytesPerSec / 1024);
        return kbps + "KB/s";
    }
}
