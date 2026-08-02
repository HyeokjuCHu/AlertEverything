# 모두알림 (Modu-Alert)

> 어려운 공공정보를 누구나 이해하고 행동할 수 있는 정보로 바꾸는 오픈소스 플랫폼

팀 **이음** | 2026 오픈소스개발자대회 학생부 출품작

## 무엇을 하는가

복지 공고, 재난문자, 학교/병원 안내문처럼 긴 문장과 행정 용어로 쓰인 공공 안내문을
PDF/이미지/텍스트로 입력받아 다음 다섯 가지 질문에 바로 답하는 형태로 변환합니다.

- 누가 대상인가
- 언제까지 해야 하는가
- 어디에서 해야 하는가
- 무엇을 준비해야 하는가
- 지금 가장 먼저 해야 할 행동은 무엇인가

변환된 모든 정보는 원문의 어느 페이지·문장에서 나왔는지 근거를 함께 제공하고,
날짜/금액/대상 조건 등 핵심 사실이 원문과 어긋나지 않는지 자동 검증합니다.

## 두 가지 입력 방식

1. **안드로이드 앱 (재난문자/복지 공고, 1차 우선순위)** — 복사·붙여넣기가 어려운
   어르신을 위해, 폰에 재난문자/정부 문자 알림이 오면 앱이 알림 내용을 자동으로
   감지해서 쉬운 설명을 새 알림으로 다시 보여줍니다. 자세한 내용은
   [android/README.md](android/README.md) 참고. (다른 앱의 알림을 읽는 API가 iOS에는
   없기 때문에 이 기능은 안드로이드 전용입니다.)
2. **웹 (PDF/이미지/텍스트 업로드)** — 학교/병원 안내문 등 알림으로 오지 않는 문서를
   PDF로 올리거나 직접 붙여넣어 분석하는 경로. [frontend/](frontend) 참고.

두 경로 모두 같은 백엔드 분석 엔진([backend/](backend))을 호출합니다.

## 파이프라인

```
문서 입력 (PDF / 이미지 / 텍스트)
  -> 텍스트·구조 분석 (backend/parser, backend/ocr)
  -> 핵심 정보 추출: 대상/날짜/장소/금액/준비물/연락처 (backend/extractor)
  -> 쉬운 한국어 + 단계별 행동지침 생성 (AI: backend/simplifier/groq_client.py,
     GROQ_API_KEY 없으면 backend/extractor/disaster_glossary.py 규칙 기반으로 대체)
  -> 원문 대비 사실 검증: AI가 만든 요약에 원문에 없는 숫자가 섞이면 경고 (backend/validator)
  -> 접근성 형태로 출력: 큰 글씨 / 음성 / 다국어 (frontend, android)
```

## 리포지토리 구조

```
backend/        FastAPI 백엔드 (파서, OCR, 추출기, 변환기, 검증기)
android/        안드로이드 앱 (알림 감지 -> 백엔드 분석 -> 쉬운 설명 재알림)
frontend/       Next.js 프론트엔드 (PDF/이미지/텍스트 업로드 경로)
datasets/       수집 문서 원본 / 정답 라벨 / 평가셋
tests/          백엔드·프론트엔드·평가 테스트
docs/           API 문서, 아키텍처, 라이선스, 기여 가이드
docker/         컨테이너 실행 환경
```

## 배포된 백엔드

Render에 실서버가 떠 있습니다: https://modualert-backend.onrender.com (무료 티어라 15분간
요청이 없으면 잠들고, 다음 요청 시 30초~1분 정도 걸려 다시 깨어납니다). 안드로이드 앱은
이 주소를 기본값으로 사용하므로 별도 설정 없이 바로 동작합니다.

## 시작하기 (로컬 개발)

### 백엔드

```bash
cd backend
python3 -m venv .venv && source .venv/bin/activate
pip install -r requirements.txt
uvicorn api.main:app --reload --port 8000 --env-file .env
```

AI로 실시간 번역하려면 `backend/.env`에 `GROQ_API_KEY=...`를 넣으세요
([console.groq.com](https://console.groq.com)에서 무료 발급, git에는 커밋되지 않습니다).
키가 없으면 자동으로 규칙 기반 용어집으로 대체되어 동작합니다 (fail-safe).

### 프론트엔드

```bash
cd frontend
npm install
npm run dev
```

### 안드로이드 앱

```bash
cd android
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

자세한 실행/권한 설정은 [android/README.md](android/README.md) 참고.

### Docker

```bash
docker compose -f docker/docker-compose.yml up --build
```

## 기술 스택

| 영역 | 기술 |
|---|---|
| 안드로이드 앱 | Kotlin, NotificationListenerService |
| 프론트엔드 (웹) | Next.js (React) |
| 백엔드 | FastAPI (Python) |
| PDF 분석 | PyMuPDF, pdfplumber |
| OCR | EasyOCR (교체 가능) |
| AI 모델 | Llama 3.3 70B (오픈웨이트, Groq 무료 API로 실시간 추론). 키가 없으면 규칙 기반 용어집으로 자동 대체 |
| 데이터 저장 | SQLite (개발) |
| 배포 | Docker |

## 대회 규정 관련 참고

이 프로젝트에 적용되는 AI 모델(Llama 3.3)은 가중치가 공개된 오픈웨이트 모델입니다.
추론은 Groq의 무료 API로 실행하지만(자체 GPU 호스팅과 동일하게 모델 자체가
오픈웨이트), 상용 폐쇄형 모델(GPT/Claude/Gemini 등)은 사용하지 않습니다. AI 없이도
규칙 기반 용어집만으로 핵심 기능이 동작하도록 fail-safe로 설계했습니다. 직접 작성한
코드는 [Apache License 2.0](LICENSE)을 적용합니다.

## 기획 배경

자세한 배경, 사용자 시나리오, 평가 지표, 개발 일정은 프로젝트 기획서를 참고하세요.
