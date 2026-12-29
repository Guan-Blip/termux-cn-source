# Termux 中文版 - 欢迎页 / 提示符 / 命令计时
# 由“设置 -> 外观 -> 终端显示”切换风格；原生模式下不会引用本文件
case "$-" in
    *i*) ;;
    *) return 0 2>/dev/null || exit 0 ;;
esac

_CN_PREFIX="@TERMUX_PREFIX@"
_CN_HOME="${HOME:-@TERMUX_HOME@}"

# 读取显示模式: classic（中文版，默认）/ optimized（优化版）/ native（会话中切回原生）
_cn_mode_read() {
    _CN_MODE="classic"
    if [ -r "$_CN_PREFIX/etc/termux-cn/display_mode" ]; then
        IFS= read -r _CN_MODE < "$_CN_PREFIX/etc/termux-cn/display_mode" 2>/dev/null
        _CN_MODE="${_CN_MODE%%[[:space:]]*}"
    fi
    case "$_CN_MODE" in
        optimized|classic|native) ;;
        *) _CN_MODE="classic" ;;
    esac
}

# 读取命令计时模式: all（每条）/ slow（仅 ≥1 秒）/ off（关闭）
_cn_timer_read() {
    _CN_TIMER="all"
    if [ -r "$_CN_PREFIX/etc/termux-cn/cmd_timer" ]; then
        IFS= read -r _CN_TIMER < "$_CN_PREFIX/etc/termux-cn/cmd_timer" 2>/dev/null
        _CN_TIMER="${_CN_TIMER%%[[:space:]]*}"
    fi
    case "$_CN_TIMER" in
        all|slow|off) ;;
        *) _CN_TIMER="all" ;;
    esac
}

# ---------------------------------------------------------------------------
# 欢迎页绘制辅助
# ---------------------------------------------------------------------------
_cn_clock() {
    _CN_H=$(printf '%(%H)T' -1 2>/dev/null)
    _CN_WDU=$(printf '%(%u)T' -1 2>/dev/null)
    _CN_H="${_CN_H#0}"
    [ -z "$_CN_H" ] && _CN_H=12
    _CN_H=$((10#$_CN_H))
}

_cn_greeting() {
    _cn_clock
    if [ "$_CN_H" -ge 5 ] && [ "$_CN_H" -lt 11 ]; then
        _CN_GREET="早上好"; _CN_GREET_SUB="新的一天，从这里开始"
    elif [ "$_CN_H" -ge 11 ] && [ "$_CN_H" -lt 13 ]; then
        _CN_GREET="中午好"; _CN_GREET_SUB="忙里偷闲，喝口水吧"
    elif [ "$_CN_H" -ge 13 ] && [ "$_CN_H" -lt 18 ]; then
        _CN_GREET="下午好"; _CN_GREET_SUB="今天也辛苦了"
    elif [ "$_CN_H" -ge 18 ] && [ "$_CN_H" -lt 23 ]; then
        _CN_GREET="晚上好"; _CN_GREET_SUB="今天也辛苦了"
    else
        _CN_GREET="夜深了"; _CN_GREET_SUB="注意休息，别太晚啦"
    fi
}

_cn_weekday() {
    case "${_CN_WDU:-1}" in
        1) _CN_WD="周一" ;;
        2) _CN_WD="周二" ;;
        3) _CN_WD="周三" ;;
        4) _CN_WD="周四" ;;
        5) _CN_WD="周五" ;;
        6) _CN_WD="周六" ;;
        *) _CN_WD="周日" ;;
    esac
}

