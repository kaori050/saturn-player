#!/usr/bin/env bash
# Run only on a disposable GitHub runner. The temporary certificate never leaves it.
set -euo pipefail
test "${GITHUB_ACTIONS:-}" = true
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$ANDROID_HOME/build-tools/37.0.0:$PATH"
image='system-images;android-29;google_apis;x86_64'
sdkmanager "emulator" "$image" >/dev/null
export ANDROID_USER_HOME="$HOME/.android"
export ANDROID_AVD_HOME="$ANDROID_USER_HOME/avd"
mkdir -p "$ANDROID_AVD_HOME"
avdmanager create avd --name xx29 --package "$image" --device pixel --force --path "$ANDROID_AVD_HOME/xx29.avd"
avdmanager list avd
if ! test -s "$ANDROID_AVD_HOME/xx29.ini"; then
  ini=$(find "$HOME" "$RUNNER_TEMP" -name xx29.ini -print -quit)
  if [[ -n "$ini" ]]; then
    export ANDROID_AVD_HOME="$(dirname "$ini")"
  else
    test -s "$ANDROID_AVD_HOME/xx29.avd/config.ini"
    printf 'avd.ini.encoding=UTF-8\npath=%s/xx29.avd\ntarget=android-29\n' "$ANDROID_AVD_HOME" > "$ANDROID_AVD_HOME/xx29.ini"
  fi
fi
emulator -list-avds | grep -Fx xx29
sudo chown "$(id -u)" /dev/kvm
adb start-server
emulator -avd xx29 -no-window -no-audio -no-snapshot -no-boot-anim -gpu swiftshader_indirect -cores 2 > "$RUNNER_TEMP/emulator.log" 2>&1 &
emu=$!
trap 'kill "$emu" 2>/dev/null || true' EXIT
for n in {1..120}; do
  if ! kill -0 "$emu" 2>/dev/null; then tail -30 "$RUNNER_TEMP/emulator.log"; exit 1; fi
  if adb shell getprop sys.boot_completed 2>/dev/null | grep -q 1; then break; fi
  sleep 2
done
adb shell getprop sys.boot_completed | grep -q 1
adb shell input keyevent 82
if [[ "${1:-}" == upgrade ]]; then
  adb install previous.apk
  adb shell svc wifi disable
  adb shell svc data disable
  python3 scripts/probe.py upgrade
  exit 0
fi
# Run isolated network fixtures before installing the release build on this fresh AVD.
if [[ "${1:-}" != themes && -f app/build/outputs/apk/debug/app-debug.apk ]]; then
  adb install app/build/outputs/apk/debug/app-debug.apk
  adb install app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
  adb shell am instrument -w io.github.kaori050.xplayer.test/androidx.test.runner.AndroidJUnitRunner | tee "$RUNNER_TEMP/fixture.txt"
  grep -Eq '^OK \([1-9][0-9]* tests?\)' "$RUNNER_TEMP/fixture.txt"
  echo 'PASS: remote artwork, request sharing, decoding and Media3 fallback'
  adb uninstall io.github.kaori050.xplayer.test
  adb uninstall io.github.kaori050.xplayer
fi
export TEST_PASS="$(openssl rand -hex 24)"
keytool -genkeypair -keystore "$RUNNER_TEMP/test.p12" -storepass:env TEST_PASS -alias smoke -keyalg RSA -validity 2 -dname CN=Smoke
apksigner sign --ks "$RUNNER_TEMP/test.p12" --ks-pass env:TEST_PASS --out "$RUNNER_TEMP/test.apk" app/build/outputs/apk/release/app-release-unsigned.apk
unset TEST_PASS
apksigner verify --verbose "$RUNNER_TEMP/test.apk"
adb install "$RUNNER_TEMP/test.apk"
app=io.github.kaori050.xplayer
adb shell svc wifi disable
adb shell svc data disable
for attempt in 1 2; do
  adb shell am force-stop "$app"
  adb shell am start -W -n "$app/.MainActivity"
  sleep 8
  adb logcat -b crash -d
  adb shell pidof "$app"
  adb shell uiautomator dump /sdcard/xx.xml
  adb exec-out cat /sdcard/xx.xml > "$RUNNER_TEMP/tree.xml"
  python3 -c 'import xml.etree.ElementTree as ET, sys; print([e.get("text") for e in ET.parse(sys.argv[1]).iter() if e.get("text")])' "$RUNNER_TEMP/tree.xml"
  grep -q 'My music' "$RUNNER_TEMP/tree.xml"
  grep -q 'Streaming' "$RUNNER_TEMP/tree.xml"
  grep -q 'Choose folder' "$RUNNER_TEMP/tree.xml"
