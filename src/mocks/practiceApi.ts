import type { PracticeScenario } from '../lib/practice'

// 개발용 가짜 데이터. 시나리오는 데이터로 두어 새 시나리오를 코드 수정 없이 늘릴 수 있게 한다 (NFR-17).
// 백엔드가 붙으면 이 파일은 지운다.
const CAFE: PracticeScenario = {
  id: 'cafe',
  name: '카페 주문',
  task: '따뜻한 라떼 · 큰 크기 · 매장에서 마시기',
  steps: [
    {
      id: 'drink',
      kind: 'choice',
      label: '음료 고르기',
      question: '음료를 골라 주세요',
      layout: 'row2',
      options: [
        { id: 'americano', title: '아메리카노', sub: '진한 커피' },
        { id: 'latte', title: '카페 라떼', sub: '우유가 들어간 커피' },
      ],
      correctId: 'latte',
      hint: '카페 라떼를 누르면 아래 다음 버튼이 켜져요',
      summaryLabel: '음료',
      coach: { title: '음료 선택', body: '할 일에 적힌 카페 라떼를 눌러 주세요.' },
    },
    {
      id: 'temperature',
      kind: 'choice',
      label: '온도 고르기',
      question: '온도를 골라 주세요',
      layout: 'row2',
      options: [
        { id: 'hot', title: '따뜻하게', sub: 'HOT', summary: '따뜻하게 (HOT)' },
        { id: 'ice', title: '차갑게', sub: 'ICE', summary: '차갑게 (ICE)' },
      ],
      correctId: 'hot',
      hint: 'HOT을 누르면 아래 다음 버튼이 켜져요',
      summaryLabel: '온도',
      coach: { title: '온도 선택', body: '따뜻한 음료는 HOT이에요. 밝게 보이는 HOT을 눌러 주세요.' },
    },
    {
      id: 'size',
      kind: 'choice',
      label: '크기 고르기',
      question: '크기를 골라 주세요',
      layout: 'row3',
      options: [
        { id: 'regular', title: '보통', sub: '기본 컵' },
        { id: 'large', title: '큰 것', sub: '더 큰 컵' },
        { id: 'xlarge', title: '아주 큰 것', sub: '가장 큰 컵' },
      ],
      correctId: 'large',
      hint: '큰 것을 누르면 아래 다음 버튼이 켜져요',
      summaryLabel: '크기',
      coach: { title: '크기 선택', body: '할 일에 적힌 큰 크기를 눌러 주세요.' },
    },
    {
      id: 'place',
      kind: 'choice',
      label: '먹는 곳 고르기',
      question: '어디서 드실지 골라 주세요',
      layout: 'row2',
      options: [
        { id: 'dine-in', title: '매장', sub: '먹고 가요', summary: '매장에서 마시기' },
        { id: 'take-out', title: '포장', sub: '가져가요', summary: '포장해서 가져가기' },
      ],
      correctId: 'dine-in',
      hint: '매장을 누르면 아래 다음 버튼이 켜져요',
      summaryLabel: '먹는 곳',
      coach: { title: '먹는 곳 선택', body: '할 일에 적힌 매장에서 마시기를 눌러 주세요.' },
    },
    {
      id: 'confirm',
      kind: 'confirm',
      label: '주문 확인',
      question: '주문 내용을 확인해 주세요',
      confirmLabel: '이대로 주문하기',
      cancelLabel: '주문 취소하고 처음부터',
      coach: { title: '주문 확인', body: '내용이 할 일과 같은지 보고 눌러 주세요. 실제로 주문되지 않아요.' },
    },
  ],
}

const RESERVATION: PracticeScenario = {
  id: 'reservation',
  name: '식당 예약',
  task: '12월 4일 (목) · 오후 6시 · 2명 예약하기',
  steps: [
    {
      id: 'date',
      kind: 'choice',
      label: '날짜 고르기',
      question: '날짜를 골라 주세요',
      layout: 'row3',
      options: [
        { id: 'dec-3', title: '12월 3일', sub: '수요일', summary: '12월 3일 (수)' },
        { id: 'dec-4', title: '12월 4일', sub: '목요일', summary: '12월 4일 (목)' },
        { id: 'dec-5', title: '12월 5일', sub: '금요일', summary: '12월 5일 (금)' },
      ],
      correctId: 'dec-4',
      hint: '12월 4일을 누르면 아래 다음 버튼이 켜져요',
      summaryLabel: '날짜',
      coach: { title: '날짜 선택', body: '할 일에 적힌 12월 4일을 눌러 주세요.' },
    },
    {
      id: 'time',
      kind: 'choice',
      label: '시간 고르기',
      question: '시간을 골라 주세요',
      layout: 'grid2',
      options: [
        { id: '11', title: '오전 11시', sub: '점심 전' },
        { id: '12', title: '오후 12시', sub: '점심' },
        { id: '18', title: '오후 6시', sub: '저녁' },
        { id: '19', title: '오후 7시', sub: '저녁' },
      ],
      correctId: '18',
      hint: '오후 6시를 누르면 아래 다음 버튼이 켜져요',
      summaryLabel: '시간',
      coach: { title: '시간 선택', body: '할 일에 적힌 오후 6시를 눌러 주세요.' },
    },
    {
      id: 'people',
      kind: 'count',
      label: '인원 정하기',
      question: '몇 분이 가실지 정해 주세요',
      unit: '명',
      min: 1,
      max: 10,
      start: 1,
      target: 2,
      hint: '+ 버튼으로 2명을 맞추면 아래 다음 버튼이 켜져요',
      summaryLabel: '인원',
      coach: { title: '인원 선택', body: '2명이 될 때까지 + 를 눌러 주세요.' },
    },
    {
      id: 'confirm',
      kind: 'confirm',
      label: '예약 확인',
      question: '예약 내용을 확인해 주세요',
      confirmLabel: '이대로 예약하기',
      cancelLabel: '예약 취소하고 처음부터',
      coach: { title: '예약 확인', body: '내용이 할 일과 같은지 보고 눌러 주세요. 실제로 예약되지 않아요.' },
    },
  ],
}

const SCENARIO_DATA: Record<string, PracticeScenario> = {
  [CAFE.id]: CAFE,
  [RESERVATION.id]: RESERVATION,
}

export async function mockGetPracticeScenario(scenarioId: string): Promise<PracticeScenario | null> {
  return SCENARIO_DATA[scenarioId] ?? null
}
