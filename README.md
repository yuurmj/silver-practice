# silver-practice

고령층의 디지털 자립을 돕는 상황별 실습·학습 지원 웹 플랫폼 (소프트웨어공학 팀 프로젝트).
카페 주문, 예약 같은 상황을 단계별로 따라 하고, 틀린 단계만 골라 다시 연습할 수 있어요.

## 시작하기

```bash
npm install
npm run dev      # 개발 서버
npm run build    # 타입 검사 + 빌드
npm run lint
```

### 백엔드

JDK 21 필요

```powershell
# Windows PowerShell
cd backend
.\mvnw.cmd spring-boot:run  # 개발 서버
.\mvnw.cmd clean verify     # 빌드
```

```bash
# macOS · Linux
cd backend
sh ./mvnw spring-boot:run   # 개발 서버
sh ./mvnw clean verify      # 빌드
```

프런트 개발 서버(5173)는 `/api`로 시작하는 요청을 백엔드(8080)로 넘긴다 (`vite.config.ts`). 프런트와 백엔드를 같이 띄우면 CORS 설정 없이 연결된다.

프런트는 기본으로 가짜 데이터(`src/mocks`)를 쓴다. 백엔드와 붙여 볼 때는 이렇게 띄운다.

```bash
VITE_USE_MOCK=false npm run dev
```

연습 기록은 브라우저에 먼저 저장되고, 서버 모드에서는 `src/lib/runSync.ts`가 서버(`/api/runs`)에 따라 저장한다. API 모양은 `docs/API.md`.

## 기술 스택

Vite + React + TypeScript, react-router, zustand (프론트엔드). Java 21 + Spring Boot 4.2.0 + Maven Wrapper (백엔드).

## 폴더 구조

- `src/app`: 앱 진입점, 라우팅
- `src/pages/learner`: 학습자 화면 (로그인, 홈, 연습 방법 고르기, 연습, 결과, 부분 복습, 설정, 연습 기록)
- `src/pages/instructor`: 강사 화면 (아직 비어 있음)
- `src/components/layout`: 화면 틀(`AppFrame`), 위쪽 바(`TopBar`)
- `src/components/ui`: 공통 컴포넌트 (버튼, 확인 창, 안내 상자)
- `src/components/practice`: 연습 화면 컴포넌트 (선택 타일, 코치마크, 단계 진행 표시, 할 일 상자, 확인 목록, +/− 버튼)
- `src/lib`: 타입과 데이터 함수 (로그인, 홈, 시나리오, 연습 기록 저장, 결과·복습 계산, 설정). 지금은 `src/mocks`를 부르고, 백엔드가 붙으면 여기만 `/api` 요청으로 바꾼다
- `src/mocks`: 시나리오 데이터와 가짜 API
- `src/styles`: 디자인 토큰 (Figma 스타일 기준)
- `docs/API.md`: 백엔드 API 초안 (학습자 화면 기준)
- `backend/pom.xml`: Java 버전과 서버 의존성
- `backend/src/main/java/com/silverpractice/backend`: Spring Boot 진입점
- `backend/src/main/resources/application.properties`: 공통 서버 설정

## 브랜치 규칙

`main`은 항상 동작하는 상태로 두고, `feature/기능이름`에서 작업한 뒤 PR로 합쳐요.
PR 설명에는 구현한 요구사항(FR/UC 번호)을 적어요.
