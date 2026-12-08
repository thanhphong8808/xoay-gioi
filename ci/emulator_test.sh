#!/usr/bin/env bash
# Chạy trên máy ảo: cài APK, chạy test giao diện, tự kiểm tra solver trên ART, chụp màn hình từng màn, kiểm logcat.
set -u
API="$1"
PKG=vn.xoaygioi.app
OUT=out
mkdir -p "$OUT"
APP=apk/debug/app-debug.apk
TEST=apk/androidTest/debug/app-debug-androidTest.apk
fail=0

adb wait-for-device
adb shell settings put global window_animation_scale 0 || true
adb install -r -g "$APP" || { echo "CÀI APK THẤT BẠI"; exit 1; }
adb install -r -g "$TEST" || { echo "CÀI APK TEST THẤT BẠI"; exit 1; }
adb logcat -c

shot() {  # $1 = tên, $2 = extra screen
  adb shell am force-stop $PKG
  adb shell am start -W -n $PKG/vn.xoaygioi.MainActivity --es screen "$2" >/dev/null
  sleep "${3:-6}"
  adb exec-out screencap -p > "$OUT/api${API}_$1.png"
  if ! adb shell pidof $PKG >/dev/null; then echo "APP ĐÃ THOÁT ở màn $1"; fail=1; fi
}

# 1. Mở từng màn và chụp
shot learn learn
shot lesson lesson 10
shot assistant assistant
shot guide guide 14
shot playground playground

# Bấm nút theo mô tả trợ năng (đọc vị trí từ cây giao diện)
tap_desc() {
  local desc="$1"
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  local b
  b=$(adb shell cat /sdcard/ui.xml | tr '>' '\n' | grep "content-desc=\"$desc\"" | grep -o 'bounds="[^"]*"' | head -1 | grep -o '[0-9]\+' | tr '\n' ' ')
  set -- $b
  if [ $# -ne 4 ]; then echo "KHÔNG THẤY NÚT: $desc"; fail=1; return 1; fi
  adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
}
tap_desc "Xoay khối sang phải"; sleep 1; tap_desc "Xoay khối sang phải"; sleep 2
adb exec-out screencap -p > "$OUT/api${API}_playground_back.png"
tap_desc "Nghiêng để xem mặt dưới"; sleep 1; tap_desc "Nghiêng để xem mặt dưới"; sleep 1; tap_desc "Nghiêng để xem mặt dưới"; sleep 2
adb exec-out screencap -p > "$OUT/api${API}_playground_bottom.png"
tap_desc "Về góc nhìn chuẩn"; sleep 2
adb exec-out screencap -p > "$OUT/api${API}_playground_reset.png"
if ! adb shell pidof $PKG >/dev/null; then echo "APP ĐÃ THOÁT khi xoay góc nhìn"; fail=1; fi
shot timer timer
shot solvehelp solvehelp 12
shot library library 6
shot library_oll library_oll 6
shot library_f2l library_f2l 6
shot library_pll library_pll 6
shot case case 7
shot case_f2l case_f2l 7
shot fullscreen fullscreen 7
# Xoay ngang khi đang toàn màn hình
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
sleep 4
adb exec-out screencap -p > "$OUT/api${API}_fullscreen_landscape.png"
adb shell settings put system user_rotation 0
sleep 2
if ! adb shell pidof $PKG >/dev/null; then echo "APP ĐÃ THOÁT khi xoay ngang"; fail=1; fi

# Giao diện tối (Android 10+): chụp lại các màn chính
if [ "$API" -ge 29 ]; then
  adb shell cmd uimode night yes; sleep 2
  shot dark_learn learn
  shot dark_lesson lesson 10
  shot dark_assistant assistant
  shot dark_guide guide 14
  shot dark_playground playground
  shot dark_timer timer
  shot dark_solvehelp solvehelp 12
  shot dark_library_oll library_oll 6
  shot dark_case case 7
  shot dark_scan scan 9
  adb shell cmd uimode night no; sleep 2
fi

# Quét camera: camera giả lập của máy ảo (kiểm tra mở camera, khung lưới, không crash)
shot scan scan 9
# Quét bằng ảnh giả lập: phải nhận đúng 100% khối
adb logcat -c
adb shell am force-stop $PKG
adb shell am start -W -n $PKG/vn.xoaygioi.MainActivity --es screen scan_demo >/dev/null
sleep 3
adb exec-out screencap -p > "$OUT/api${API}_scan_demo.png"
for i in $(seq 1 45); do
  SR=$(adb logcat -d -s XG_SCAN:I | grep -o "demo match=[a-z]* uncertain=[0-9]*" | tail -1)
  [ -n "$SR" ] && break
  sleep 2
done
echo "SCAN DEMO: ${SR:-không có kết quả}"
echo "${SR:-none}" > "$OUT/api${API}_scan_demo.txt"
case "$SR" in *"match=true"*) ;; *) echo "QUÉT DEMO THẤT BẠI"; fail=1;; esac
sleep 2
adb exec-out screencap -p > "$OUT/api${API}_scan_done.png"
adb logcat -d -s XG_SCAN:* | tail -5

# 2. Tự kiểm tra solver ngay trên máy (300 trạng thái, cả 2 bộ giải)
adb logcat -c
adb shell am force-stop $PKG
adb shell am start -W -n $PKG/vn.xoaygioi.MainActivity --es screen selftest >/dev/null
for i in $(seq 1 90); do
  R=$(adb logcat -d -s XG_SELFTEST:I | grep -o "pass=[0-9]* fail=[0-9]* ms=[0-9]*" | tail -1)
  [ -n "$R" ] && break
  sleep 2
done
echo "SELFTEST: ${R:-không có kết quả}"
echo "${R:-none}" > "$OUT/api${API}_selftest.txt"
case "$R" in *"fail=0"*) ;; *) echo "SELFTEST THẤT BẠI"; fail=1;; esac
adb exec-out screencap -p > "$OUT/api${API}_selftest.png"

# 3. Test giao diện (Compose UI test)
adb shell am instrument -w -r -e class vn.xoaygioi.AppFlowTest,vn.xoaygioi.ScanDemoTest vn.xoaygioi.app.test/androidx.test.runner.AndroidJUnitRunner | tee "$OUT/api${API}_uitest.txt"
if ! grep -q "^OK (" "$OUT/api${API}_uitest.txt"; then echo "TEST GIAO DIỆN THẤT BẠI"; fail=1; fi

# 4. Logcat: không được có crash hay ANR của app
adb logcat -d > "$OUT/api${API}_logcat.txt"
if grep -E "FATAL EXCEPTION|ANR in $PKG" "$OUT/api${API}_logcat.txt" | grep -v "^--" ; then
  echo "CÓ CRASH/ANR"; grep -A 30 "FATAL EXCEPTION" "$OUT/api${API}_logcat.txt" | head -80; fail=1
fi

echo "KẾT QUẢ API $API: $([ $fail = 0 ] && echo QUA || echo LỖI)"
exit $fail
