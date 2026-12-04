# Duo Vol Sync

> **베타 버전입니다.** 사용자 피드백을 받는 중입니다. 써 보시고 문제나 의견이 있으면 [이슈](https://github.com/novasound6945/rp-duo-vol-sync/issues)에 남겨 주세요.
>
> **Beta.** Collecting user feedback. If you hit a problem or have a suggestion, please open an [issue](https://github.com/novasound6945/rp-duo-vol-sync/issues).

PC 필요 · 고급 사용자용 / Requires a PC · for advanced users

[한국어](#한국어) | [English](#english)

## 한국어

### 무엇을 하나요
레트로이드 듀얼 화면 기기에서 **아래 화면 앱 볼륨을 메인 볼륨에 맞춰 주는** 작은 앱입니다.
켜 두면 물리 볼륨 키로 메인 볼륨을 바꿀 때 아래 화면 볼륨도 같은 단계(0~15)로 바뀝니다.
아래 화면 볼륨을 손으로 따로 바꾸면 다음 볼륨 키를 누를 때까지 그대로 둡니다.

같이 쓰면 좋은 앱: [Home Extension](https://github.com/novasound6945/rp-duo-extension) (아래 화면 제스처와 최근 앱 패널. 깔려 있으면 그 패널에서도 볼륨 동기화를 켜고 끌 수 있습니다.)

### 확인한 기기
- 모델: `Retroid Pocket Duo` (`ro.product.model`)
- 펌웨어: `RPDuo_V1.0.0.157_20261114_082914_user` (`ro.build.display.id`)
- Android 16 (SDK 36)

다른 기기·펌웨어에서는 확인하지 않았습니다.

### 동작 원리
물리 볼륨 키는 메인 볼륨(`STREAM_MUSIC`, 0~15)만 바꿉니다. 아래 화면 앱 볼륨은 따로
`Settings.System` 의 `secondary_screen_volume_level`(0~15) 값으로 저장되고, 기기에 들어 있는 레트로이드 설정 앱이
이 값을 보고 실제 배율(`persist.sys.audio.value`)로 바꿔 적용합니다. 이 앱은 메인 볼륨이 실제로 바뀌었다는
시스템 방송(`android.media.VOLUME_CHANGED_ACTION`, 음소거 변경)을 받으면 0.12초 모았다가
`secondary_screen_volume_level` 을 메인 값과 같게 씁니다. 메인 쪽 최대값이 15 가 아니면 0~15 로 비례 환산합니다.
방향은 메인 → 아래 화면 한쪽뿐입니다.

### 설치
이 앱은 일부러 옛 기준(targetSdk 22)으로 만들어서, 요즘 안드로이드는 APK 를 눌러서 설치하지 못하게 막습니다.
**PC 가 필요하고**, 기기에서 USB 디버깅을 켜 둬야 합니다.

#### (1) 더블클릭 설치
1. 기기에서 USB 디버깅을 켭니다.
2. 기기를 PC 에 USB 로 연결합니다. 기기 화면에 USB 디버깅 허용 창이 뜨면 허용합니다.
3. 압축을 풀고 스크립트를 실행합니다.
   - **윈도**: `install-windows.bat` 더블클릭.
   - **맥**: `install-mac.command` 를 **우클릭 → 열기**. (내려받은 파일을 그냥 더블클릭하면 맥이 막을 수 있습니다.)
4. PC 에 adb 가 없으면 구글 공식 platform-tools 를 이 폴더에 내려받을지 묻습니다(`Y`). 그 뒤 스크립트가 알아서 설치하고 앱을 엽니다.
5. 기기 화면에 "이 앱은 Android 이전 버전에 맞게 설계되었습니다…" 안내가 뜹니다. **확인** 을 누릅니다(옆의 "업데이트 확인" 이 아닙니다).
6. 설정 화면이 나오면 "볼륨 동기화" 스위치를 켭니다.

맥 스크립트로 시험했을 때(Retroid Pocket Duo, 위 펌웨어, 앱을 지운 뒤 새로 설치) 실제로 본 순서입니다:
설치가 끝나면 앱이 저절로 열리고, 권한 검토 화면 없이 곧바로 위 5번의 옛 버전 경고가 설정 화면 위에 떴습니다.
**확인** 을 누르니 설정 화면이 보였고 앱은 '실행한 적 있음' 상태(`stopped=false`)였습니다. 앱을 두 번 열 필요가 없었습니다.

**윈도용 `install-windows.bat` 는 실제 윈도에서 실행해 보지 못했습니다.** 맥 스크립트와 같은 순서로 썼지만 시험은 하지 않았습니다.
안 되면 아래 (2)번으로 설치하세요.

#### (2) 직접 설치(adb)
PC 에서 adb 로 설치합니다(기기에서 USB 디버깅 또는 무선 디버깅을 켜 둔 상태).

```
adb install --bypass-low-target-sdk-block duo-vol-sync.apk
```

설치 뒤 처음 열 때 실제로 본 순서입니다(Retroid Pocket Duo, 위 펌웨어):
1. 앱 서랍에서 **Duo Vol Sync** 를 엽니다.
2. "Duo Vol Sync에서 액세스하도록 허용할 항목 선택" 화면(알림 항목 하나)이 뜹니다. **계속** 을 누릅니다.
3. 이때 앱 화면이 아니라 홈으로 돌아갑니다. **Duo Vol Sync 를 한 번 더 엽니다.**
   (이 두 번째 실행 전에는 시스템이 앱을 '아직 실행 안 함' 상태로 두어서 볼륨 감시가 동작하지 않습니다.)
4. "이 앱은 Android 이전 버전에 맞게 설계되었습니다…" 경고가 뜹니다. **확인** 을 누릅니다.
5. 설정 화면이 나오면 끝입니다. adb 로 따로 권한 플래그를 바꿀 필요는 없었습니다.

시험에서는 이 경고를 처음 한 번만 봤습니다(이후 위·아래 화면에서 다시 열었을 때는 뜨지 않음).

### 쓰는 법
- **스위치**: 설정 화면의 "볼륨 동기화" 스위치로 켜고 끕니다(기본은 꺼짐). 켜는 순간 한 번 아래 화면 값을 메인 값에 맞춥니다.
  화면에는 지금 메인 볼륨과 아래 화면 볼륨이 실시간으로 나옵니다.
- **빠른 설정 타일**: 빠른 설정 편집에서 "볼륨 동기화" 타일을 추가하면 눌러서 켜고 끌 수 있습니다.
- **동작 규칙**
  - 켜져 있을 때, 메인(미디어) 볼륨 값이 실제로 바뀌었거나 음소거가 바뀌었을 때만 맞춥니다. 음소거면 아래 화면도 0.
  - 아래 화면 값을 손으로 바꾼 것은 되돌리지 않습니다. 다음 볼륨 키 때 다시 메인 값으로 맞춥니다.
  - 앱 시작·기기 부팅 때는 맞추지 않습니다(켜는 순간 한 번만 예외).
  - 설정 화면을 닫아도 동작합니다. 앱 프로세스가 없을 때도 볼륨 방송이 오면 시스템이 앱을 깨웁니다(상시 알림·백그라운드 서비스 없음).

### 한계
- **왜 targetSdk 22 인가**: `secondary_screen_volume_level` 은 안드로이드 공개 설정 키가 아니어서, targetSdk 23 이상 앱은
  '시스템 설정 수정' 권한이 있어도 이 키를 쓸 수 없습니다(`IllegalArgumentException`). targetSdk 22 이하 앱만 쓸 수 있고,
  이 경우 설정 쓰기 권한도 설치 때 자동으로 받습니다. 또 targetSdk 25 이하라서 앱이 꺼져 있어도 볼륨 방송을 받을 수 있습니다.
  그래서 targetSdk 를 올리면 동작하지 않습니다.
- **APK 를 눌러서는 설치되지 않습니다.** 위 adb 명령이 필요합니다.
- **강제 종료하면 멈춥니다.** 설정 > 앱에서 '강제 종료'를 하면 시스템이 앱에 방송을 보내지 않으므로, 앱을 다시 한 번 열 때까지 동기화가 멈춥니다.
- **재부팅 뒤에도 동작합니다.** 켜 둔 채 재부팅한 뒤, 앱 프로세스가 없는 상태에서 볼륨 키를 눌렀을 때 아래 화면 값이 따라오는 것을 확인했습니다(앱을 다시 열 필요 없음).
- **메인이 0 이나 15 일 때**: 메인 볼륨이 이미 0 인데 볼륨 내림을 더 누르면(또는 15 에서 올림을 더 누르면) 아래 화면 값이 1씩 움직이는 것은
  레트로이드 기기 자체 동작입니다. 메인 값이 그대로라 이 앱은 그때 아무것도 쓰지 않습니다.
- **소리는 귀로 확인하지 못했습니다.** 확인한 것은 값까지입니다: 메인 3 → `secondary_screen_volume_level` 3, `persist.sys.audio.value` 14595 /
  메인 8 → 8, 223701.
- 레트로이드 듀얼 화면 기기 전용입니다. 해당 설정 앱도 키도 없는 기기에서는 화면에 경고가 나옵니다.

### 빌드
Gradle 없이 Android SDK 의 build-tools 와 JDK 만 씁니다.
```
./build.sh
```
- SDK: `ANDROID_SDK_ROOT`(기본 `$HOME/Library/Android/sdk`, 없으면 `ANDROID_HOME`)
- build-tools: `BUILD_TOOLS`(기본: `32.1.0-rc1` 이 있으면 그것, 없으면 설치된 것 중 가장 높은 버전), android.jar: `PLATFORM`(기본: `android-32` 가 있으면 그것, 없으면 가장 높은 `platforms/android-*`). 릴리즈는 고정 버전으로 만듭니다.
- 서명: `KEYSTORE`(기본 `./debug.keystore`, 없으면 만듦), `KEY_ALIAS`(기본 `duovolsync`), `KEY_PASS`(기본 `duovolsync-debug`)
- 결과: `out/duo-vol-sync.apk` 와 배포 묶음 `out/duo-vol-sync-<versionName>.zip`(APK, 설치 스크립트, README)

같은 키로 서명된 앱만 Provider(리모컨)를 부를 수 있습니다(실행 중 서명 검사).

### 진단
```
adb shell dumpsys activity provider org.duo.volsync/.VolProvider [on|off|toggle|sync]
```
앱 프로세스가 떠 있을 때만 출력됩니다(설정 화면을 열거나 볼륨 키를 한 번 누르면 뜹니다).

### 삭제
```
adb uninstall org.duo.volsync
```
또는 설정 > 앱에서 삭제. 삭제해도 아래 화면 볼륨 값은 마지막 값 그대로 남습니다.

---

### 라이선스
MIT 라이선스입니다. 자유롭게 쓰고, 고치고, 다시 배포해도 됩니다. 자세한 내용은 [LICENSE](LICENSE) 를 보세요.

## English

### What it does
A small app for Retroid dual-screen devices that **keeps the lower-screen app volume in step with the main volume**.
While it is on, changing the main volume with the hardware volume keys sets the lower-screen volume to the same level (0-15).
If you change the lower-screen volume by hand, it stays as you set it until the next volume key press.

Companion app: [Home Extension](https://github.com/novasound6945/rp-duo-extension) (bottom-screen gestures and a recent-apps panel; when installed, its panel can also switch volume sync on and off.)

### Tested on
- Model: `Retroid Pocket Duo` (`ro.product.model`)
- Firmware: `RPDuo_V1.0.0.157_20261114_082914_user` (`ro.build.display.id`)
- Android 16 (SDK 36)

Not tested on other devices or firmware.

### How it works
The hardware volume keys only change the main volume (`STREAM_MUSIC`, 0-15). The lower-screen app volume is stored separately as
`Settings.System` `secondary_screen_volume_level` (0-15); the vendor settings app on the device watches it and applies it as a gain
(`persist.sys.audio.value`). This app listens for the system broadcast that the main volume really changed
(`android.media.VOLUME_CHANGED_ACTION`, and mute changes), waits 120 ms to collapse bursts, then writes
`secondary_screen_volume_level` to match. If the main maximum is not 15 the value is scaled to 0-15. One direction only: main -> lower screen.

### Install
The app deliberately targets an old API level (targetSdk 22), so current Android refuses to install it by tapping the APK.
**You need a PC**, and USB debugging must be on.

#### (1) Double-click install
1. Turn on USB debugging on the device.
2. Connect the device to the PC with USB. Allow the USB debugging prompt on the device if it appears.
3. Unzip the download and run the script:
   - **Windows**: double-click `install-windows.bat`.
   - **Mac**: right-click `install-mac.command` and choose **Open**. (A downloaded file may be blocked by macOS if you just double-click it.)
4. If the PC has no adb, the script asks whether to download Google's official platform-tools into this folder (`Y`). It then installs the app and opens it.
5. A notice "This app was built for an older version of Android..." appears on the device. Tap **OK** (not "Check for update").
6. When the settings screen shows, turn on the "Volume sync" switch.

What was actually seen when testing the Mac script (Retroid Pocket Duo, firmware above, app uninstalled first, then installed fresh):
the app opened by itself after the install, and the older-version notice from step 5 appeared on top of the settings screen with no permission
review screen before it. Tapping **OK** showed the settings screen and the app was in the "has been launched" state (`stopped=false`).
It did not need to be opened twice.

**`install-windows.bat` has not been run on a real Windows PC.** It follows the same steps as the Mac script but is untested.
If it fails, use (2) below.

#### (2) Manual install (adb)
Install it from a computer with adb (USB or wireless debugging enabled):

```
adb install --bypass-low-target-sdk-block duo-vol-sync.apk
```

What the first launch actually looked like (Retroid Pocket Duo, firmware above):
1. Open **Duo Vol Sync** from the app drawer.
2. A "choose what Duo Vol Sync can access" screen (one item: notifications) appears. Tap **Continue**.
3. You are taken back to the home screen, not to the app. **Open Duo Vol Sync once more.**
   (Until this second launch the system keeps the app in its "never launched" state and volume watching does not run.)
4. A warning "This app was built for an older version of Android..." appears. Tap **OK**.
5. The settings screen opens. No adb permission-flag commands were needed.

In testing this warning appeared only once (not again when the app was reopened on either screen).

### Usage
- **Switch**: turn sync on or off with the "Volume sync" switch (off by default). Turning it on aligns the lower screen once.
  The screen shows the current main and lower-screen volume live.
- **Quick settings tile**: add the "Vol sync" tile from the quick settings editor to toggle it from there.
- **Rules**
  - Only while on, and only when the main (media) volume value actually changed or mute changed. Muted means 0 on the lower screen.
  - A lower-screen value changed by hand is not reverted; the next volume key press aligns it again.
  - No sync on app start or boot (turning it on is the one exception).
  - Works with the settings screen closed. When a volume broadcast arrives and the app process is not running, the system starts it
    (no persistent notification, no background service).

### Limitations
- **Why targetSdk 22**: `secondary_screen_volume_level` is not a public Android setting. Apps targeting 23 or higher cannot write it
  even with "modify system settings" (`IllegalArgumentException`). Apps targeting 22 or lower can, and get the settings-write
  permission at install time. Targeting 25 or lower also lets the app receive the volume broadcast while it is not running.
  Raising targetSdk breaks the app.
- **Tapping the APK does not install it.** Use the adb command above.
- **Force stop pauses it.** After "Force stop" in Settings > Apps the system stops delivering broadcasts to the app until you open it again.
- **It keeps working after a reboot.** Checked by rebooting with the switch on and pressing the volume keys while the app process was not running: the bottom-screen value followed (no need to open the app again).
- **Main at 0 or 15**: if the main volume is already 0 and you press volume down again (or up at 15), the lower-screen value moves by 1.
  That is the Retroid device's own behaviour; the main value did not change, so this app writes nothing.
- **Not verified by ear.** Only the values were checked: main 3 -> `secondary_screen_volume_level` 3, `persist.sys.audio.value` 14595;
  main 8 -> 8, 223701.
- Made for Retroid dual-screen devices. The settings screen shows a warning when neither the vendor settings app nor the key exists.

### Build
No Gradle; only the Android SDK build-tools and a JDK.
```
./build.sh
```
- SDK: `ANDROID_SDK_ROOT` (default `$HOME/Library/Android/sdk`, then `ANDROID_HOME`)
- build-tools: `BUILD_TOOLS` (default: `32.1.0-rc1` if installed, otherwise the highest installed), android.jar: `PLATFORM` (default: `android-32` if installed, otherwise the highest `platforms/android-*`). Releases are built with the pinned versions.
- Signing: `KEYSTORE` (default `./debug.keystore`, created if missing), `KEY_ALIAS` (default `duovolsync`), `KEY_PASS` (default `duovolsync-debug`)
- Output: `out/duo-vol-sync.apk` and the distribution bundle `out/duo-vol-sync-<versionName>.zip` (APK, install scripts, README)

Only apps signed with the same key can call the Provider (remote control); this is checked at run time.

### Diagnostics
```
adb shell dumpsys activity provider org.duo.volsync/.VolProvider [on|off|toggle|sync]
```
Prints only while the app process is running (open the settings screen or press a volume key once).

### Uninstall
```
adb uninstall org.duo.volsync
```
or remove it from Settings > Apps. The lower-screen volume keeps its last value.

### License
MIT License. You are free to use, modify and redistribute it. See [LICENSE](LICENSE).
