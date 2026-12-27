#!/bin/sh
# Builds the debug APK and copies it to out/. Usage: ./build.sh [--install] [--test]
set -eu
cd "$(dirname "$0")"
[ -z "${JAVA_HOME:-}" ] && [ -d /c/workenv/jdk ] && JAVA_HOME=c:/workenv/jdk
[ -n "${JAVA_HOME:-}" ] || { echo "Set JAVA_HOME to a JDK 17-23." >&2; exit 1; }
export JAVA_HOME
if [ ! -f local.properties ] && [ -z "${ANDROID_HOME:-}" ] && [ -d /c/workenv/AndroidStudio ]; then
    echo "sdk.dir=C:/workenv/AndroidStudio" > local.properties
fi
TASKS=assembleDebug
INSTALL=no
for arg in "$@"; do
    case "$arg" in
        --test) TASKS="testDebugUnitTest assembleDebug" ;;
        --install) INSTALL=yes ;;
        *) echo "Unknown argument: $arg" >&2; exit 2 ;;
    esac
done
sh ./gradlew $TASKS
mkdir -p out
cp app/build/outputs/apk/debug/app-debug.apk out/purity-seal-printer-debug.apk
echo "APK: out/purity-seal-printer-debug.apk"
if [ "$INSTALL" = yes ]; then
    ADB=adb
    [ -x /c/workenv/platform-tools/adb.exe ] && ADB=/c/workenv/platform-tools/adb.exe
    "$ADB" install -r out/purity-seal-printer-debug.apk
fi
