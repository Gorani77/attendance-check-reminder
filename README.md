# 출석체크 알리미

Android Kotlin 네이티브 앱입니다. 사용자가 지정한 기간, 요일, 예외일 조건에 따라 하루 2번 대상 앱 실행 여부를 검사하고, 조건에 맞는데 실행 기록이 없으면 알람 성격의 강한 알림을 표시합니다.

## APK 다운로드

[최신 APK 다운로드](https://github.com/Gorani77/attendance-check-reminder/releases/download/debug-latest/attendance-check-reminder-debug.apk)

GitHub Actions가 `main` 브랜치에 push될 때마다 debug APK를 빌드하고 `debug-latest` 릴리즈에 업로드합니다.

## 앱 설치 방법

카카오톡 앱 안에서 APK를 바로 실행하면 보안 정책 때문에 설치가 제한될 수 있습니다. 이 경우 휴대폰의 파일 관리자 앱에서 다운로드한 APK를 직접 실행해 설치합니다.

1. 카카오톡에서 GitHub 링크로 들어가 APK를 다운로드하면 설치가 제한될 수 있습니다.

   <img src="docs/images/install-step-1.jpg" width="300" alt="카카오톡에서 다운로드한 APK 설치가 제한된 화면" />

2. 휴대폰에서 `내 파일` 앱을 검색해 실행합니다.

   <img src="docs/images/install-step-2.jpg" width="300" alt="휴대폰 검색에서 내 파일 앱을 찾은 화면" />

3. `내 파일` 앱에서 방금 다운로드한 APK 파일을 실행합니다.

   <img src="docs/images/install-step-3.jpg" width="300" alt="내 파일 앱에서 다운로드한 APK를 실행하는 화면" />

4. 출처를 알 수 없는 앱 설치 안내가 나오면 `무시하고 설치` 버튼을 누릅니다.

   <img src="docs/images/install-step-4.jpg" width="300" alt="출처를 알 수 없는 앱 설치 안내에서 무시하고 설치를 누르는 화면" />

5. Google Play 프로텍트의 앱 설치 차단 팝업이 뜨면 `세부정보 보기`를 누른 뒤 `무시하고 설치하기`를 눌러 설치를 진행합니다.

   <img src="docs/images/install-step-5.jpg" width="300" alt="Google Play 프로텍트 앱 설치 차단 팝업에서 세부정보 보기 후 무시하고 설치하기를 누르는 화면" />

## 앱 화면

<p>
  <img src="docs/images/app-main-top.jpg" width="300" alt="출석체크 알리미 설정 화면 상단" />
  <img src="docs/images/app-main-bottom.jpg" width="300" alt="출석체크 알리미 설정 화면 하단" />
</p>

## 전체 동작 흐름

1. 사용자가 감시할 앱, 오전/저녁 검사 시간, 실행 기간, 실행 요일, 예외 실행일, 예외 미실행일을 설정합니다.
2. `저장` 버튼을 누르면 설정이 저장되고 `AlarmManager`가 오전 체크와 저녁 체크를 각각 예약합니다.
3. 예약 시각에 `CheckAppUsageReceiver`가 실행됩니다.
4. `DateRuleChecker`가 오늘 로직을 실행해야 하는 날인지 판단합니다.
   - 예외 미실행일이면 실행하지 않습니다.
   - 예외 실행일이면 실행합니다.
   - 그 외에는 전체 기간 안에 있고 선택된 요일이면 실행합니다.
5. 실행 대상일이면 `UsageStatsManager` 이벤트 기록을 확인합니다.
   - 오전 체크: 당일 00:00과 설정 저장 시각 중 더 늦은 시각부터 오전 검사 시각까지 대상 앱 실행 기록 확인
   - 저녁 체크: 당일 17:50과 설정 저장 시각 중 더 늦은 시각부터 저녁 검사 시각까지 대상 앱 실행 기록 확인
6. 실행 기록이 없으면 `NotificationManager`를 통해 소리, 진동, 잠금화면 표시, full-screen intent를 포함한 강한 알림을 표시합니다.
7. 체크가 끝나면 같은 체크 타입의 다음 알람을 다시 예약합니다.

이 앱은 백그라운드 상시 서비스를 사용하지 않으며 `BOOT_COMPLETED` receiver도 사용하지 않습니다.

## 필요한 권한

- 사용 기록 접근 권한: `UsageStatsManager`로 대상 앱 실행 기록을 확인하기 위해 필요합니다.
- 알림 권한: Android 13 이상에서 알림 표시를 위해 필요합니다.
- 정확한 알람 권한: Android 12 이상에서 정확한 시각의 알람 예약을 위해 필요합니다.
- 배터리 최적화 제외: 필수는 아니지만 제조사별 절전 정책으로 알람이 지연되는 것을 줄이기 위해 권장합니다.

앱의 권한 안내 섹션에서 각 설정 화면으로 이동할 수 있습니다.

## APK 빌드 방법

Android Studio에서 프로젝트 폴더를 열고 Gradle Sync 후 `Build > Build Bundle(s) / APK(s) > Build APK(s)`를 실행합니다.

명령줄에서는 Android SDK와 Gradle이 설치된 환경에서 다음 명령을 실행합니다.

```powershell
gradle assembleDebug
```

빌드 결과는 다음 경로에 생성됩니다.

```text
app/build/outputs/apk/debug/app-debug.apk
```

## GitHub Actions로 APK 자동 빌드

`.github/workflows/android-apk.yml`이 포함되어 있습니다. GitHub에 push하면 Ubuntu runner에서 JDK와 Android SDK를 준비하고 debug APK를 빌드한 뒤 Actions artifact와 GitHub Release에 업로드합니다.

## Android 버전별 주의사항

- Android 13 이상: `POST_NOTIFICATIONS` 런타임 권한을 허용해야 알림이 표시됩니다.
- Android 12 이상: 정확한 알람 권한이 없으면 `setExactAndAllowWhileIdle` 대신 일반 idle 허용 알람으로 예약되어 지연될 수 있습니다.
- Android 10 이상: usage event의 `ACTIVITY_RESUMED` 이벤트도 전경 실행으로 인정합니다.
- 제조사 절전 정책: 일부 기기는 정확한 알람 권한이 있어도 배터리 최적화 때문에 알람이 늦어질 수 있습니다.
- 재부팅 처리: `BOOT_COMPLETED` receiver를 사용하지 않습니다.
