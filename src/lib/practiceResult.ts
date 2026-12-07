import { answerSummary, targetAnswer, type Answer, type PracticeScenario } from './practice'
import type { ReviewSetup, Run } from './practiceRun'

/** 결과 화면의 한 줄: 단계 하나의 결과 */
export type StepResult = {
  stepId: string
  /** 줄 이름 (예: 음료, 포장, 주문 확인) */
  rowLabel: string
  /** 안내 줄에 쓰는 단계 이름 (예: 온도 고르기) */
  stepLabel: string
  /** "성공", "2번 다시 선택", "힌트 1번" 같은 말. 둘 다 있으면 두 개 */
  parts: string[]
  /** 다시 연습할 단계로 뽑혔는지 (BR-03) */
  reviewTarget: boolean
  /** 오류도 힌트도 없이 한 번에 해낸 단계 */
  success: boolean
}

/** 오류 2회 이상이거나 힌트 1회 이상이면 다시 연습할 단계. 따라 하기 결과는 쓰지 않는다 (BR-03, BR-06) */
export function isReviewTarget(mode: Run['mode'], errors: number, hints: number): boolean {
  return mode === 'solo' && (errors >= 2 || hints >= 1)
}

/** 연습 기록을 결과 화면에 보일 줄로 바꾼다. 소요 시간은 학습자 화면에 보이지 않는다 (BR-07). */
export function summarizeRun(scenario: PracticeScenario, run: Run): StepResult[] {
  // 부분 복습이면 다시 연습한 단계만 보여 준다
  const steps = run.reviewStepIds ? scenario.steps.filter((st) => run.reviewStepIds?.includes(st.id)) : scenario.steps
  return steps.map((step) => {
    const attempt = run.attempts[step.id]
    const errors = attempt?.errors ?? 0
    const hints = attempt?.hints ?? 0
    const parts = [
      ...(errors > 0 ? [`${errors}번 다시 선택`] : []),
      ...(hints > 0 ? [`힌트 ${hints}번`] : []),
    ]
    return {
      stepId: step.id,
      rowLabel: step.resultLabel,
      stepLabel: step.label,
      parts: parts.length > 0 ? parts : ['성공'],
      success: parts.length === 0,
      reviewTarget: isReviewTarget(run.mode, errors, hints),
    }
  })
}

/** 결과로 보여 줄 연습: 방금 끝낸 연습, 아니면 지난 연습 중 가장 최근에 완료한 것 */
export function pickResultRun(current: Run | undefined, history: Run[] | undefined): Run | undefined {
  if (current?.status === 'completed') return current
  return [...(history ?? [])].reverse().find((run) => run.status === 'completed')
}

/** 지금 다시 연습할 단계 하나와 뽑힌 이유 */
export type ReviewTarget = {
  stepId: string
  label: string
  /** 예: "오답 2번", "힌트 1번", "오답 2번 · 힌트 1번" */
  reason: string
  /** 뽑힌 뒤 오류·힌트 없이 이어서 해낸 횟수. 2가 되면 빠진다 (BR-05) */
  streak: number
}

/** 이유 문구: 뽑힌 연습의 오답·힌트 횟수 */
function reasonText(errors: number, hints: number): string {
  return [...(errors >= 2 ? [`오답 ${errors}번`] : []), ...(hints >= 1 ? [`힌트 ${hints}번`] : [])].join(' · ')
}

/**
 * 지난 연습 기록 전체에서 지금 다시 연습할 단계를 계산한다.
 * - 끝낸 혼자 하기 연습과 부분 복습만 쓴다. 따라 하기는 쓰지 않는다 (BR-06, BR-09).
 * - 오류 2회 이상 또는 힌트 1회 이상이면 뽑는다 (BR-03).
 * - 뽑힌 단계를 오류·힌트 없이 2번 연속 해내면 뺀다. 중간에 오류나 힌트가 있으면 다시 0부터 센다 (BR-05, BR-09).
 */
