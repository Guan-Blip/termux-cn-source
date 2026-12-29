#!@TERMUX_PREFIX@/bin/bash
# Termux 中文版 - 初始化脚本 (v11)
# 由 App 内置，安装/升级后执行一次
# 功能: 显示模式同步、命令计时、12 个国内镜像源、测速脚本、启动自检与一键修复、清理旧按键配置

PREFIX="@TERMUX_PREFIX@"
HOME_DIR="@TERMUX_HOME@"
MARKER="$PREFIX/etc/.cn_setup_done_v11"

if [ -f "$MARKER" ]; then
    exit 0
fi

APT_DIR="$PREFIX/etc/apt"
LIST_DIR="$APT_DIR/sources.list.d"
MIRROR_DIR="$PREFIX/etc/termux/mirrors/chinese_mainland"
CN_DIR="$PREFIX/etc/termux-cn"
TERMUX_CACHE_DIR="$(dirname "$(dirname "$PREFIX")")/cache"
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

# 某个国内源缺少官方镜像描述文件时（如新增的腾讯云/哈工大等），按标准路径补全
ensure_mirror_file() {
    local host="$1" main="$2"
    local file="$MIRROR_DIR/$host"
    [ -n "$host" ] || return 1
    printf '%s' "$host" | grep -qE '^[A-Za-z0-9][A-Za-z0-9.-]*$' || return 1
    [ -f "$file" ] && return 0
    [ -n "$main" ] || return 1
    mkdir -p "$MIRROR_DIR"
    local base="${main%termux-main}"
    {
        printf 'MAIN="%s"\n' "$main"
        printf 'ROOT="%stermux-root"\n' "$base"
        printf 'X11="%stermux-x11"\n' "$base"
        printf 'WEIGHT="1"\n'
    } > "$file"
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
if [ -n "$KEEP_HOST" ]; then
    ensure_mirror_file "$KEEP_HOST" "$KEEP_URL" || true
fi
if [ -z "$KEEP_HOST" ] || [ ! -f "$MIRROR_DIR/$KEEP_HOST" ]; then
    KEEP_HOST="mirrors.tuna.tsinghua.edu.cn"
fi

apply_mirror_file "$MIRROR_DIR/$KEEP_HOST"

# ---------------------------------------------------------------------------
# 4. 测速选源脚本 (12 个国内镜像源，按真实下载速度评分)
# ---------------------------------------------------------------------------
cat > "$PREFIX/bin/termux-cn-speedtest" <<'SPEEDTEST'
#!@TERMUX_PREFIX@/bin/bash
# 实测 12 个国内镜像源下载速度（真实下载 Packages.gz），自动启用最快的一个
PREFIX="@TERMUX_PREFIX@"
APT_DIR="$PREFIX/etc/apt"
LIST_DIR="$APT_DIR/sources.list.d"
MIRROR_DIR="$PREFIX/etc/termux/mirrors/chinese_mainland"
TMPFILE="$APT_DIR/.cn_speedtest_results"
TERMUX_CACHE_DIR="$(dirname "$(dirname "$PREFIX")")/cache"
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
腾讯云|mirrors.cloud.tencent.com|https://mirrors.cloud.tencent.com/termux/apt/termux-main
华中科技大学|mirrors.hust.edu.cn|https://mirrors.hust.edu.cn/termux/apt/termux-main
南方科技大学|mirrors.sustech.edu.cn|https://mirrors.sustech.edu.cn/termux/apt/termux-main
哈尔滨工业大学|mirrors.hit.edu.cn|https://mirrors.hit.edu.cn/termux/apt/termux-main
山东大学|mirrors.sdu.edu.cn|https://mirrors.sdu.edu.cn/termux/apt/termux-main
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

echo "正在实测 12 个国内镜像源下载速度（真实下载索引文件，不是 ping 延迟）..."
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
#!@TERMUX_PREFIX@/bin/bash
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
#!@TERMUX_PREFIX@/bin/bash
# 一键修复常见软件包/依赖错位：
#   1. 中断或未配置完的 dpkg 包
#   2. ffmpeg 动态库符号缺失（libc++ / libglslang 版本错位）
#   3. OpenSSL / OpenSSH 动态库错位（libcrypto.so.3 / libcrypto.so.4 等缺失）
#   4. SSH 主机密钥未生成
set -u
PREFIX="@TERMUX_PREFIX@"

pkg_busy() {
    for c in /proc/[0-9]*/comm; do
        [ -r "$c" ] || continue
        case "$(cat "$c" 2>/dev/null)" in
            apt|apt-get|dpkg|pkg) return 0 ;;
        esac
    done
    return 1
}

link_broken() {
    case "$1" in
        *"CANNOT LINK EXECUTABLE"*) return 0 ;;
        *"library \""*"not found"*) return 0 ;;
    esac
    return 1
}

installed() {
    dpkg -s "$1" 2>/dev/null | grep -q '^Status: install ok installed'
}