_cn_source_name() {
    _CN_SRC="清华"
    local _u=""
    if [ -r "$_CN_PREFIX/etc/apt/sources.list.d/main.sources" ]; then
        _u=$(grep -m1 -E '^[[:space:]]*URIs:' "$_CN_PREFIX/etc/apt/sources.list.d/main.sources" 2>/dev/null \
            | sed -E 's|^[[:space:]]*URIs:[[:space:]]*||' | awk '{print $1}')
    elif [ -r "$_CN_PREFIX/etc/apt/sources.list" ]; then
        _u=$(grep -m1 -E '^[[:space:]]*deb[[:space:]]' "$_CN_PREFIX/etc/apt/sources.list" 2>/dev/null | awk '{print $2}')
    fi
    case "$_u" in
        *tuna.tsinghua*) _CN_SRC="清华" ;;
        *ustc.edu.cn*) _CN_SRC="中科大" ;;
        *bfsu.edu.cn*) _CN_SRC="北外" ;;
        *sjtu.edu.cn*) _CN_SRC="上交" ;;
        *nju.edu.cn*) _CN_SRC="南大" ;;
        *pku.edu.cn*) _CN_SRC="北大" ;;
        *zju.edu.cn*) _CN_SRC="浙大" ;;
        *cloud.tencent.com*) _CN_SRC="腾讯云" ;;
        *hust.edu.cn*) _CN_SRC="华中科大" ;;
        *sustech.edu.cn*) _CN_SRC="南科大" ;;
        *hit.edu.cn*) _CN_SRC="哈工大" ;;
        *sdu.edu.cn*) _CN_SRC="山大" ;;
    esac
}

_cn_home_disp() {
    _CN_HD="$PWD"
    if [ "$_CN_HD" = "$_CN_HOME" ]; then
        _CN_HD="~"
    elif [ "${_CN_HD#"$_CN_HOME"/}" != "$_CN_HD" ]; then
        _CN_HD="~/${_CN_HD#"$_CN_HOME"/}"
    fi
}

# 读取启动欢迎开关: dashboard（开启，默认）/ off（关闭）
_cn_welcome_read() {
    _CN_WELCOME="dashboard"
    if [ -r "$_CN_PREFIX/etc/termux-cn/welcome_style" ]; then
        IFS= read -r _CN_WELCOME < "$_CN_PREFIX/etc/termux-cn/welcome_style" 2>/dev/null
        _CN_WELCOME="${_CN_WELCOME%%[[:space:]]*}"
    fi
    [ "$_CN_WELCOME" = "off" ] || _CN_WELCOME="dashboard"
}

# 窄屏安全分隔线：16 个 ━ = 32 列，竖屏手机一般不折行
_cn_line_dash() {
    printf '  '
    for _c in 99 117 135 153 171 189 213 207 201 195 189 177 165 153 141 129; do
        printf '\033[38;5;%sm━\033[0m' "$_c"
    done
    printf '\n'
}

# ---------------------------------------------------------------------------
# 启动欢迎：状态信息 + 常用命令速查
# ---------------------------------------------------------------------------
_cn_welcome_dashboard_classic() {
    _cn_greeting
    _cn_source_name
    printf '\n'
    _cn_line_dash
    printf '   \033[1;38;5;213mTERMUX\033[0m \033[38;5;250m中文版\033[0m\n'
    printf '   \033[38;5;245m%s · 源\033[0m \033[38;5;215m%s\033[0m\033[38;5;244m · 12 源\033[0m\n' "$_CN_GREET" "$_CN_SRC"
    printf '\n'
    printf '   \033[38;5;215mpkg install <pkg>\033[0m \033[38;5;245m安装\033[0m\n'
    printf '   \033[38;5;215mtermux-cn-speedtest\033[0m \033[38;5;245m测速选源\033[0m\n'
    _cn_line_dash
    printf '\n'
}

_cn_welcome_dashboard_opt() {
    _cn_greeting
    _cn_weekday
    _cn_source_name
    _cn_home_disp
    local _date _time
    _date=$(printf '%(%m月%d日)T' -1 2>/dev/null)
    _time=$(printf '%(%H:%M)T' -1 2>/dev/null)
    printf '\n'
    _cn_line_dash
    printf '   \033[1;38;5;213mTERMUX\033[0m \033[38;5;141m✦ 优化版\033[0m\n'
    printf '   \033[38;5;250m%s\033[0m\033[38;5;245m · %s %s %s\033[0m\n' "$_CN_GREET" "$_date" "$_CN_WD" "$_time"
    printf '   \033[38;5;141m▸\033[0m \033[38;5;245m源\033[0m \033[38;5;215m%s\033[0m  \033[38;5;141m▸\033[0m \033[38;5;245m目录\033[0m \033[38;5;117m%s\033[0m\n' "$_CN_SRC" "$_CN_HD"
    printf '\n'
    printf '   \033[38;5;250mpkg install <pkg>\033[0m \033[38;5;245m安装\033[0m\n'
    printf '   \033[38;5;250mtermux-cn-speedtest\033[0m \033[38;5;245m测速选源\033[0m\n'
    _cn_line_dash
    printf '\n'
}

