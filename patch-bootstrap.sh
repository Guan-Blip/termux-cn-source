#!/usr/bin/env bash
# 将 Termux 官方 bootstrap 中硬编码的包名 "com.termux" 等长替换为 "com.violet"，
# 以便本分支（applicationId 为 com.violet）的 APK 能正确运行。
#
# 用法：
#   1. 从官方 Termux 0.118 源码或发行包中取得 app/src/main/cpp/bootstrap-*.zip
#      （官方仓库的 .gitignore 排除了 *.zip，因此本仓库默认不含这些文件）
#   2. 把 bootstrap-aarch64.zip 等 4 个文件放到 app/src/main/cpp/
#   3. 在仓库根目录执行：bash patch-bootstrap.sh
#
# 说明：com.termux 与 com.violet 都是 10 个字符，采用等长字节替换，
# 不会破坏二进制中的偏移与长度字段；zip 条目的权限位与压缩方式保持不变。

set -euo pipefail

DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/app/src/main/cpp"

if ! command -v python3 >/dev/null 2>&1; then
    echo "需要 python3 才能处理 zip 文件，请先安装 python3。" >&2
    exit 1
fi

if ! ls "$DIR"/bootstrap-*.zip >/dev/null 2>&1; then
    echo "未找到 $DIR/bootstrap-*.zip，请先放入官方 bootstrap 压缩包。" >&2
    exit 1
fi

python3 - "$DIR" <<'PY'
import os, sys, zipfile

base = sys.argv[1]
OLD = b"com.termux"
NEW = b"com.violet"

for abi in ["aarch64", "arm", "x86_64", "i686"]:
    src = os.path.join(base, "bootstrap-%s.zip" % abi)
    if not os.path.exists(src):
        print("%s: 不存在，跳过" % abi)
        continue
    tmp = src + ".new"
    changed = total = 0
    with zipfile.ZipFile(src) as zin, zipfile.ZipFile(tmp, "w") as zout:
        for info in zin.infolist():
            data = zin.read(info.filename) if not info.is_dir() else b""
            if data and OLD in data:
                n = data.count(OLD)
                total += n
                changed += 1
                data = data.replace(OLD, NEW)
            zi = zipfile.ZipInfo(info.filename, date_time=info.date_time)
            zi.external_attr = info.external_attr
            zi.internal_attr = info.internal_attr
            zi.create_system = info.create_system
            zi.compress_type = info.compress_type
            zout.writestr(zi, data)
    os.replace(tmp, src)
    print("%s: 修改 %d 个条目，共替换 %d 处" % (abi, changed, total))
PY

echo "完成：bootstrap 内的包名路径已替换为 com.violet。"