# 用户正在装包时先等它结束，避免抢 apt/dpkg 锁（最多等 30 秒）
waited=0
while pkg_busy && [ "$waited" -lt 30 ]; do
    [ "$waited" = "0" ] && echo "检测到 apt/dpkg 正在运行，等待其结束后再修复..."
    sleep 2
    waited=$((waited + 2))
done

echo "==> 1/5 恢复中断的软件包配置"
dpkg --configure -a >/dev/null 2>&1 || true
apt --fix-broken install -y >/dev/null 2>&1 || true

echo "==> 2/5 刷新软件源索引"
pkg update -y || { echo "✗ pkg update 失败，请检查网络后重试"; exit 1; }

echo "==> 3/5 升级全部已安装软件包（同步 libc++、openssl 等依赖）"
pkg upgrade -y || echo "部分软件包升级有提示，继续执行针对性修复"

echo "==> 4/5 重装链接异常的软件包"
need_warn=0

# OpenSSL / OpenSSH：ssh、ssh-keygen、openssl 出现 "CANNOT LINK EXECUTABLE" 说明库版本错位
openssl_bad=0
for b in ssh ssh-keygen; do
    [ -x "$PREFIX/bin/$b" ] || continue
    OUT=$("$PREFIX/bin/$b" -V 2>&1)
    if link_broken "$OUT"; then openssl_bad=1; fi
done
if [ -x "$PREFIX/bin/openssl" ]; then
    OUT=$("$PREFIX/bin/openssl" version 2>&1)
    if link_broken "$OUT"; then openssl_bad=1; fi
fi
if [ "$openssl_bad" = "1" ]; then
    echo "· 检测到 OpenSSL / OpenSSH 动态库缺失，重装 openssl 与 openssh"
    apt install --reinstall -y openssl openssh || pkg install -y openssl openssh || true
elif installed openssh; then
    # 已正常安装：顺手补齐/同步 openssl 依赖，避免下次装其他包时再错位
    pkg install -y openssl openssh >/dev/null 2>&1 || true
fi
if [ "$openssl_bad" = "1" ] && [ -x "$PREFIX/bin/ssh" ] && link_broken "$("$PREFIX/bin/ssh" -V 2>&1)"; then
    echo "· 重装后 ssh 仍无法启动，可能是当前镜像源包版本不同步，请先运行 termux-cn-speedtest 换源"
    need_warn=1
fi

# ffmpeg：只在已安装且确实无法运行时重装，不替用户额外装包
if installed ffmpeg; then
    if [ ! -x "$PREFIX/bin/ffmpeg" ] || ! "$PREFIX/bin/ffmpeg" -version >/dev/null 2>&1; then
        echo "· 检测到 ffmpeg 无法运行，重装 ffmpeg"
        pkg install -y ffmpeg || echo "  注意：ffmpeg 重装失败，请把报错内容反馈出来"
    fi
fi

echo "==> 5/5 校验 SSH 主机密钥"
if installed openssh && [ -x "$PREFIX/bin/ssh-keygen" ] \
    && ! link_broken "$("$PREFIX/bin/ssh-keygen" -V 2>&1)"; then
    if [ ! -f "$PREFIX/etc/ssh/ssh_host_ed25519_key" ] || [ ! -f "$PREFIX/etc/ssh/ssh_host_rsa_key" ]; then
        echo "· 生成 SSH 主机密钥"
        ssh-keygen -A || echo "  主机密钥生成失败，请把上面的报错反馈出来"
    fi
fi

echo ""
if [ -x "$PREFIX/bin/ssh" ] && "$PREFIX/bin/ssh" -V >/dev/null 2>&1; then
    echo "✓ OpenSSH 可用：$("$PREFIX/bin/ssh" -V 2>&1 | head -n 1)"
fi
if installed ffmpeg && [ -x "$PREFIX/bin/ffmpeg" ] && "$PREFIX/bin/ffmpeg" -version >/dev/null 2>&1; then
    echo "✓ ffmpeg 可用：$("$PREFIX/bin/ffmpeg" -version 2>/dev/null | head -n 1)"
fi
[ "$need_warn" = "1" ] && echo "✗ 仍存在动态库问题，请换源后重跑本命令"
echo "✓ 修复流程结束"
REPAIRCMD

