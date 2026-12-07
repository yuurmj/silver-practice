# silver-practice API 초안

> 학습자 화면 기준 · 작성 정유림 · 2026-12-07
> 아직 **초안**이에요. 백엔드와 같이 고치는 문서예요. 필드 이름은 프런트 코드(`src/lib/*.ts`)와 맞춰 두었어요.

---

## 한눈에 보기

| 만드는 순서 | 메서드 | 주소 | 하는 일 | SRS |
| --- | --- | --- | --- | --- |
| 1 | POST | `/api/auth/login` | 로그인 | FR-ACC-02·04, NFR-12 |
| 1 | POST | `/api/auth/logout` | 로그아웃 | FR-ACC-06 |
| 1 | GET | `/api/auth/me` | 로그인 상태 확인 | |
| 2 | GET | `/api/scenarios/{scenarioId}` | 시나리오(단계·선택지) 가져오기 | NFR-17 |
| 3 | GET | `/api/learners/me/home` | 홈 화면 데이터 | SC-02 |
| 4 | POST | `/api/runs` | 연습 시작 | NFR-16 |
| 4 | PUT | `/api/runs/{runId}` | 연습 저장 (단계마다) | BR-08, NFR-13 |
| 4 | GET | `/api/runs/current` | 하던 연습 찾기 (이어 하기) | UC-10 |
| 4 | GET | `/api/runs` | 지난 연습 목록 | FR-RES-02 |
| 4 | GET | `/api/runs/{runId}` | 연습 한 건 | FR-RES-01 |
| 5 | GET | `/api/assignments/{assignmentId}` | 과제 목표 (강사 화면과 같이) | DR-01 |
| 6 | GET · PUT | `/api/learners/me/settings` | 글자 크기·도움말 시간 | NFR-04 |

**4번까지 만들면 학습자 화면 전체가 서버로 돌아가요.**

---

## 공통 규칙

| 항목 | 정한 것 |
| --- | --- |
| 주소 | 모두 `/api`로 시작 |
| 데이터 | JSON, UTF-8 |
| 시간 | 밀리초 숫자 (예: `1796540000000`). 프런트가 `Date.now()` 값으로 저장하고 있어요 |
| 로그인 유지 | 세션 쿠키 (Spring `HttpSession`, `JSESSIONID`). 토큰은 따로 안 만들어도 돼요. 브라우저를 닫으면 사라지게 둬요 |
| 로그인 안 했을 때 | `401`을 돌려주면 프런트가 로그인 화면으로 보내요 |

### 오류 응답

모양은 하나로 맞춰요.

```json
{ "error": "NOT_FOUND", "message": "시나리오를 찾을 수 없어요" }
```

| 상태 코드 | error | 언제 |
| --- | --- | --- |
| 400 | `BAD_REQUEST` | 입력 형식이 틀림 |
| 401 | `UNAUTHORIZED` | 로그인 안 함, 세션 끝남 |
| 401 | `INVALID_LOGIN` | 로그인 코드·PIN이 틀림 |
| 403 | `FORBIDDEN` | 다른 학습자의 기록에 접근 |
| 404 | `NOT_FOUND` | 없는 시나리오·과제·기록 |
| 409 | `CONFLICT` | 이미 끝난 연습을 바꾸려 함 |
| 423 | `LOCKED` | PIN 5번 틀려서 잠김 |

### 개발할 때 프런트와 서버 잇기

프런트는 5173, 서버는 8080 포트라서, 개발 중에는 Vite가 `/api` 요청을 서버로 넘겨요. 같은 주소로 보이니까 **CORS 설정도, 쿠키 문제도 없어요.** 이 설정은 이미 `vite.config.ts`에 넣어 뒀어요.

```ts
server: { proxy: { '/api': 'http://localhost:8080' } }
```

배포 방식(Spring이 프런트 파일까지 같이 내보낼지, nginx를 둘지)은 나중에 정해요.

---

## 1. 로그인

### POST `/api/auth/login` — 로그인

| 규칙 | 내용 |
| --- | --- |
| 로그인 코드 | 영문 대문자 2자리 + 숫자 4자리 (예: `KA2817`) |
| PIN | 숫자 4자리 |
| 잠금 | 같은 코드로 **연속 5번** 틀리면 **5분** 잠금 |
| 횟수 초기화 | 맞히면 지움. 잠금이 풀리면 처음부터 다시 셈 |
| 잠금 기준 | 학습자 계정이 아니라 **입력한 코드** 기준 (없는 코드도 잠김) |

**요청**

```json
{ "code": "KA2817", "pin": "1234" }
```

**응답**

