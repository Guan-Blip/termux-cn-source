#!/data/data/com.termux/files/usr/bin/bash
# Termux 中文版 - 初始化脚本 (v9)
# 由 App 内置，安装/升级后执行一次
# 功能: 三档显示风格（优化版/经典中文版/原生）、命令计时、7 个国内源、测速脚本、清理旧按键配置

PREFIX="@TERMUX_PREFIX@"
HOME_DIR="@TERMUX_HOME@"
MARKER="$PREFIX/etc/.cn_setup_done_v9"

if [ -f "$MARKER" ]; then
    exit 0
fi

APT_DIR="$PREFIX/etc/apt"
LIST_DIR="$APT_DIR/sources.list.d"
MIRROR_DIR="$PREFIX/etc/termux/mirrors/chinese_mainland"
CN_DIR="$PREFIX/etc/termux-cn"
TERMUX_CACHE_DIR="/data/data/com.termux/cache"
BASHRC="$HOME_DIR/.bashrc"

mkdir -p "$LIST_DIR" "$PREFIX/etc/termux" "$PREFIX/bin" "$HOME_DIR/.termux" "$CN_DIR"

# ---------------------------------------------------------------------------
# 1. 三档显示风格（优化版/经典中文版/原生 Termux）+ 命令计时（shell_init.sh 由 App 同步写入）
# ---------------------------------------------------------------------------
# 欢迎页/提示符/计时脚本 shell_init.sh 由 App 的 CnDisplay 从 raw/cn_shell_init.sh 同步写入

strip_cn_block() {
    local file="$1"
    [ -f "$file" ] || return 0
    awk '
        /^# >>> termux-cn-prompt >>>$/ { skip = 1; next }
        /^# <<< termux-cn-prompt <<<$/ { skip = 0; next }
        !skip { print }
    ' "$file" > "$file.cn_tmp" 2>/dev/null && mv "$file.cn_tmp" "$file"
    rm -f "$file.cn_tmp" 2>/dev/null
}

ensure_cn_block() {
    local file="$1"
    strip_cn_block "$file"
    {
        if [ -s "$file" ]; then
            echo ""
        fi
        echo "# >>> termux-cn-prompt >>>"
        echo '[ -r "$PREFIX/etc/termux-cn/shell_init.sh" ] && . "$PREFIX/etc/termux-cn/shell_init.sh"'
        echo "# <<< termux-cn-prompt <<<"
    } >> "$file"
}

# 显示模式：未记录时默认使用中文版；native 表示用户主动选择原生 Termux
DISPLAY_MODE="classic"
if [ -f "$CN_DIR/display_mode" ]; then
    DISPLAY_MODE=$(tr -d '[:space:]' < "$CN_DIR/display_mode" 2>/dev/null)
    [ -z "$DISPLAY_MODE" ] && DISPLAY_MODE="classic"
else
    echo "classic" > "$CN_DIR/display_mode"
fi

if [ "$DISPLAY_MODE" = "native" ]; then
    # 原生模式：不注入提示符；motd 由 App 的 CnDisplay 恢复为经典 Termux 文案
    strip_cn_block "$BASHRC"
else
    # 优化版/经典中文版：欢迎页由 shell_init.sh 输出，避免 motd 重复打印
    : > "$PREFIX/etc/motd"
    ensure_cn_block "$BASHRC"
fi