chmod 700 "$PREFIX/bin/termux-cn-speedtest"
chmod 700 "$PREFIX/bin/termux-cn-source"
chmod 700 "$PREFIX/bin/termux-cn-repair"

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
# 7. 自动自检并修复软件包（后台执行，不抢启动资源；初始化后与每次 App 启动都会运行）
#    - dpkg 有未配置完的包
#    - ffmpeg 已安装但无法运行（动态库符号缺失）
#    - OpenSSL / OpenSSH 动态库缺失（libcrypto.so.3 / libcrypto.so.4 等）
#    - OpenSSH 已装但缺主机密钥
#    - libc++ / ffmpeg / openssl / openssh 等关键依赖可升级（版本错位的高发原因）
# ---------------------------------------------------------------------------
cat > "$PREFIX/bin/termux-cn-autocheck" <<'AUTOCHECK'
#!@TERMUX_PREFIX@/bin/bash
# 自动巡检：10 秒后开始，不抢启动资源；同一时间只允许一个巡检进程
PREFIX="@TERMUX_PREFIX@"
CN_DIR="$PREFIX/etc/termux-cn"
LOCK="$CN_DIR/.autocheck.lock"
mkdir -p "$CN_DIR"

now=$(date +%s)
if ! mkdir "$LOCK" 2>/dev/null; then
    OLD=$(cat "$LOCK/ts" 2>/dev/null)
    case "$OLD" in ''|*[!0-9]*) OLD=0 ;; esac
    if [ $((now - OLD)) -gt 600 ]; then
        rm -f "$LOCK/ts" 2>/dev/null
        rmdir "$LOCK" 2>/dev/null
        mkdir "$LOCK" 2>/dev/null || exit 0
    else
        exit 0
    fi
fi
printf '%s\n' "$now" > "$LOCK/ts" 2>/dev/null
trap 'rm -f "$LOCK/ts" 2>/dev/null; rmdir "$LOCK" 2>/dev/null' EXIT

sleep 10

pkg_busy() {
    for c in /proc/[0-9]*/comm; do
        [ -r "$c" ] || continue
        case "$(cat "$c" 2>/dev/null)" in
            apt|apt-get|dpkg|pkg) return 0 ;;
        esac
    done
    return 1
}

link_broken() {
    case "$1" in
        *"CANNOT LINK EXECUTABLE"*) return 0 ;;
        *"library \""*"not found"*) return 0 ;;
    esac
    return 1
}

installed() {
    dpkg -s "$1" 2>/dev/null | grep -q '^Status: install ok installed'
}

needs_repair=0

# 1. dpkg 有未配置完或半装的包
if dpkg --audit 2>/dev/null | grep -q .; then
    needs_repair=1
fi

# 2. ffmpeg 已安装却无法启动（动态库符号错位）
if [ -x "$PREFIX/bin/ffmpeg" ] && ! "$PREFIX/bin/ffmpeg" -version >/dev/null 2>&1; then
    needs_repair=1
fi

# 3. OpenSSL / OpenSSH 动态库缺失（libcrypto.so.3 / libcrypto.so.4 等）
for b in ssh ssh-keygen; do
    if [ -x "$PREFIX/bin/$b" ] && link_broken "$("$PREFIX/bin/$b" -V 2>&1)"; then
        needs_repair=1
    fi
done
if [ -x "$PREFIX/bin/openssl" ] && link_broken "$("$PREFIX/bin/openssl" version 2>&1)"; then
    needs_repair=1
fi

# 4. OpenSSH 已装但缺主机密钥
if installed openssh && [ -x "$PREFIX/bin/ssh-keygen" ] \
    && ! link_broken "$("$PREFIX/bin/ssh-keygen" -V 2>&1)" \
    && [ ! -f "$PREFIX/etc/ssh/ssh_host_ed25519_key" ]; then
    needs_repair=1
fi

# 5. 关键依赖有可升级版本（版本错位的高发原因；本地索引有缓存时才会命中）
if apt list --upgradable 2>/dev/null | grep -qE '^(libc\+\+|libc\+\+abi|ffmpeg|openssl|openssh)/'; then
    needs_repair=1
fi

if [ "$needs_repair" = "1" ]; then
    # 用户正在装包时不抢锁，等下一次启动再检查
    if pkg_busy; then
        exit 0
    fi
    if [ -x "$PREFIX/bin/termux-cn-repair" ]; then
        LOG="$CN_DIR/auto_repair.log"
        echo "[$(date '+%F %T')] 检测到软件包异常，自动运行 termux-cn-repair" >> "$LOG"
        "$PREFIX/bin/termux-cn-repair" >> "$LOG" 2>&1
    fi
fi
AUTOCHECK
chmod 700 "$PREFIX/bin/termux-cn-autocheck"
( nohup "$PREFIX/bin/termux-cn-autocheck" >/dev/null 2>&1 & )

# ---------------------------------------------------------------------------
# 8. 标记完成
# ---------------------------------------------------------------------------
echo "done" > "$MARKER"

# 旧版标记无需保留
rm -f "$PREFIX/etc/.cn_setup_done_v4" "$PREFIX/etc/.cn_setup_done_v5" \
    "$PREFIX/etc/.cn_setup_done_v6" "$PREFIX/etc/.cn_setup_done_v7" \
    "$PREFIX/etc/.cn_setup_done_v8" "$PREFIX/etc/.cn_setup_done_v9" \
    "$PREFIX/etc/.cn_setup_done_v10" 2>/dev/null
