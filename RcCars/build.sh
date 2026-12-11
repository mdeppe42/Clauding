#!/usr/bin/env bash
# Baut RC Flitzer ohne Gradle direkt mit den Android-Build-Tools (aapt2, dx/d8, zipalign, apksigner).
#
#   ./build.sh          -> apk/RcFlitzer.apk
#   ./build.sh test     -> Strecken-Check + KI-Simulation auf dem Desktop (nur JDK nötig)
#   ./build.sh shots    -> Screenshots nach build/shots (OpenGL über LWJGL, headless mit xvfb-run)
#   ./build.sh bench    -> Leistungstest auf dem Desktop nach build/bench
#   ./build.sh play     -> Spiel im Desktop-Fenster (OpenGL, braucht einen Bildschirm)
#   ./build.sh nettest  -> Mehrspieler-Test: Relay und zwei Spiele fahren im selben Prozess gegeneinander
#   ./build.sh nettest host:port -> dasselbe über einen laufenden Server (z. B. den Docker-Container)
#   ./build.sh server   -> Mehrspieler-Server (Relay) ohne Docker starten, Port 47800 oder ./build.sh server <port>
#
# Werkzeuge werden gesucht in $ANDROID_HOME/build-tools/<neueste> oder /usr/lib/android-sdk
# (Debian/Ubuntu: apt install android-sdk android-sdk-platform-23).
set -euo pipefail
cd "$(dirname "$0")"
ROOT=$(pwd)
OUT=build/android

die() { echo "FEHLER: $*" >&2; exit 1; }

desktop_compile() {
    rm -rf build/desk && mkdir -p build/desk
    javac -encoding UTF-8 -Xlint:-options -d build/desk \
        $(find app/src/main/java/de/rccars/flitzer/core desktop/src -name '*.java')
}