# ---------------------------------------------------------------------------
# 2. 把指定镜像文件真正写入 apt 配置
#    新版 Termux (pkg 2.x) 使用 sources.list.d/main.sources (deb822 格式)，
#    旧版才使用 sources.list，这里统一处理。
# ---------------------------------------------------------------------------
clear_apt_lists() {
    if [ -d "$PREFIX/var/lib/apt/lists" ]; then
        for f in "$PREFIX/var/lib/apt/lists"/*; do
            [ -e "$f" ] || continue
            case "${f##*/}" in
                lock|partial|auxfiles) continue ;;
            esac
            rm -f "$f" 2>/dev/null
        done
        rm -rf "$PREFIX/var/lib/apt/lists/partial"/* 2>/dev/null
    fi
    rm -f "$TERMUX_CACHE_DIR/apt/pkgcache.bin" 2>/dev/null
}

apply_mirror_file() {
    local mirror_file="$1"
    [ -f "$mirror_file" ] || return 1

    local MAIN="" ROOT="" X11="" WEIGHT=""
    # 镜像文件是 shell 片段: WEIGHT=... MAIN="..." ROOT="..." X11="..."
    # shellcheck disable=SC1090
    . "$mirror_file"
    [ -z "$MAIN" ] && return 1

    if [ -f "$LIST_DIR/main.sources" ]; then
        sed -i -E "s|^[[:space:]]*URIs:.*|URIs: $MAIN|" "$LIST_DIR/main.sources"
        # 旧的 sources.list 会和 main.sources 重复，导致同一个主源取两次
        rm -f "$APT_DIR/sources.list"
    else
        printf 'deb %s stable main\n' "$MAIN" > "$APT_DIR/sources.list"
    fi

    # 如果装过 root-repo / x11-repo，它们的源也一并改成当前镜像
    if [ -f "$LIST_DIR/root.sources" ] && [ -n "$ROOT" ]; then
        sed -i -E "s|^[[:space:]]*URIs:.*|URIs: $ROOT|" "$LIST_DIR/root.sources"
    fi
    if [ -f "$LIST_DIR/x11.sources" ] && [ -n "$X11" ]; then
        sed -i -E "s|^[[:space:]]*URIs:.*|URIs: $X11|" "$LIST_DIR/x11.sources"
    fi
    if [ -f "$LIST_DIR/root.list" ] && [ -n "$ROOT" ]; then
        printf 'deb %s root stable\n' "$ROOT" > "$LIST_DIR/root.list"
    fi
    if [ -f "$LIST_DIR/x11.list" ] && [ -n "$X11" ]; then
        printf 'deb %s x11 main\n' "$X11" > "$LIST_DIR/x11.list"
    fi

    # pkg 选源锁定到该镜像，避免它继续回到海外默认源
    rm -f "$PREFIX/etc/termux/chosen_mirrors"
    ln -s "$mirror_file" "$PREFIX/etc/termux/chosen_mirrors" 2>/dev/null \
        || cp "$mirror_file" "$PREFIX/etc/termux/chosen_mirrors"

    # 清掉旧源留下的索引和 pkg 缓存，下次 pkg 会只按新源重新拉取
    clear_apt_lists
}

# ---------------------------------------------------------------------------
# 3. 保留用户当前已选的国内源；没有记录时默认清华源
# ---------------------------------------------------------------------------
KEEP_URL=""
if [ -f "$LIST_DIR/main.sources" ]; then
    KEEP_URL=$(grep -m 1 -E '^[[:space:]]*URIs:' "$LIST_DIR/main.sources" 2>/dev/null \
        | sed -E 's|^[[:space:]]*URIs:[[:space:]]*||' | awk '{print $1}')
fi
if [ -z "$KEEP_URL" ] && [ -f "$APT_DIR/sources.list" ]; then
    KEEP_URL=$(grep -m 1 -E '^[[:space:]]*deb[[:space:]]' "$APT_DIR/sources.list" 2>/dev/null | awk '{print $2}')
fi

KEEP_HOST=$(printf '%s' "$KEEP_URL" | sed -E 's|https?://([^/]+).*|\1|')
if [ -z "$KEEP_HOST" ] || [ ! -f "$MIRROR_DIR/$KEEP_HOST" ]; then
    KEEP_HOST="mirrors.tuna.tsinghua.edu.cn"
fi

apply_mirror_file "$MIRROR_DIR/$KEEP_HOST"

# ---------------------------------------------------------------------------
# 4. 测速选源脚本 (7 个国内镜像源，按真实下载速度评分)
# ---------------------------------------------------------------------------
cat > "$PREFIX/bin/termux-cn-speedtest" <<'SPEEDTEST'
#!/data/data/com.termux/files/usr/bin/bash
# 实测 7 个国内镜像源下载速度（真实下载 Packages.gz），自动启用最快的一个
PREFIX="@TERMUX_PREFIX@"
APT_DIR="$PREFIX/etc/apt"
LIST_DIR="$APT_DIR/sources.list.d"
MIRROR_DIR="$PREFIX/etc/termux/mirrors/chinese_mainland"
TMPFILE="$APT_DIR/.cn_speedtest_results"
TERMUX_CACHE_DIR="/data/data/com.termux/cache"
RATE_FILE="$PREFIX/etc/termux-cn/.speedtest_window"
CACHE_FILE="$PREFIX/etc/termux-cn/.speedtest_cache"
RATE_WINDOW=180
RATE_MAX=20

# 频率保护：3 分钟滑动窗口内最多向镜像站发出 20 次实测请求；
# 超出后不再请求，静默复用该源上次实测结果（输出不显示“限速”字样）
take_rate_slot() {
    local now kept=0 ts tmp
    now=$(date +%s)
    mkdir -p "${RATE_FILE%/*}" 2>/dev/null
    tmp="$RATE_FILE.tmp.$$"
    : > "$tmp" 2>/dev/null || return 1
    if [ -f "$RATE_FILE" ]; then
        while IFS= read -r ts; do
            case "$ts" in ''|*[!0-9]*) continue ;; esac
            if [ $((now - ts)) -ge 0 ] && [ $((now - ts)) -lt "$RATE_WINDOW" ]; then
                kept=$((kept + 1))
                printf '%s\n' "$ts" >> "$tmp"
            fi
        done < "$RATE_FILE"
    fi
    if [ "$kept" -ge "$RATE_MAX" ]; then
        rm -f "$tmp"
        return 1
    fi
    printf '%s\n' "$now" >> "$tmp"
    mv "$tmp" "$RATE_FILE" 2>/dev/null
    return 0
}

save_speed_cache() {
    local host="$1" tmp
    tmp="$CACHE_FILE.tmp.$$"
    {
        [ -f "$CACHE_FILE" ] && grep -v "^$host|" "$CACHE_FILE" 2>/dev/null
        printf '%s|%s|%s\n' "$host" "$2" "$3"
    } > "$tmp"
    mv "$tmp" "$CACHE_FILE" 2>/dev/null
}

MIRRORS="
清华大学|mirrors.tuna.tsinghua.edu.cn|https://mirrors.tuna.tsinghua.edu.cn/termux/apt/termux-main
中国科学技术大学|mirrors.ustc.edu.cn|https://mirrors.ustc.edu.cn/termux/termux-main
北京外国语大学|mirrors.bfsu.edu.cn|https://mirrors.bfsu.edu.cn/termux/apt/termux-main
上海交通大学|mirror.sjtu.edu.cn|https://mirror.sjtu.edu.cn/termux/termux-main
南京大学|mirrors.nju.edu.cn|https://mirrors.nju.edu.cn/termux/apt/termux-main
北京大学|mirrors.pku.edu.cn|https://mirrors.pku.edu.cn/termux/apt/termux-main
浙江大学|mirrors.zju.edu.cn|https://mirrors.zju.edu.cn/termux/apt/termux-main
"

clear_apt_lists() {
    if [ -d "$PREFIX/var/lib/apt/lists" ]; then
        for f in "$PREFIX/var/lib/apt/lists"/*; do
            [ -e "$f" ] || continue
            case "${f##*/}" in
                lock|partial|auxfiles) continue ;;
            esac
            rm -f "$f" 2>/dev/null
        done
        rm -rf "$PREFIX/var/lib/apt/lists/partial"/* 2>/dev/null
    fi
    rm -f "$TERMUX_CACHE_DIR/apt/pkgcache.bin" 2>/dev/null
}

apply_mirror_file() {
    local mirror_file="$1"
    [ -f "$mirror_file" ] || return 1
    local MAIN="" ROOT="" X11="" WEIGHT=""
    # shellcheck disable=SC1090
    . "$mirror_file"
    [ -z "$MAIN" ] && return 1

    if [ -f "$LIST_DIR/main.sources" ]; then
        sed -i -E "s|^[[:space:]]*URIs:.*|URIs: $MAIN|" "$LIST_DIR/main.sources"
        rm -f "$APT_DIR/sources.list"
    else
        printf 'deb %s stable main\n' "$MAIN" > "$APT_DIR/sources.list"
    fi

    if [ -f "$LIST_DIR/root.sources" ] && [ -n "$ROOT" ]; then
        sed -i -E "s|^[[:space:]]*URIs:.*|URIs: $ROOT|" "$LIST_DIR/root.sources"
    fi
    if [ -f "$LIST_DIR/x11.sources" ] && [ -n "$X11" ]; then
        sed -i -E "s|^[[:space:]]*URIs:.*|URIs: $X11|" "$LIST_DIR/x11.sources"
    fi
    if [ -f "$LIST_DIR/root.list" ] && [ -n "$ROOT" ]; then
        printf 'deb %s root stable\n' "$ROOT" > "$LIST_DIR/root.list"
    fi
    if [ -f "$LIST_DIR/x11.list" ] && [ -n "$X11" ]; then
        printf 'deb %s x11 main\n' "$X11" > "$LIST_DIR/x11.list"
    fi

    rm -f "$PREFIX/etc/termux/chosen_mirrors"
    ln -s "$mirror_file" "$PREFIX/etc/termux/chosen_mirrors" 2>/dev/null \
        || cp "$mirror_file" "$PREFIX/etc/termux/chosen_mirrors"
    clear_apt_lists
}

echo "正在实测 7 个国内镜像源下载速度（真实下载索引文件，不是 ping 延迟）..."
echo ""

rm -f "$TMPFILE"

if ! command -v curl >/dev/null 2>&1; then
    echo "未找到 curl，请先执行: pkg install curl"
    exit 1
fi

ARCH="$(dpkg --print-architecture 2>/dev/null)"
[ -z "$ARCH" ] && ARCH="aarch64"

printf '%s\n' "$MIRRORS" | while IFS='|' read -r NAME HOST MAIN_DEFAULT; do
    [ -z "$NAME" ] && continue
    MIRROR_FILE="$MIRROR_DIR/$HOST"

    # 官方镜像文件不存在时（如新增的北大/浙大源）自动补全
    if [ ! -f "$MIRROR_FILE" ]; then
        mkdir -p "$MIRROR_DIR"
        BASE="${MAIN_DEFAULT%termux-main}"
        {
            printf 'MAIN="%s"\n' "$MAIN_DEFAULT"
            printf 'ROOT="%stermux-root"\n' "$BASE"
            printf 'X11="%stermux-x11"\n' "$BASE"
            printf 'WEIGHT="1"\n'
        } > "$MIRROR_FILE"
    fi

    MAIN=""
    ROOT=""
    X11=""
    WEIGHT=""
    # shellcheck disable=SC1090
    . "$MIRROR_FILE"
    [ -z "$MAIN" ] && continue

    TEST_URL="${MAIN%/}/dists/stable/main/binary-$ARCH/Packages.gz"
    # 只取前 512KB，避免每次都拉完整个索引；速度按实际读到的字节计算
    if take_rate_slot; then
        IS_REAL=1
        OUT=$(curl -L -s -o /dev/null -r 0-524287 --connect-timeout 4 --max-time 9 \
            -w '%{http_code} %{time_total} %{speed_download} %{size_download}' "$TEST_URL" 2>/dev/null)
    else
        # 3 分钟内的实测次数已用完：不再请求镜像站，复用该源上次实测结果
        IS_REAL=0
        CACHED_LINE=""
        [ -f "$CACHE_FILE" ] && CACHED_LINE=$(grep "^$HOST|" "$CACHE_FILE" 2>/dev/null | tail -n 1)
        if [ -n "$CACHED_LINE" ]; then
            C_SPEED=$(printf '%s' "$CACHED_LINE" | cut -d'|' -f2)
            C_TIME=$(printf '%s' "$CACHED_LINE" | cut -d'|' -f3)
            OUT="200 $C_TIME $C_SPEED 524288"
        else
            OUT="000 0 0 0"
        fi
    fi
    set -- $OUT
    CODE="${1:-000}"
    TIME="${2:-0}"
    SPEED="${3:-0}"
    SIZE="${4:-0}"

    case "$CODE" in
        200|206)
            if [ "${SIZE:-0}" -lt 10000 ] 2>/dev/null; then
                SCORE=0
                MBPS="0.00"
                printf "%-18s 数据异常\n" "$NAME"
            else
                SCORE=$(awk -v s="$SPEED" 'BEGIN { printf "%d", s + 0 }')
                MBPS=$(awk -v s="$SPEED" 'BEGIN { printf "%.2f", (s + 0) / 1048576 }')
                printf "%-18s %7s MB/s  %6.2fs\n" "$NAME" "$MBPS" "$TIME"
                if [ "$IS_REAL" = "1" ]; then
                    save_speed_cache "$HOST" "$SPEED" "$TIME"
                fi
            fi
            ;;
        *)
            SCORE=0
            SPEED=0
            TIME=0
            MBPS="0.00"
            printf "%-18s 连接失败 (%s)\n" "$NAME" "$CODE"
            ;;
    esac
    printf '%s|%s|%s|%s|%s\n' "$SCORE" "$SPEED" "$TIME" "$MIRROR_FILE" "$NAME" >> "$TMPFILE"
done

echo ""
if [ -s "$TMPFILE" ]; then
    BEST_LINE=$(sort -t'|' -k1,1nr "$TMPFILE" | head -n 1)
    BEST_SCORE=$(printf '%s' "$BEST_LINE" | cut -d'|' -f1)
    BEST_SPEED=$(printf '%s' "$BEST_LINE" | cut -d'|' -f2)
    BEST_TIME=$(printf '%s' "$BEST_LINE" | cut -d'|' -f3)
    BEST_FILE=$(printf '%s' "$BEST_LINE" | cut -d'|' -f4)
    BEST_NAME=$(printf '%s' "$BEST_LINE" | cut -d'|' -f5)
    rm -f "$TMPFILE"

    if [ -n "$BEST_SCORE" ] && [ "$BEST_SCORE" -gt 0 ] && [ -f "$BEST_FILE" ]; then
        apply_mirror_file "$BEST_FILE"
        BEST_MBPS=$(awk -v s="$BEST_SPEED" 'BEGIN { printf "%.2f", (s + 0) / 1048576 }')
        echo "✓ 已选用最快源: $BEST_NAME (${BEST_MBPS} MB/s, ${BEST_TIME}s)"
        echo ""
        echo "旧索引已清除，下次执行 'pkg update' 或 'pkg install' 会直接从该源拉取。"
    else
        echo "✗ 所有国内源均不可用，请检查网络连接后重试。"
    fi
else
    echo "✗ 未能完成测速，请检查网络连接后重试。"
fi
SPEEDTEST

# ---------------------------------------------------------------------------
# 5. 查看当前源脚本
# ---------------------------------------------------------------------------
cat > "$PREFIX/bin/termux-cn-source" <<'SOURCECMD'
#!/data/data/com.termux/files/usr/bin/bash
PREFIX="@TERMUX_PREFIX@"
echo "当前启用的软件源:"
echo ""
if [ -f "$PREFIX/etc/apt/sources.list.d/main.sources" ]; then
    grep -E '^[[:space:]]*URIs:' "$PREFIX/etc/apt/sources.list.d/main.sources" 2>/dev/null \
        | sed -E 's/^[[:space:]]*URIs:[[:space:]]*/  main: /'
