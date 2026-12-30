#!/usr/bin/env bash
# Capture Abode's offline Android UI matrix on a disposable API 36 emulator.
# Run from the project root. The emulator's demo data is cleared for each configuration.
set -euo pipefail
die() { echo "Capture failed. $*" >&2; exit 1; }
serial="${ANDROID_SERIAL:-}"
[[ "${serial}" =~ ^emulator-[0-9]+$ ]] || die "Set ANDROID_SERIAL to the dedicated emulator."
for command in adb grep tr; do command -v "${command}" >/dev/null || die "Missing ${command}."; done
[[ -x ./gradlew ]] || die "Run from the project root."
android() { adb -s "${serial}" "$@"; }
[[ "$(android shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]] || die "Target must be an emulator."
[[ "$(android shell getprop ro.build.version.sdk | tr -d '\r')" == 36 ]] || die "Use the API 36 AVD."
[[ "$(android shell cmd connectivity airplane-mode | tr -d '\r')" == enabled ]] || die "Put the test emulator in airplane mode."
pkg=in.shrn82256.abode.demo
out="${1:-.tools/captures}"
mkdir -p "${out}"
./gradlew --offline :app:assembleDemoDebug :app:assembleDemoDebugAndroidTest || die "Could not build demo and instrumentation."
android install -r app/build/outputs/apk/demo/debug/app-demo-debug.apk || die "Demo installation failed."
android install -r app/build/outputs/apk/androidTest/demo/debug/app-demo-debug-androidTest.apk || die "Test installation failed."
reset_display() {
  android shell wm size reset
  android shell wm density reset
  android shell settings put system font_scale 1.0
}
trap reset_display EXIT
android shell wm density 320
android shell settings put system font_scale 1.0
run_test() {
  local name="$1" flag="$2" log="$3"
  android shell pm clear "${pkg}" | grep -q Success || die "Cannot initialise demo."
  android shell am instrument -w -r -e "${flag}" yes -e class "abode.${name}" \
    "${pkg}.test/androidx.test.runner.AndroidJUnitRunner" >"${log}"
  grep -q 'OK (1 test)' "${log}" || die "Review ${log}."
}
android shell wm size 796x1860
run_test ContinuityTest windows "${out}/continuity.txt"
for width in 398 838 319; do
  android shell wm size "$((width * 2))x3200"
  sleep 1
  run_test RenderTest capture "${out}/render-${width}.txt"
  for state in home empty settings add start pairing groups groupguide sceneguide away preview; do
    for theme in Light Dark; do
      file="${state}-${theme}.png"
      android exec-out run-as "${pkg}" cat "files/render-${file}" >"${out}/${width}-${file}"
      [[ -s "${out}/${width}-${file}" ]] || die "Missing ${file}."
    done
  done
  echo "Captured ${width} dp."
done
