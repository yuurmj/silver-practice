# silver-practice 백엔드

Java 21 + Spring Boot 4.2.0 + Maven Wrapper. 개발 중에는 H2 파일 DB를 써서 DB 설치가 필요 없다.

## 실행

JDK 21이 필요하다. (`java -version`으로 21인지 확인)

```powershell
# Windows PowerShell
cd backend
.\mvnw.cmd spring-boot:run   # 서버 실행 → http://localhost:8080
.\mvnw.cmd test              # 테스트
```

```bash
# macOS · Linux · Git Bash
cd backend
./mvnw spring-boot:run
./mvnw test
```

- 서버가 뜨면 `http://localhost:8080/actuator/health`에서 `{"status":"UP"}`이 보인다.
- DB 파일은 `backend/data/`에 생긴다(git에 올라가지 않음). 처음부터 다시 하고 싶으면 서버를 끄고 이 폴더를 지운다.
- DB 내용 보기: `http://localhost:8080/h2-console` → JDBC URL `jdbc:h2:file:./data/silver-practice;MODE=MySQL;AUTO_SERVER=TRUE`, 사용자 `sa`, 비밀번호 비움.

### 프로필
| 프로필 | DB | 사용 |
|---|---|---|
| `dev` (기본) | H2 파일 `./data/` | 개발. 개발용 학습자 계정도 만든다 |
| `mysql` | MySQL | `application-mysql.properties` 참고. `--spring.profiles.active=mysql` |
| `test` | H2 메모리 | 자동 테스트 |

## 개발용 계정

| 역할 | 로그인 코드 | PIN | 비고 |
|---|---|---|---|
| 강사 | `TC0001` | `0000` | 항상 자동 생성 (환경 변수 `SEED_INSTRUCTOR_CODE`, `SEED_INSTRUCTOR_PIN`으로 변경) |
| 학습자 | `KA2817` | `1234` | dev 프로필에서만 생성. 이름 김순자, 위 강사와 연결 |

## API 목록

기본 경로 `/api/v1`. 로그인 후 `JSESSIONID` 쿠키로 사용자를 식별한다.
에러는 모두 `{ "code": "...", "message": "...", "details": { ... } }` 형식이다.

| 기능 | 메서드 | 경로 | 권한 |
|---|---|---|---|
| 로그인 | POST | `/auth/login` | 누구나 |
| 로그아웃 | DELETE | `/auth/session` | 누구나 |
| 현재 사용자 | GET | `/auth/me` | 로그인 |
| 학습자 목록 | GET | `/instructor/learners` | 강사 |
| 학습자 등록 | POST | `/instructor/learners` | 강사 |
| PIN 재지정 | PUT | `/instructor/learners/{learnerId}/pin` | 강사(연결된 학습자) |
| 연결 해제 | DELETE | `/instructor/learners/{learnerId}/link` | 강사(연결된 학습자) |
| 시나리오 목록 | GET | `/instructor/scenarios` | 강사 |
| 과제 배정 | POST | `/instructor/assignments` | 강사(연결된 학습자) |
| 학습자 결과 | GET | `/instructor/learners/{learnerId}/results` | 강사(연결된 학습자) |
| 학습자 홈 | GET | `/learner/home` | 학습자 |
| 연습 시나리오 조회 | GET | `/learner/scenarios/{scenarioId}?assignmentId=` | 학습자 |
| 연습 시작 | POST | `/learner/sessions` | 학습자 |
| 내 연습 기록 목록 | GET | `/learner/sessions` | 학습자 |
| 연습 조회 | GET | `/learner/sessions/{sessionId}` | 학습자(본인) |
| 연습 저장 | PATCH | `/learner/sessions/{sessionId}` | 학습자(본인) |
| 연습 완료 | PUT | `/learner/sessions/{sessionId}/completion` | 학습자(본인) |
| 부분 복습 준비 (다시 연습할 단계·원래 연습) | GET | `/learner/review-plan?scenarioId=&assignmentId=` | 학습자 |
| 부분 복습 | POST | `/learner/sessions/{sessionId}/reviews` | 학습자(본인) |
| 접근성 설정 조회 | GET | `/learner/settings` | 학습자 |
| 접근성 설정 저장 | PUT | `/learner/settings` | 학습자 |

## 시나리오 추가하기 (코드 수정 없이)

`src/main/resources/scenarios/`에 JSON 파일을 하나 추가하고 서버를 다시 시작하면 된다(NFR-17).
파일 내용이 틀리면 서버가 어느 파일의 무엇이 틀렸는지 알려 주며 시작을 멈춘다.

```jsonc
{
  "id": "cafe",                 // 시나리오 ID (겹치면 안 됨)
  "title": "카페 주문",
  "subtitle": "5단계",          // 학습자 홈 목록의 한 줄 설명
  "order": 1,                   // 목록 순서
  "active": true,               // false면 목록에 안 나옴
  "defaultTargets": { "drink": "latte", ... },  // 과제 없이 연습할 때의 목표 (확인 단계 제외 모든 단계)
  "steps": [
    {
      "id": "drink",
      "type": "single-choice",  // single-choice | date-choice | time-choice | count | confirm(마지막에만)
      "label": "음료 고르기",    // 진행 표시 옆 이름
      "resultLabel": "음료",     // 결과 화면·강사 화면 이름
      "summaryLabel": "음료",    // 확인 화면·과제 배정 화면 항목 이름
      "question": "음료를 골라 주세요",
      "explain": "설명 다시 보기 문구",
      "hint": "힌트 문구. {target}은 과제 목표값 이름으로 바뀐다",
      "coach": { "title": "...", "body": "따라 하기 안내. {target} 사용 가능" },
      "layout": "row2",          // 선택지 배치: row2 | row3 | grid2
      "options": [ { "id": "latte", "title": "카페 라떼", "sub": "작은 설명", "summary": "확인 화면 표시(선택)" } ]
      // count 단계: "unit": "명", "min": 1, "max": 10, "start": 1
      // confirm 단계: "confirmLabel": "이대로 주문하기", "cancelLabel": "주문 취소하고 처음부터"
    }
  ]
}
```