# 统一入口：启动欢迎 / 设置切换后即时预览均调用此函数
_cn_print_welcome() {
    _cn_mode_read
    [ "$_CN_MODE" = "native" ] && return 0
    _cn_welcome_read
    [ "$_CN_WELCOME" = "off" ] && return 0
    if [ "$_CN_MODE" = "optimized" ]; then
        _cn_welcome_dashboard_opt
    else
        _cn_welcome_dashboard_classic
    fi
}

# ---------------------------------------------------------------------------
# 命令计时：DEBUG trap 记录开始时刻，precmd 计算上一条命令耗时
# ---------------------------------------------------------------------------
_CN_ARMED=1
_CN_SEEN=0
_CN_TRAP=0
_CN_T0=""
_CN_LAST_MS=-1
_CN_DUR=""
_CN_RC=0

_cn_trap_debug() {
    case "$BASH_COMMAND" in
        _cn_*|_CN_*|PROMPT_COMMAND=*) return ;;
    esac
    if [ "${_CN_ARMED:-0}" = "1" ]; then
        _CN_ARMED=0
        _CN_T0="${EPOCHREALTIME:-}"
    fi
}

_cn_fmt_ms() {
    local _ms="$1"
    if [ "$_ms" -lt 10 ]; then
        _CN_DUR="<10ms"
    elif [ "$_ms" -lt 1000 ]; then
        _CN_DUR="${_ms}ms"
    elif [ "$_ms" -lt 60000 ]; then
        _CN_DUR="$((_ms / 1000)).$(((_ms % 1000) / 100))s"
    else
        _CN_DUR="$((_ms / 60000))m$(((_ms % 60000) / 1000))s"
    fi
}

