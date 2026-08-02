# 모두알림 안드로이드 앱

폰에 재난문자/정부 문자 알림이 오면 앱이 알림 내용을 감지해서, 백엔드로 분석을 요청하고,
쉬운 설명을 새 알림으로 다시 보여주는 방식입니다. 복사/붙여넣기가 어려운 어르신도
아무것도 입력하지 않고 폰을 평소처럼 쓰기만 하면 됩니다.

이 기능은 다른 앱의 알림 내용을 읽는 `NotificationListenerService`를 사용하는데,
iOS는 이 API를 공개하지 않기 때문에 구조적으로 **안드로이드에서만** 가능합니다.

## 동작 흐름

1. 앱 설치, 최초 1회 "알림 접근 권한" 허용 (`Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS`)
2. 재난문자/정부 문자 알림 도착 → `AlertListenerService.onNotificationPosted`가 감지
3. 제목+본문이 재난/복지 관련 키워드(`AlertProcessor.looksRelevant`)와 일치하면
4. 기존 FastAPI 백엔드(`/api/analyze/text`, [backend/api/main.py](../backend/api/main.py))로 전송해 분석
5. 결과를 쉬운 설명 알림으로 재게시, 탭하면 [ResultActivity](app/src/main/java/com/ieum/modualert/ResultActivity.kt)에서
   대상/기한/장소/준비물/행동지침/원문 근거를 큰 글씨·음성 읽기와 함께 보여줌

## 빌드 & 실행

사전 준비: JDK 17, Android SDK (compileSdk 36 / build-tools 36.1.0), 에뮬레이터 또는 실기기.

```bash
cd android
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

앱의 "분석 서버 주소" 기본값은 Render에 배포된 실서버
(`https://modualert-backend.onrender.com`)입니다. 설치만 하면 바로 동작하고, 별도로
백엔드를 켤 필요는 없습니다. 무료 티어라 15분간 요청이 없으면 잠들고, 다음 요청이
오면 30초~1분 정도 걸려 다시 깨어납니다 (첫 테스트 알림/공문 분석이 느리거나 한 번
실패하면 그냥 다시 시도하면 됩니다).

로컬 백엔드로 개발/테스트하고 싶다면 홈 화면 하단 "개발자 설정"에서 서버 주소를
`http://10.0.2.2:8000`(에뮬레이터 전용, 호스트 PC의 localhost를 가리킴)으로 바꾸고
백엔드를 직접 켜세요:

```bash
cd ../backend && source .venv/bin/activate
uvicorn api.main:app --host 0.0.0.0 --port 8000
```

실기기에서 로컬 백엔드를 쓰려면 PC의 LAN IP로 바꾸고,
[app/src/main/res/xml/network_security_config.xml](app/src/main/res/xml/network_security_config.xml)에
그 IP를 cleartext 허용 도메인으로 추가해야 합니다 (기본은 HTTPS만 허용 — Render 주소는
HTTPS라 이 설정이 필요 없습니다).

## 알림 접근 권한 (수동/테스트용)

앱 안에서 "권한 설정으로 이동" 버튼을 누르면 시스템 설정으로 이동합니다.
에뮬레이터에서 adb로 바로 켜고 싶다면:

```bash
adb shell cmd notification allow_listener com.ieum.modualert/com.ieum.modualert.AlertListenerService
```

## 실제 알림 없이 테스트하기

MainActivity의 "테스트 알림 분석해보기" 버튼은 실제 재난문자 없이도
캡처→분석→알림 재게시 전체 흐름을 그대로 실행합니다 (에뮬레이터는 실제 CBS
재난문자를 받을 수 없어서 개발/데모용으로 필요합니다).

## 알려진 제약

- 재난문자(CBS)를 실제로 노티피케이션으로 띄우는지는 제조사/OS 버전에 따라 다릅니다.
  AOSP 계열은 `com.android.cellbroadcastreceiver`가 알림을 띄우지만, 제조사 커스텀 ROM은
  다를 수 있어 실기기 검증이 필요합니다.
- 복지 공고는 발신 채널이 다양해(문자, 카카오 알림톡, 앱 푸시 등) 키워드 기반 필터링만으로는
  일부를 놓칠 수 있습니다. 필요 시 대상 앱 패키지 화이트리스트를 추가하세요
  (`AlertListenerService.kt`).
