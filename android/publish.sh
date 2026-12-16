#!/usr/bin/env bash
# 发布安卓测试版：自动升版本号 → 构建 APK → 放到网站 public/apk → 提交并推送
# 用法: ./publish.sh "更新说明"
set -e
cd "$(dirname "$0")"
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-arm64
export ANDROID_HOME=/opt/android-sdk
export ANDROID_SDK_ROOT=/opt/android-sdk
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/build-tools/36.0.0:$JAVA_HOME/bin:$PATH"
NOTES="${1:-}"

python3 - <<'PY'
import re, io
p = 'app/build.gradle'
s = io.open(p, encoding='utf-8').read()
code = int(re.search(r'versionCode\s+(\d+)', s).group(1)) + 1
s = re.sub(r'versionCode\s+\d+', 'versionCode %d' % code, s)
m = re.search(r"versionName\s+'(\d+)\.(\d+)\.(\d+)'", s)
name = '%s.%s.%d' % (m.group(1), m.group(2), int(m.group(3)) + 1)
s = re.sub(r"versionName\s+'[^']+'", "versionName '%s'" % name, s)
io.open(p, 'w', encoding='utf-8').write(s)
print('bump ->', code, name)
PY

gradle --no-daemon assembleRelease

mkdir -p ../public/apk
cp app/build/outputs/apk/release/app-release.apk ../public/apk/suishouhk.apk
mkdir -p /sdcard/Download/DSH-Go && cp app/build/outputs/apk/release/app-release.apk /sdcard/Download/DSH-Go/suishouhk.apk && cp app/build/outputs/apk/release/app-release.apk /sdcard/Download/DSH-Go/suishouhk-debug.apk

python3 - "$NOTES" <<'PY'
import json, sys, re, io, datetime
notes = sys.argv[1] if len(sys.argv) > 1 else ''
s = io.open('app/build.gradle', encoding='utf-8').read()
code = int(re.search(r'versionCode\s+(\d+)', s).group(1))
name = re.search(r"versionName\s+'([^']+)'", s).group(1)
data = {
    'versionCode': code,
    'versionName': name,
    'notes': notes,
    'url': 'https://hongkongwork.duckdns.org/apk/suishouhk.apk',
    'publishedAt': datetime.datetime.now().isoformat(timespec='seconds'),
}
io.open('../public/apk/latest.json', 'w', encoding='utf-8').write(json.dumps(data, ensure_ascii=False, indent=2))
print('published', name, code)
PY

cd ..
git add android public/apk
git commit -m "chore(app): 发布 v$(grep -oP "versionName '\K[^']+" android/app/build.gradle)"
git push origin master