export function collectReviewTargets(scenario: PracticeScenario, runs: Run[]): ReviewTarget[] {
  const done = runs
    .filter((r) => r.status === 'completed' && r.mode === 'solo' && r.scenarioId === scenario.id)
    .sort((a, b) => a.updatedAt - b.updatedAt)
  const targets = new Map<string, { reason: string; streak: number }>()
  for (const run of done) {
    const performed = run.reviewStepIds ?? scenario.steps.map((st) => st.id)
    for (const stepId of performed) {
      const attempt = run.attempts[stepId]
      const errors = attempt?.errors ?? 0
      const hints = attempt?.hints ?? 0
      if (isReviewTarget('solo', errors, hints)) {
        targets.set(stepId, { reason: reasonText(errors, hints), streak: 0 })
        continue
      }
      const current = targets.get(stepId)
      if (!current) continue
      if (errors === 0 && hints === 0) {
        if (current.streak + 1 >= 2) targets.delete(stepId)
        else targets.set(stepId, { ...current, streak: current.streak + 1 })
      } else {
        targets.set(stepId, { ...current, streak: 0 })
      }
    }
  }
  return scenario.steps.flatMap((st) => {
    const t = targets.get(st.id)
    return t ? [{ stepId: st.id, label: st.label, reason: t.reason, streak: t.streak }] : []
  })
}

/** 한 번의 부분 복습에 넣을 수 있는 단계 수 (BR-10) */
export const MAX_REVIEW_STEPS = 3

/** 고른 단계로 부분 복습을 구성한다: 시나리오 순서대로, 고르지 않은 단계는 과제 목표값으로 미리 채운다 (FR-REV-03·04, BR-10) */
export function buildReviewSetup(scenario: PracticeScenario, selected: string[]): ReviewSetup {
  const reviewStepIds = scenario.steps.filter((st) => selected.includes(st.id)).map((st) => st.id)
  const prefill: Record<string, Answer> = {}
  for (const st of scenario.steps) {
    if (reviewStepIds.includes(st.id)) continue
    const value = targetAnswer(st)
    if (value !== undefined) prefill[st.id] = value
  }
  const startIndex = scenario.steps.findIndex((st) => st.id === reviewStepIds[0])
  return { reviewStepIds, prefill, startIndex: Math.max(startIndex, 0) }
}

/** 한글 받침이 있는지 (조사 은/는, 로/으로 고르기). 괄호 안 글자는 빼고 본다 */
function lastHangul(word: string): { has: boolean; isRieul: boolean } | null {
  const plain = word.replace(/\s*\([^)]*\)\s*$/, '').trim()
  const ch = plain.charCodeAt(plain.length - 1)
  if (Number.isNaN(ch)) return null
  if (ch < 0xac00 || ch > 0xd7a3) {
    // 숫자로 끝나면 읽는 소리로 받침을 정한다 (예: 2명)
    return null
  }
  const jong = (ch - 0xac00) % 28
  return { has: jong !== 0, isRieul: jong === 8 }
}

/** 은/는 고르기 (예: 주문 확인은, 온도 고르기는) */
export const topicParticle = (word: string) => (lastHangul(word)?.has ? '은' : '는')
const topic = (word: string) => word + topicParticle(word)
const toward = (word: string) => {
  const info = lastHangul(word)
  return word + (info?.has && !info.isRieul ? '으로' : '로')
}

/**
 * 부분 복습 안내 문구: 지금 단계보다 앞에서 미리 채운 값을 알려 준다.
 * 예: "음료는 카페 라떼로 미리 정해 두었어요."
 */
export function prefillSentence(scenario: PracticeScenario, run: Run, index: number): string {
  const parts = scenario.steps.slice(0, index).flatMap((st) => {
    if (st.kind === 'confirm' || run.reviewStepIds?.includes(st.id) || run.prefill?.[st.id] === undefined) return []
    return [`${topic(st.summaryLabel)} ${toward(answerSummary(st, run.prefill[st.id]))}`]
  })
  return parts.length > 0 ? `${parts.join(', ')} 미리 정해 두었어요.` : ''
}
