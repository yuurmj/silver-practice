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
