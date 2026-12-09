#!/usr/bin/env bash
# Chụp ảnh màn hình cho cẩm nang (máy ảo cỡ 1080x1920, thanh trạng thái gọn kiểu demo).
set -u
PKG=com.VexoLabs.RubiGo
OUT=out
mkdir -p "$OUT"
adb wait-for-device
for k in window_animation_scale transition_animation_scale animator_duration_scale; do adb shell settings put global $k 0 || true; done
adb install -r -g apk/debug/app-debug.apk || exit 1
adb install -r -g apk/androidTest/debug/app-debug-androidTest.apk || exit 1
adb shell cmd overlay enable com.android.internal.systemui.navbar.gestural || true
adb shell settings put global sysui_demo_allowed 1
# Không hiện hộp "Viewing full screen" của hệ thống khi vào chế độ toàn màn hình
adb shell settings put secure immersive_mode_confirmations confirmed || true
demo() { adb shell am broadcast -a com.android.systemui.demo -e command "$@" >/dev/null; }
demo enter
demo clock -e hhmm 0930
demo battery -e level 100 -e plugged false
demo network -e wifi show -e level 4 -e fully true
demo network -e mobile show -e level 4 -e datatype none
demo notifications -e visible false
sleep 3
adb shell am instrument -w -r -e class vn.xoaygioi.ScreenshotTour $PKG.test/androidx.test.runner.AndroidJUnitRunner | tee "$OUT/tour.txt"
adb pull /sdcard/Android/data/$PKG/files/guide "$OUT/" || true
ls -la "$OUT/guide" || true
grep -q "^OK (" "$OUT/tour.txt"