| 상황 | 상태 코드 | 응답 본문 | 프런트가 하는 일 |
| --- | --- | --- | --- |
| 성공 | 200 + 세션 쿠키 | `{ "learnerId": "learner-1", "name": "김순자" }` | 홈으로 이동 |
| 틀림 | 401 | `{ "error": "INVALID_LOGIN", "failedCount": 2 }` | "2번 틀렸어요" 안내 |
| 잠김 | 423 | `{ "error": "LOCKED", "lockedUntil": 1796542340000 }` | 남은 시간 안내 |

### POST `/api/auth/logout` — 로그아웃

세션만 끝내요. 응답 `204`. 연습 기록과 설정은 지우지 않아요.

### GET `/api/auth/me` — 로그인 상태 확인

새로고침했을 때 아직 로그인 상태인지 확인해요.

| 상황 | 상태 코드 | 응답 본문 |
| --- | --- | --- |
| 로그인 중 | 200 | `{ "learnerId": "learner-1", "name": "김순자" }` |
| 아님 | 401 | |

---

## 2. 시나리오

### GET `/api/scenarios/{scenarioId}` — 시나리오 가져오기

시나리오는 **코드가 아니라 데이터**예요 (NFR-17). 새 상황을 추가할 때 DB(또는 JSON 파일)에 넣기만 하면 돼요.
지금 쓰는 데이터 전체(카페 5단계, 예약 4단계)는 `src/mocks/practiceApi.ts`에 있어요. **그대로 옮기면 돼요.**

**응답 예시** (카페, 단계 일부만)

```json
{
  "id": "cafe",
  "name": "카페 주문",
  "task": "따뜻한 라떼 · 큰 크기 · 매장에서 마시기",
  "steps": [
    {
      "id": "drink",
      "kind": "choice",
      "label": "음료 고르기",
      "resultLabel": "음료",
      "summaryLabel": "음료",
      "question": "음료를 골라 주세요",
      "explain": "음료 종류를 고르는 단계예요. 할 일에 적힌 음료를 찾아 눌러 주세요.",
      "layout": "row2",
      "options": [
        { "id": "americano", "title": "아메리카노", "sub": "진한 커피" },
        { "id": "latte", "title": "카페 라떼", "sub": "우유가 들어간 커피" }
      ],
      "correctId": "latte",
      "hint": "카페 라떼를 누르면 아래 다음 버튼이 켜져요",
      "coach": { "title": "음료 선택", "body": "할 일에 적힌 카페 라떼를 눌러 주세요." }
    },
    {
      "id": "confirm",
      "kind": "confirm",
      "label": "주문 확인",
      "confirmLabel": "이대로 주문하기",
      "cancelLabel": "주문 취소하고 처음부터"
    }
  ]
}
```

**단계 종류 (`kind`)**

| kind | 화면 | 정답 필드 | 이 종류만 있는 필드 |
| --- | --- | --- | --- |
| `choice` | 여러 칸 중 하나 고르기 | `correctId` | `layout`, `options`, `hint`, `summaryLabel` |
| `count` | +/− 로 숫자 맞추기 (예: 인원) | `target` | `unit`, `min`, `max`, `start`, `hint`, `summaryLabel` |
| `confirm` | 마지막 확인 | 없음 (앞 단계 값을 모아서 판정) | `confirmLabel`, `cancelLabel` |

**모든 단계에 있는 필드**

| 필드 | 뜻 | 예시 |
| --- | --- | --- |
| `id` | 단계 id | `drink` |
| `label` | 진행 표시 옆 이름 | 음료 고르기 |
| `resultLabel` | 결과 화면의 줄 이름 | 음료 |
| `question` | 화면 큰 제목 | 음료를 골라 주세요 |
| `explain` | "설명 다시 보기" 문구 (정답 위치는 안 알려 줌) | 음료 종류를 고르는 단계예요… |
| `coach` | 따라 하기·힌트 말풍선 `{ title, body }` | 음료 선택 / 카페 라떼를 눌러 주세요 |

**선택지 (`options`) 필드**: `id`, `title`(큰 글자), `sub`(작은 설명), `summary`(확인 화면에 보일 말, 없으면 title)
**`layout`**: `row2`(한 줄 2칸) · `row3`(한 줄 3칸) · `grid2`(2×2)

> 💡 맞았는지 판정은 **프런트에서** 해요. 누를 때마다 바로 안내를 보여 줘야 해서 서버를 거치지 않아요.

---

## 3. 학습자 홈

### GET `/api/learners/me/home` — 홈 화면 데이터

**응답 예시**

```json
{
  "name": "김순자",
  "assignment": {
    "assignmentId": "asg-1",
    "scenarioId": "cafe",
    "title": "카페 주문 연습",
    "summaryLines": ["따뜻한 라떼 · 큰 크기", "매장에서 마시기"],
    "editGoal": {
      "stepId": "temperature",
      "value": "ice",
      "instruction": "온도를 차가운 것(ICE)으로 바꿔 주세요."
    }
  },
  "otherScenarios": [
    { "id": "cafe", "title": "카페 주문 연습", "subtitle": "5단계" },
    { "id": "reservation", "title": "예약 연습", "subtitle": "날짜 · 시간 · 인원" }
  ]
}
```

