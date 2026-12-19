# Changelog

이 프로젝트의 주요 변경 사항을 기록한다.
형식은 [Keep a Changelog](https://keepachangelog.com/ko/1.1.0/), 버전은 [유의적 버전](https://semver.org/lang/ko/)을 따른다.
시각은 한국 표준시(KST)이다. (2026-10-09부터 기록 시작 -- 그 이전 변경은 git 커밋 이력을 본다. 아직 버전 번호를 매기지 않아 `[Unreleased]` 에 모은다.)

## [Unreleased]

### 수정 (Fixed)
- exe 에서 메모 화면(`/memo`)을 새로고침하거나 그 주소로 바로 들어가면 오류 화면이 뜨던 것을 고쳤다(2026-11-10 15:07). 없는 `memo.html` 로 넘기던 설정과 쓰이지 않던 `MemoViewController` 를 없애고, 다른 화면 주소처럼 `index.html` 로 넘긴다. 주소 규칙 시험 3개를 추가했다(`gradlew test`, 전체 45개 통과).

### 변경 (Changed)
- 개발 서버 기본 포트를 8080에서 18080으로 바꿨다(2026-10-09 12:01). 8080은 Oracle XE 등과 자주 충돌한다. **호환 깨짐** 프론트 개발 서버를 쓴다면 `Galpi-Frontend/.env`의 `VITE_API_BASE_URL`을 `http://localhost:18080`으로 바꾼다.

### 추가 (Added)
- 작품 목록용 `GET /api/works/summary` 를 추가했다(2026-12-19 23:50). 작품마다 본문(description)은 빼고 META 줄만 담아서 작품이 많아도 응답이 작다. 이 목록의 항목을 그대로 저장(PUT)하면 본문이 지워지므로 저장할 때는 단건 조회(`GET /api/works/{id}`)를 쓴다.
- 로그인 게이트, 토큰, 인증 필터, 숨김 분류, 서버 포트 설정의 단위 테스트 42개를 추가했다(`gradlew test`).