fi
if [ -f "$PREFIX/etc/apt/sources.list" ]; then
    grep -hE '^[[:space:]]*deb[[:space:]]' "$PREFIX/etc/apt/sources.list" 2>/dev/null \
        | sed -E 's/^[[:space:]]*/  main: /'
fi
for repo in root x11; do
    if [ -f "$PREFIX/etc/apt/sources.list.d/$repo.sources" ]; then
        grep -E '^[[:space:]]*URIs:' "$PREFIX/etc/apt/sources.list.d/$repo.sources" 2>/dev/null \
            | sed -E "s/^[[:space:]]*URIs:[[:space:]]*/  $repo: /"
    fi
done
echo ""
if [ -e "$PREFIX/etc/termux/chosen_mirrors" ]; then
    CHOSEN=$(readlink -f "$PREFIX/etc/termux/chosen_mirrors" 2>/dev/null)
    [ -n "$CHOSEN" ] && echo "pkg 锁定镜像: $(basename "$CHOSEN")"
fi
SOURCECMD

cat > "$PREFIX/bin/termux-cn-repair" <<'REPAIRCMD'
#!/data/data/com.termux/files/usr/bin/bash
# 修复 ffmpeg 等包动态库符号缺失（libc++ 与 libglslang 版本错位）
set -u
echo "==> 1/4 解除卡住的 ffmpeg 配置状态"
dpkg --remove --force-depends ffmpeg >/dev/null 2>&1 || true
apt --fix-broken install -y >/dev/null 2>&1 || true