_cn_calc_pwd() {
    _CN_P="$PWD"
    if [ "$_CN_P" = "$_CN_HOME" ]; then
        _CN_P="~"
    elif [ "${_CN_P#"$_CN_HOME"/}" != "$_CN_P" ]; then
        _CN_P="~/${_CN_P#"$_CN_HOME"/}"
    fi
    if [ "${#_CN_P}" -gt 28 ]; then
        local _last="${_CN_P##*/}" _rest="${_CN_P%/*}" _mid="${_rest##*/}"
        case "$_CN_P" in
            \~/*) _CN_P="~/…/${_mid}/${_last}" ;;
            /*)   _CN_P="/…/${_mid}/${_last}" ;;
            *)    _CN_P="…/${_mid}/${_last}" ;;
        esac
    fi
    _CN_BR=""
    if [ -r .git/HEAD ]; then
        local _h=""
        IFS= read -r _h < .git/HEAD 2>/dev/null
        case "$_h" in
            ref:*) _CN_BR="${_h#ref: refs/heads/}" ;;
            *) _CN_BR="${_h:0:7}" ;;
        esac
        _CN_BR="${_CN_BR%%[[:space:]]*}"
    fi
}

_cn_prompt_apply() {
    _cn_calc_pwd
    if [ "$_CN_MODE" = "classic" ]; then
        if [ -n "$_CN_DUR" ]; then
            printf '  \033[38;5;244m用时 %s\033[0m\n' "$_CN_DUR"
        fi
        if [ -n "$_CN_BR" ]; then
            PS1="\[\e[38;5;250m\]${_CN_P}\[\e[0m\] \[\e[38;5;79m\]${_CN_BR}\[\e[0m\] \[\e[38;5;141m\]❯\[\e[0m\] "
        else
            PS1="\[\e[38;5;250m\]${_CN_P}\[\e[0m\] \[\e[38;5;141m\]❯\[\e[0m\] "
        fi
        return 0
    fi

    # 优化版：双行提示符（路径/分支/失败标记/耗时 + 第二行输入箭头）
    local _ps
    _ps="  \[\e[38;5;141m\]╭─\[\e[0m\] \[\e[38;5;117m\]${_CN_P}\[\e[0m\]"
    if [ -n "$_CN_BR" ]; then
        _ps="${_ps}  \[\e[38;5;213m\]${_CN_BR}\[\e[0m\]"
    fi
    if [ "$_CN_RC" != "0" ]; then
        _ps="${_ps}  \[\e[38;5;203m\]✗${_CN_RC}\[\e[0m\]"
    fi
    if [ -n "$_CN_DUR" ]; then
        _ps="${_ps}  \[\e[38;5;244m\]用时 ${_CN_DUR}\[\e[0m\]"
    fi
    PS1="${_ps}\n  \[\e[38;5;141m\]╰─\[\e[0m\]\[\e[1;38;5;213m\]❯\[\e[0m\] "
}

_cn_precmd() {
    local _rc=$?
    _CN_ARMED=0
    _CN_LAST_MS=-1
    _CN_DUR=""
    _CN_RC=0

    local _now="${EPOCHREALTIME:-}"
    if [ -n "${_CN_T0:-}" ] && [ -n "$_now" ]; then
        local _a="${_CN_T0/./}" _b="${_now/./}"
        while [ "${#_a}" -lt "${#_b}" ]; do _a="${_a}0"; done
        while [ "${#_b}" -lt "${#_a}" ]; do _b="${_b}0"; done
        local _us=$((10#$_b - 10#$_a))
        if [ "$_us" -ge 0 ]; then
            _CN_LAST_MS=$((_us / 1000))
        fi
    fi
    _CN_T0=""

    _cn_mode_read
    if [ "$_CN_SEEN" = "1" ]; then
        _CN_RC=$_rc
        _cn_timer_read
        if [ "$_CN_LAST_MS" -ge 0 ]; then
            if [ "$_CN_TIMER" = "all" ]; then
                _cn_fmt_ms "$_CN_LAST_MS"
            elif [ "$_CN_TIMER" = "slow" ] && [ "$_CN_LAST_MS" -ge 1000 ]; then
                _cn_fmt_ms "$_CN_LAST_MS"
            fi
        fi
    fi

    if [ "$_CN_MODE" = "native" ]; then
        # 当前会话中切换到了原生模式：恢复默认提示符并停用计时
        if [ -n "${_CN_ORIG_PS1:-}" ]; then
            PS1="$_CN_ORIG_PS1"
        else
            PS1='\u@\h:\w \$ '
        fi
        trap - DEBUG
        _CN_TRAP=0
        _CN_ARMED=0
        _CN_SEEN=1
        return 0
    fi

    if [ "$_CN_TRAP" != "1" ]; then
        trap '_cn_trap_debug' DEBUG
        _CN_TRAP=1
    fi
    _cn_prompt_apply
    _CN_SEEN=1
    _CN_ARMED=1
}

# ---------------------------------------------------------------------------
# 启动：接管提示符并打印启动欢迎（仅一次）
# 设置里切换欢迎风格后，可随时执行 termux-cn-welcome 即时预览
# ---------------------------------------------------------------------------
termux-cn-welcome() { _cn_print_welcome; }

_cn_mode_read

if [ -z "${_CN_PROMPT_READY:-}" ]; then
    _CN_PROMPT_READY=1
    _CN_ORIG_PS1="${PS1:-}"
    trap '_cn_trap_debug' DEBUG
    _CN_TRAP=1
    case ";${PROMPT_COMMAND:-};" in
        *";_cn_precmd;"*) ;;
        *) PROMPT_COMMAND="_cn_precmd${PROMPT_COMMAND:+;$PROMPT_COMMAND}" ;;
    esac
    _cn_print_welcome
fi
_cn_precmd
