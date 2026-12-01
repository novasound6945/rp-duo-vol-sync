#!/bin/bash
# Duo Vol Sync - double-click installer for macOS.
# Needs: this folder contains duo-vol-sync.apk (or out/duo-vol-sync.apk).
cd "$(dirname "$0")" || exit 1

PT_URL="https://dl.google.com/android/repository/platform-tools-latest-darwin.zip"
PT_PAGE="https://developer.android.com/tools/releases/platform-tools"
PKG="org.duo.volsync"

finish() {
  echo
  echo "Press Enter to close this window."
  read -r _ || true
  exit "${1:-0}"
}

# ask "question" default(Y|N) -> returns 0 for yes. Closed stdin = default.
ask() {
  local ans=""
  printf '%s ' "$1"
  read -r ans || ans=""
  [ -n "$ans" ] || ans="$2"
  case "$ans" in [Yy]*) return 0 ;; *) return 1 ;; esac
}

# 1) APK
APK=""
if [ -f "duo-vol-sync.apk" ]; then APK="duo-vol-sync.apk"
elif [ -f "out/duo-vol-sync.apk" ]; then APK="out/duo-vol-sync.apk"
fi
if [ -z "$APK" ]; then
  echo "duo-vol-sync.apk not found next to this script (or in out/)."
  finish 1
fi
echo "APK: $APK"

# 2) adb
ADB=""
if [ -x "./platform-tools/adb" ]; then ADB="./platform-tools/adb"
elif command -v adb >/dev/null 2>&1; then ADB="$(command -v adb)"
fi
if [ -z "$ADB" ]; then
  echo "adb was not found."
  if ask "Download Google's official platform-tools into this folder? [Y/n]" Y; then
    if ! curl -fL --progress-bar -o platform-tools.zip "$PT_URL"; then
      echo "Download failed. Get platform-tools manually: $PT_PAGE"
      rm -f platform-tools.zip
      finish 1
    fi
    if ! unzip -q -o platform-tools.zip -d . ; then
      echo "Unzip failed. Get platform-tools manually: $PT_PAGE"
      rm -f platform-tools.zip
      finish 1
    fi
    rm -f platform-tools.zip
    ADB="./platform-tools/adb"
    [ -x "$ADB" ] || { echo "platform-tools/adb missing after unzip."; finish 1; }
  else
    echo "Download platform-tools yourself from: $PT_PAGE"
    echo "Unzip it as a folder named platform-tools next to this script, then run again."
    finish 1
  fi
fi
echo "adb: $ADB"

# 3) wait for exactly one device
"$ADB" start-server >/dev/null 2>&1
said_unauth=0
said_none=0
SERIAL=""
for _try in $(seq 1 30); do
  list="$("$ADB" devices 2>/dev/null | awk 'NR>1 && NF>=2 {print $1 " " $2}')"
  if [ -n "${ANDROID_SERIAL:-}" ]; then
    state="$(printf '%s\n' "$list" | awk -v s="$ANDROID_SERIAL" '$1==s {print $2}')"
    ndev=0; [ "$state" = "device" ] && ndev=1
    nunauth=0; [ "$state" = "unauthorized" ] && nunauth=1
    first="$ANDROID_SERIAL"
  else
    ndev="$(printf '%s\n' "$list" | awk '$2=="device"' | wc -l | tr -d ' ')"
    nunauth="$(printf '%s\n' "$list" | awk '$2=="unauthorized"' | wc -l | tr -d ' ')"
    first="$(printf '%s\n' "$list" | awk '$2=="device" {print $1; exit}')"
  fi
  if [ "$ndev" -ge 2 ]; then
    echo "More than one device is connected. Disconnect the others (or set ANDROID_SERIAL) and run again."
    finish 1
  fi
  if [ "$ndev" -eq 1 ]; then SERIAL="$first"; break; fi
  if [ "$nunauth" -ge 1 ]; then
    if [ "$said_unauth" -eq 0 ]; then
      echo "Device found but not authorized. Tap Allow on the USB debugging prompt on the device."
      said_unauth=1
    fi
  elif [ "$said_none" -eq 0 ]; then
    echo "No device found. Turn on USB debugging and connect the device."
    said_none=1
  fi
  sleep 2
done
if [ -z "$SERIAL" ]; then
  echo "No usable device after 60 seconds. Giving up."
  finish 1
fi
export ANDROID_SERIAL="$SERIAL"
echo "Device ready."

# 4) model check
MODEL="$("$ADB" shell getprop ro.product.model 2>/dev/null | tr -d '\r')"
echo "Model: $MODEL"
case "$MODEL" in
  *Retroid*) ;;
  *)
    if ! ask "This is made for Retroid dual-screen devices. Continue anyway? [y/N]" N; then
      echo "Cancelled."
      finish 1
    fi
    ;;
esac

# 5) install
echo "Installing..."
OUT="$("$ADB" install -r --bypass-low-target-sdk-block "$APK" 2>&1)"
rc=$?
echo "$OUT"
if [ "$rc" -ne 0 ] || ! printf '%s' "$OUT" | grep -q "Success"; then
  echo "Install failed (see adb output above)."
  finish 1
fi

# 6) skip the permission review screen, then open the app
"$ADB" shell pm clear-permission-flags "$PKG" android.permission.POST_NOTIFICATIONS review-required >/dev/null 2>&1 || true
"$ADB" shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true

# 7) next steps
echo
echo "Done. On the device: tap OK on the 'built for an older version' notice, then turn the switch on."
finish 0
