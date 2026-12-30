#!/usr/bin/env bash
# Render design inputs, production destinations and recovery cases on an isolated Android emulator.
# The selected emulator's demo data is reset between runs. Only instrumentation APKs contain fixtures.
set -euo pipefail
die() { echo "Catalogue capture failed. $*" >&2; exit 1; }
serial="${ANDROID_SERIAL:-}"
[[ "${serial}" =~ ^emulator-[0-9]+$ ]] || die "Set ANDROID_SERIAL to the disposable emulator."
for command in adb grep tr tar; do command -v "${command}" >/dev/null || die "Missing ${command}."; done
[[ -x ./gradlew ]] || die "Run from the repository root."
android() { adb -s "${serial}" "$@"; }
[[ "$(android shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]] || die "Target must be an emulator."
[[ "$(android shell getprop ro.build.version.sdk | tr -d '\r')" == 36 ]] || die "Use API 36."
[[ "$(android shell cmd connectivity airplane-mode | tr -d '\r')" == enabled ]] || die "Use an offline emulator."
out="${1:-.tools/catalogue}"
mkdir -p "${out}"
./gradlew --offline :app:assembleDemoDebug :app:assembleDemoDebugAndroidTest || die "Cannot build demo."
android install -r app/build/outputs/apk/demo/debug/app-demo-debug.apk || die "Cannot install demo."
android install -r app/build/outputs/apk/androidTest/demo/debug/app-demo-debug-androidTest.apk || die "Cannot install test APK."
reset_display() {
  android shell wm size reset
  android shell wm density reset
}
trap reset_display EXIT
android shell wm density 320
android shell wm size 1800x3770
pkg=in.shrn82256.abode.demo
render() {
  local name="$1" log
  shift
  log="${out}/${name}.txt"
  android shell pm clear "${pkg}" | grep -q Success || die "Cannot initialise demo."
  android shell am instrument -w -r -e catalogue yes "$@" -e class abode.FullRenderTest \
    "${pkg}.test/androidx.test.runner.AndroidJUnitRunner" >"${log}"
  grep -q 'OK (1 test)' "${log}" || die "Review ${log}."
  mkdir -p "${out}/${name}"
  android exec-out run-as "${pkg}" tar -C files/full -cf - . | tar -xf - -C "${out}/${name}" || die "Cannot copy ${name} captures."
  echo "Captured ${name}."
}
render renderer
render routes -e routes yes
render extra -e routes yes -e extra yes
render large -e routes yes -e scale 2 -e widths 319 -e ids settings,energy,lamp,alerts,plug,routines,appearance,groups,away,newrule
