# 기여 가이드

## 브랜치 전략

- `main`: 배포 가능한 안정 버전
- `develop`: 다음 통합 대상 작업 브랜치
- `feature/<영역>-<내용>`: 기능 단위 브랜치 (예: `feature/backend-parser`, `feature/frontend-upload`)

## 개발 흐름

1. `develop`에서 `feature/*` 브랜치를 생성한다.
2. 기능 단위로 커밋하고, 관련 테스트를 함께 작성한다.
3. `develop`으로 PR을 보내고 팀원 리뷰 후 병합한다.
4. 릴리스 시점에 `develop` -> `main`으로 병합한다.

## 커밋 메시지

명령형 현재 시제로, 무엇을 왜 바꿨는지 간결하게 작성한다.

## 코드 스타일

- 백엔드(Python): `ruff`/`black` 포맷을 따른다.
- 프론트엔드(TypeScript): `eslint`/`prettier` 설정을 따른다.

## 테스트

- 백엔드: `pytest tests/backend`
- 새 추출/검증 규칙을 추가할 때는 `datasets/evaluation`의 샘플 문서로 회귀 테스트를 확인한다.