| 필드 | 뜻 |
| --- | --- |
| `assignment` | 선생님이 내 준 과제. 없으면 `null`. 여러 개면 가장 최근 것 하나 |
| `assignment.assignmentId` | **새로 추가한 필드.** 어떤 과제로 연습했는지 기록에 남기려고 |
| `assignment.summaryLines` | 홈 카드에 보이는 목표 요약 (한 줄씩) |
| `assignment.editGoal` | 수정 목표 (FR-EDT-07). 확인 화면에서 이 단계를 바꾸라고 지시해요. 없으면 `null` |
| `otherScenarios` | "다른 연습" 목록 |

> 💡 홈의 "다시 연습할 단계"는 이 API에 넣지 않아요. 프런트가 연습 기록(4장)으로 계산해요.

---

## 4. 연습 기록

연습 한 번 = **Run** 하나.
서버는 **Run을 통째로 받아 저장했다가 돌려주기만** 하면 돼요. 단계마다 쪼개 보내는 것보다 단순하고, 새로고침 복구와 이어 하기가 그대로 돼요. JSON 컬럼 하나로 저장해도 괜찮아요.

### Run 모양

```json
{
  "runId": "run-123",
  "learnerId": "learner-1",
  "scenarioId": "cafe",
  "assignmentId": "asg-1",
  "mode": "solo",
  "status": "completed",
  "index": 4,
  "answers": { "drink": "latte", "temperature": "hot", "size": "large", "place": "dine-in" },
  "attempts": {
    "temperature": {
      "submissions": [
        { "value": "ice", "correct": false },
        { "value": "ice", "correct": false },
        { "value": "hot", "correct": true }
      ],
      "errors": 2,
      "hints": 0,
      "replays": 1,
      "elapsedMs": 18400
    }
  },
  "reviewStepIds": null,
  "prefill": null,
  "startIndex": null,
  "editGoal": null,
  "startedAt": 1796540000000,
  "updatedAt": 1796540090000
}
```

**서버가 알아야 하는 필드**

| 필드 | 값 | 뜻 |
| --- | --- | --- |
| `mode` | `follow` / `solo` | 따라 하기 / 혼자 하기 |
| `status` | `in_progress` / `aborted` / `completed` | 하는 중 / 그만둠 / 끝냄 |
| `index` | 숫자 | 지금 단계 위치 (이어 하기용) |
| `answers` | 단계 id → 값 | 고른 값. choice는 선택지 id, count는 숫자 |
| `attempts` | 단계 id → 기록 | 단계별 수행 기록 (BR-08). **강사 화면이 이 값을 읽어요** |
| `reviewStepIds` · `prefill` · `startIndex` | | 부분 복습일 때만 (고른 단계, 미리 채운 값, 첫 단계) |
| `editGoal` | | 과제의 수정 목표로 시작했을 때만 |

**단계별 기록 (`attempts.단계id`)**

| 필드 | 뜻 | 규칙 |
| --- | --- | --- |
| `submissions` | 다음을 누를 때마다 낸 값과 맞았는지 | |
| `errors` | 틀린 횟수 | 다음/확인을 눌렀을 때만 셈. 고르기만 바꾼 건 안 셈 (BR-01·02) |
| `hints` | 힌트 본 횟수 | 혼자 하기에만 있음 |
| `replays` | 설명 다시 본 횟수 | 힌트와 따로 셈 (BR-04) |
| `elapsedMs` | 머문 시간 | 학습자에게는 안 보여 줌, 강사용 (BR-07) |

> 💡 이 밖에 프런트만 쓰는 필드(`editing`, `editFrom`, `guideClosed`, `guideOff`, `stepEnteredAt`)도 같이 보내요. 서버는 **해석하지 말고 그대로 저장**만 해 주세요.

### POST `/api/runs` — 연습 시작

**요청**

```json
{ "scenarioId": "cafe", "mode": "solo", "assignmentId": "asg-1", "review": null }
```

부분 복습이면 `review`에 이렇게 넣어요.

```json
{ "reviewStepIds": ["temperature", "confirm"], "prefill": { "drink": "latte" }, "startIndex": 1 }
```

**응답** `201` + 새 Run 전체

> ⚠️ 같은 학습자 · 같은 시나리오 · 같은 종류(전체/부분 복습)에 `in_progress` Run이 있으면, 그걸 `aborted`로 바꾸고 새로 만들어요. **이전 기록은 지우지 않아요** (NFR-16).

### PUT `/api/runs/{runId}` — 연습 저장