echo "==> 2/4 刷新软件源索引"
pkg update -y || { echo "✗ pkg update 失败，请检查网络后重试"; exit 1; }

echo "==> 3/4 升级全部已安装软件包（关键：同步升级 libc++ 等依赖）"
pkg upgrade -y || echo "部分软件包升级有提示，继续尝试修复 ffmpeg"

echo "==> 4/4 重新安装 ffmpeg"
pkg install -y ffmpeg || { echo "✗ ffmpeg 安装失败，请把上面报错内容反馈出来"; exit 1; }

echo ""
echo "✓ 修复完成，可执行 ffmpeg -version 验证"
REPAIRCMD

chmod 700 "$PREFIX/bin/termux-cn-speedtest"
chmod 700 "$PREFIX/bin/termux-cn-source"

# ---------------------------------------------------------------------------
# 6. 清理旧版写入的中文按键配置，恢复标准按键；关闭响铃震动
# ---------------------------------------------------------------------------
PROPERTIES_FILE="$HOME_DIR/.termux/termux.properties"
if [ -f "$PROPERTIES_FILE" ]; then
    sed -i '/中文优化版虚拟按键/d; /制表/d; /行首/d; /行尾/d; /上页/d; /下页/d' "$PROPERTIES_FILE"
fi
if ! grep -q '^[[:space:]]*bell-character' "$PROPERTIES_FILE" 2>/dev/null; then
    printf '\n# 关闭终端响铃震动，避免误触按键时震动\nbell-character = ignore\n' >> "$PROPERTIES_FILE"
