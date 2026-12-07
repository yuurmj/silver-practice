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

강사 API는 `/api/v1/instructor`에서 제공해요. 기본 DB는 `backend/data`의 H2 파일이며, 서버를 다시 켜도 데이터를 유지해요. 접속 정보는 `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`로 설정할 수 있어요.

공통 인증에서 로그인 성공 시 `HttpSession`의 `userId`에 `app_user.id`를 저장해 주세요. 강사 API는 DB에서 활성 강사 여부와 학습자 연결을 확인해요. PIN은 Spring Security의 `DelegatingPasswordEncoder` 형식으로 저장하며, PIN 재지정 시 `failed_count`와 `locked_until`을 초기화해요.

학습자 서버와 공유할 테이블은 `app_user`, `instructor_link`, `assignment`, `practice_session`, `review_step`이고, 정의는 `backend/src/main/resources/schema.sql`에 있어요. 학습자 연습 서버가 세션과 복습 대상을 저장하면 강사 결과에 표시돼요. 단계별 결과는 `steps_json`의 `{stepId, label, errors, hints, elapsedMs}` 목록, 복습 사유는 `reasons_json`의 `{kind, count}` 목록으로 저장해요. 동시 배정·연결 해제는 `app_user`의 강사 행 잠금을 사용하므로 공유 데이터를 변경하는 코드도 같은 잠금 순서를 따라 주세요.

[API 명세서](https://app.notion.com/p/API-42e1d3377ee08034ace2e7b3ad933fb8)

## 기술 스택

Vite + React + TypeScript, react-router, zustand (프론트엔드). Java 21 + Spring Boot 4.2.0 + Maven Wrapper (백엔드).

## 폴더 구조

- `src/app`: 앱 진입점, 라우팅
- `src/pages/learner`: 학습자 화면
- `src/pages/instructor`: 강사 화면
- `src/components/ui`: 공통 컴포넌트 (버튼, 선택 타일, 코치마크, 단계 진행 표시, 상단 바)
- `src/styles`: 디자인 토큰 (Figma 스타일 기준)
- `src/mocks`: 시나리오 데이터와 가짜 API
- `src/types`: 공용 타입
- `backend/pom.xml`: Java 버전과 서버 의존성
- `backend/src/main/java/com/silverpractice/backend`: Spring Boot 진입점
- `backend/src/main/resources/application.properties`: 공통 서버 설정

## 브랜치 규칙

`main`은 항상 동작하는 상태로 두고, `feature/기능이름`에서 작업한 뒤 PR로 합쳐요.
PR 설명에는 구현한 요구사항(FR/UC 번호)을 적어요.