# OpenGL tools on the desktop: LWJGL (fetched once from Maven Central) on Mesa, under xvfb-run
LWJGL_V=3.3.4
lwjgl_fetch() {
    mkdir -p build/lwjgl
    for a in lwjgl lwjgl-glfw lwjgl-opengles; do
        for c in "" "-natives-linux"; do
            f=build/lwjgl/$a-$LWJGL_V$c.jar
            [ -f "$f" ] || curl -sSfL -o "$f" "https://repo1.maven.org/maven2/org/lwjgl/$a/$LWJGL_V/$a-$LWJGL_V$c.jar" \
                || die "LWJGL konnte nicht geladen werden"
        done
    done
    LWJGL_CP=$(ls build/lwjgl/*.jar | tr '\n' ':')
}

desktop_gl_compile() {
    lwjgl_fetch
    rm -rf build/deskgl && mkdir -p build/deskgl
    javac -encoding UTF-8 -Xlint:-options -nowarn -cp "$LWJGL_CP" -d build/deskgl \
        $(find app/src/main/java/de/rccars/flitzer/core desktop/src desktop/gl -name '*.java')
}

gl_run() {
    XDG_RUNTIME_DIR=${XDG_RUNTIME_DIR:-/tmp} xvfb-run -a -s "-screen 0 640x480x24" \
        java -Dgl=1 -Djava.awt.headless=true -cp "build/deskgl:$LWJGL_CP" "$@"
}

case "${1:-apk}" in
    test)
        desktop_compile
        java -cp build/desk de.rccars.flitzer.desktop.TrackCheck build/preview
        java -cp build/desk de.rccars.flitzer.desktop.SimTest
        exit 0 ;;
    shots|glshots)
        desktop_gl_compile
        gl_run de.rccars.flitzer.desktop.Screens build/shots "${2:-2400}" "${3:-1080}" all
        gl_run de.rccars.flitzer.core.NetShots build/shots "${2:-2400}" "${3:-1080}"
        exit 0 ;;
    bench)
        desktop_gl_compile
        gl_run de.rccars.flitzer.desktop.BenchRun build/bench "${2:-1280}" "${3:-576}"
        exit 0 ;;
    play)
        desktop_gl_compile
        shift
        java -cp "build/deskgl:$LWJGL_CP" de.rccars.flitzer.desktopgl.GlWindow "$@"
        exit 0 ;;
    nettest)
        desktop_compile
        shift
        java -Dstdout.encoding=UTF-8 -cp build/desk de.rccars.flitzer.core.NetTest "$@"
        exit 0 ;;
    server)
        rm -rf build/server && mkdir -p build/server
        javac -encoding UTF-8 -Xlint:-options -d build/server app/src/main/java/de/rccars/flitzer/core/net/*.java
        shift
        exec java -Dstdout.encoding=UTF-8 -cp build/server de.rccars.flitzer.core.net.RelayMain "$@" ;;
    icons)
        desktop_compile
        java -Djava.awt.headless=true -cp build/desk de.rccars.flitzer.desktop.IconGen app/src/main/res build/icon512.png
        exit 0 ;;
    apk) ;;
    *) die "unbekannter Befehl: $1 (apk | test | nettest | server | shots | bench | play | icons)" ;;
esac

# ---------------------------------------------------------------- tools
SDK_DIR=""
for d in "${ANDROID_HOME:-}" "${ANDROID_SDK_ROOT:-}" "$HOME/Android/Sdk" /usr/lib/android-sdk; do
    [ -n "$d" ] && [ -d "$d" ] && { SDK_DIR=$d; break; }
done
[ -n "$SDK_DIR" ] || die "kein Android SDK gefunden (ANDROID_HOME setzen)"

BT=$(ls -d "$SDK_DIR"/build-tools/* 2>/dev/null | sort -V | tail -n 1)
[ -n "$BT" ] || die "keine build-tools in $SDK_DIR"
PLATFORM_JAR=$(ls -d "$SDK_DIR"/platforms/android-*/android.jar 2>/dev/null | sort -V | tail -n 1)
[ -n "$PLATFORM_JAR" ] || die "keine Plattform (android.jar) in $SDK_DIR"

tool() { if [ -x "$BT/$1" ]; then echo "$BT/$1"; elif command -v "$1" >/dev/null; then command -v "$1"; else echo ""; fi; }
AAPT2=$(tool aapt2);   [ -n "$AAPT2" ] || die "aapt2 fehlt"
ZIPALIGN=$(tool zipalign); [ -n "$ZIPALIGN" ] || die "zipalign fehlt"
APKSIGNER=$(tool apksigner); [ -n "$APKSIGNER" ] || die "apksigner fehlt"
D8=$(tool d8); DX=$(tool dx)
[ -n "$D8" ] || [ -n "$DX" ] || die "weder d8 noch dx gefunden"

echo "SDK:       $SDK_DIR"
echo "Tools:     $BT"
echo "Plattform: $PLATFORM_JAR"

VERSION_CODE=15
VERSION_NAME=5.1.2

rm -rf "$OUT" && mkdir -p "$OUT/classes" "$OUT/dex" apk

# ---------------------------------------------------------------- resources
# The manifest has no package attribute (Gradle style); inject it for aapt2.
sed 's#<manifest #<manifest package="de.rccars.flitzer" #' app/src/main/AndroidManifest.xml > "$OUT/AndroidManifest.xml"
"$AAPT2" compile --dir app/src/main/res -o "$OUT/res.zip"
"$AAPT2" link -I "$PLATFORM_JAR" \
    --manifest "$OUT/AndroidManifest.xml" \
    --min-sdk-version 21 --target-sdk-version 34 \
    --version-code $VERSION_CODE --version-name $VERSION_NAME \
    --java "$OUT/gen" \
    -o "$OUT/base.apk" "$OUT/res.zip"

# ---------------------------------------------------------------- code
find app/src/main/java "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options -nowarn \
    -bootclasspath "$PLATFORM_JAR" -classpath "$PLATFORM_JAR" \
    -d "$OUT/classes" @"$OUT/sources.txt"

if [ -n "$D8" ]; then
    "$D8" --release --min-api 21 --lib "$PLATFORM_JAR" --output "$OUT/dex" $(find "$OUT/classes" -name '*.class')
else
    "$DX" --dex --output="$OUT/dex/classes.dex" "$OUT/classes"
fi

# ---------------------------------------------------------------- package + sign
cp "$OUT/base.apk" "$OUT/unsigned.apk"
(cd "$OUT/dex" && zip -q -j "$ROOT/$OUT/unsigned.apk" classes.dex)
"$ZIPALIGN" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

KS=keystore/debug.jks
if [ ! -f "$KS" ]; then
    mkdir -p keystore
    keytool -genkeypair -keystore "$KS" -storepass android -keypass android -alias rcflitzer \
        -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=RC Flitzer Debug" >/dev/null
fi
"$APKSIGNER" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android \
    --out apk/RcFlitzer.apk "$OUT/aligned.apk"
"$APKSIGNER" verify apk/RcFlitzer.apk
rm -f apk/RcFlitzer.apk.idsig
echo "Fertig: $ROOT/apk/RcFlitzer.apk ($(du -k apk/RcFlitzer.apk | cut -f1) KB)"