프런트가 단계를 넘길 때, 힌트·설명을 볼 때, 그만할 때, 끝냈을 때 Run 전체를 보내요.

| 상황 | 상태 코드 |
| --- | --- |
| 저장됨 | 200 + 저장된 Run |
| 다른 학습자의 Run | 403 |
| 이미 끝난(`completed`) Run | 409 |

### GET `/api/runs/current` — 하던 연습 찾기

| 쿼리 | 예시 | 뜻 |
| --- | --- | --- |
| `scenarioId` | `cafe` | 시나리오 |
| `kind` | `full` / `review` | 전체 연습 / 부분 복습 |

`in_progress` Run이 있으면 `200` + Run, 없으면 `204`. 연습 화면에 들어올 때 "하던 연습이 있어요" 창을 띄울지 정해요.

### GET `/api/runs` — 지난 연습 목록

| 쿼리 | 예시 | 뜻 |
| --- | --- | --- |
| `scenarioId` | `cafe` | 빼면 전체 |
| `limit` | `50` | 최대 개수 |

`startedAt` 최신순. 연습 기록 화면, 지난 결과, 홈의 "다시 연습할 단계" 계산에 써요.

### GET `/api/runs/{runId}` — 연습 한 건

결과 화면에서 지난 결과를 다시 볼 때 써요.

---

## 5. 과제와 정답 위치 (DR-01) — 강사 화면과 같이 정하기

> ⚠️ **정해야 할 것.** SRS DR-01은 정답을 시나리오가 아니라 **과제** 쪽에 두라고 해요. 같은 카페 시나리오라도 선생님마다 "차가운 아메리카노"처럼 다른 목표를 줄 수 있어야 해서요.

**제안**

1. 시나리오의 `correctId`·`target`은 **기본 목표**로 남겨요. 과제 없이 "다른 연습"에서 시작하면 이 값을 써요 (FR-SCN-04).
2. 과제에 목표를 따로 둬요.
3. 프런트는 과제로 시작하면 과제의 `targets`와 `task`로 덮어써요.
4. 강사의 과제 배정 화면(SC-09)이 `targets`를 고르는 화면이 돼요.

### GET `/api/assignments/{assignmentId}` — 과제 목표

```json
{
  "assignmentId": "asg-1",
  "scenarioId": "cafe",
  "task": "차가운 아메리카노 · 보통 · 포장",
  "targets": { "drink": "americano", "temperature": "ice", "size": "regular", "place": "take-out" },
  "editGoal": null
}
```

---

## 6. 설정 (우선순위 낮음)

### GET · PUT `/api/learners/me/settings`

```json
{ "textSize": "large", "idleSeconds": 60 }
```

| 필드 | 값 |
| --- | --- |
| `textSize` | `normal`(18px) / `large`(24px) / `xlarge`(32px) |
| `idleSeconds` | `30` / `60` / `90` / `0`(안 함) — 아무것도 안 누를 때 도움말을 보여 주는 시간 |

지금은 브라우저에만 저장해요. 서버에 두면 다른 기기에서도 글자 크기가 유지돼요. 나중에 해도 돼요.

---

## 7. 강사 화면과 겹치는 데이터

| 학습자 화면 | 강사 화면 | 메모 |
| --- | --- | --- |
| 홈의 과제 (`assignment`) | 과제 배정 (SC-09) | 학습자에게 시나리오 + 목표(`targets`) + 수정 목표(`editGoal`)를 줘요 |
| 연습 기록 (`attempts`) | 학습자 기록 보기 (FR-INS-05) | 단계별 오류·힌트·설명·시간. 강사용 조회 API는 따로 정해요 |
| 로그인 코드·PIN | 학습자 등록 | 코드 형식 `AA0000` |

---

## 8. 정해야 할 것

- [ ] DB 종류 (H2로 시작해서 MySQL/PostgreSQL로?)
- [ ] 세션 쿠키로 괜찮은지 (vs JWT)
- [ ] 과제가 여러 개일 때 홈에 몇 개 보여 줄지
- [ ] DR-01 `targets` 구조 확정
- [ ] 배포 방식

---

## 참고: 프런트 코드 위치

| 내용 | 파일 |
| --- | --- |
| 로그인 | `src/lib/auth.ts` |
| 홈 | `src/lib/learner.ts` |
| 시나리오 타입 | `src/lib/practice.ts` |
| 시나리오 데이터 (카페·예약 전체) | `src/mocks/practiceApi.ts` |
| 연습 기록 타입 | `src/lib/practiceRun.ts` |
| 설정 | `src/lib/settings.ts` |

API가 생기면 프런트는 `src/lib/*.ts`에서 가짜 데이터를 부르는 곳만 `fetch('/api/...')`로 바꿔요. 화면 코드는 그대로예요.