fi

# ---------------------------------------------------------------------------
# 7. 初始化后自动自检并修复软件包（只在检测到异常时静默执行一次）
#    - dpkg 有未配置完的包
#    - ffmpeg 存在但无法运行（动态库符号缺失）
#    - libc++ / ffmpeg 等关键依赖有可升级版本（版本错位的高发原因）
# ---------------------------------------------------------------------------
needs_repair=0
if dpkg --audit 2>/dev/null | grep -q .; then
    needs_repair=1
fi
if [ -x "$PREFIX/bin/ffmpeg" ] && ! "$PREFIX/bin/ffmpeg" -version >/dev/null 2>&1; then
    needs_repair=1
fi
if apt list --upgradable 2>/dev/null | grep -qE '^(libc\+\+|libc\+\+abi|ffmpeg)/'; then
    needs_repair=1
fi
if [ "$needs_repair" = "1" ] && [ -x "$PREFIX/bin/termux-cn-repair" ]; then
    REPAIR_LOG="$PREFIX/etc/.cn_auto_repair.log"
    echo "[$(date '+%F %T')] 初始化检测到软件包需要修复，后台自动运行 termux-cn-repair" > "$REPAIR_LOG"
    ( nohup "$PREFIX/bin/termux-cn-repair" >> "$REPAIR_LOG" 2>&1 & )
fi

# ---------------------------------------------------------------------------
# 8. 标记完成
# ---------------------------------------------------------------------------
echo "done" > "$MARKER"

# 旧版标记无需保留
rm -f "$PREFIX/etc/.cn_setup_done_v4" "$PREFIX/etc/.cn_setup_done_v5" \
    "$PREFIX/etc/.cn_setup_done_v6" "$PREFIX/etc/.cn_setup_done_v7" \
    "$PREFIX/etc/.cn_setup_done_v8" 2>/dev/null