done

if ! command -v flac >/dev/null; then
  sudo apt-get update -qq
  sudo apt-get install -y --no-install-recommends flac
fi
result=0
python3 -u scripts/probe.py "${1:-full}" || result=$?

# Small previews for reviewing the synthetic, offline emulator run in the CI log.
if compgen -G 'screenshots/*.png' >/dev/null; then
  cat > "$RUNNER_TEMP/Preview.java" <<'JAVA'
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.Base64;
import javax.imageio.ImageIO;
class Preview {
  public static void main(String[] args) throws Exception {
    boolean valid = true;
    File checkFile = new File("screenshots/text-checks.tsv");
    if (checkFile.isFile()) for (String line : java.nio.file.Files.readAllLines(checkFile.toPath())) {
      String[] fields = line.split("\t");
      BufferedImage source = ImageIO.read(new File("screenshots", fields[0]));
      int x1 = Integer.parseInt(fields[1]), y1 = Integer.parseInt(fields[2]);
      int x2 = Integer.parseInt(fields[3]), y2 = Integer.parseInt(fields[4]);
      int white = 0;
      for (int y = Math.max(0,y1); y < Math.min(source.getHeight(),y2); y++)
        for (int x = Math.max(0,x1); x < Math.min(source.getWidth(),x2); x++) {
          int pixel = source.getRGB(x,y);
          if (((pixel >> 16) & 255) >= 225 && ((pixel >> 8) & 255) >= 225 && (pixel & 255) >= 225) white++;
        }
      if (white < 20) {
        System.err.println("Dark-mode track label has no readable white text in " + fields[0]);
        valid = false;
      } else System.out.println("PASS: white track title in " + fields[0]);
    }
    for (String file : args) {
      BufferedImage source = ImageIO.read(new File(file));
      int h = 300 * source.getHeight() / source.getWidth();
      BufferedImage preview = new BufferedImage(300, h, BufferedImage.TYPE_INT_RGB);
      var g = preview.createGraphics();
      g.drawImage(source.getScaledInstance(300, h, java.awt.Image.SCALE_AREA_AVERAGING), 0, 0, null);
      g.dispose();
      int cyan = 0;
      for (int y = 0; y < h; y++) for (int x = 0; x < 300; x++) {
        int pixel = preview.getRGB(x,y);
        if (((pixel >> 16) & 255) < 70 && ((pixel >> 8) & 255) > 160 && (pixel & 255) > 180) cyan++;
      }
      String screen = new File(file).getName();
      if (screen.matches("(library|mini|player|queue)[.]png") && cyan < 400 ||
          screen.matches("(missing|corrupt)[.]png") && cyan > 50) {
        System.err.println("Unexpected cover in " + screen + ", cyan pixels = " + cyan);
        valid = false;
      }
      var out = new ByteArrayOutputStream();
      ImageIO.write(preview, "jpg", out);
      System.out.println("Preview " + file + " " + Base64.getEncoder().encodeToString(out.toByteArray()));
    }
    if (!valid) throw new AssertionError("Artwork or title pixels did not match expectations");
    System.out.println("PASS: artwork pixel checks for emulator screenshots");
  }
}
JAVA
  java -Djava.awt.headless=true "$RUNNER_TEMP/Preview.java" screenshots/*.png
fi
exit "$result"
