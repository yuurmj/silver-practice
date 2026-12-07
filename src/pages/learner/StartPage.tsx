// 연습 방법 고르기 (FR-SCN-02): 과제를 고른 뒤 따라 하기 / 혼자 하기 중 하나를 고른다.
// Figma 시안 없음. 홈의 "시작하기"와 "다른 연습"에서 들어온다.
import { useEffect, useState } from 'react'
import { Navigate, useLocation, useNavigate, useParams } from 'react-router-dom'
import TopBar from '../../components/layout/TopBar'
import TaskBanner from '../../components/practice/TaskBanner'
import { getLearnerHome } from '../../lib/learner'
import { getPracticeScenario, type PracticeScenario } from '../../lib/practice'
import { runKey, useRuns, type RunMode } from '../../lib/practiceRun'
import { useSession } from '../../lib/session'
import { useGoBack } from '../../lib/useGoBack'
import styles from './StartPage.module.css'

const MODES: { mode: RunMode; title: string; desc: string; path: (id: string) => string }[] = [
  {
    mode: 'follow',
    title: '따라 하기',
    desc: '눌러야 할 곳을 하나씩 알려 드려요. 처음이라면 이걸 먼저 해 보세요.',
    path: (id) => `/practice/${id}`,
  },
  {
    mode: 'solo',
    title: '혼자 하기',
    desc: '안내 없이 해 봐요. 막히면 힌트를 볼 수 있고, 끝나면 다시 연습할 단계를 알려 드려요.',
    path: (id) => `/practice/${id}/solo`,
  },
]

export default function StartPage() {
  const { scenarioId = '' } = useParams()
  const navigate = useNavigate()
  const goBack = useGoBack()
  /** 홈의 "선생님이 내 주신 연습"으로 들어왔는지. 연습 화면까지 넘겨서 과제의 수정 목표를 쓴다 */
  const assigned = Boolean((useLocation().state as { assigned?: boolean } | null)?.assigned)
  const learnerId = useSession((s) => s.learnerId)
  const runs = useRuns((s) => s.runs)
  const history = useRuns((s) => s.history)

  // undefined: 불러오는 중, null: 없는 시나리오
  const [scenario, setScenario] = useState<PracticeScenario | null | undefined>(undefined)

  useEffect(() => {
    let cancelled = false
    // 과제로 들어왔으면 과제의 할 일 문구가 보이도록 과제 목표로 불러온다
    const homeLoad = assigned && learnerId ? getLearnerHome(learnerId) : Promise.resolve(null)
    homeLoad
      .then((home) => {
        const assignmentId = home?.assignment?.scenarioId === scenarioId ? home.assignment.assignmentId : undefined
        return getPracticeScenario(scenarioId, assignmentId)
      })
      .then((data) => {
        if (!cancelled) setScenario(data)
      })
    return () => {
      cancelled = true
    }
  }, [scenarioId, assigned, learnerId])

  if (!learnerId) return <Navigate to="/" replace />
  if (scenario === null) return <Navigate to="/home" replace />
  if (!scenario) return null

  const key = runKey(learnerId, scenario.id)
  const current = runs[key]
  const all = [current, ...(history[key] ?? [])]
  // 따라 하기를 한 번도 끝내지 않았으면 따라 하기를, 끝냈으면 혼자 하기를 권한다
  const followDone = all.some((r) => r?.mode === 'follow' && r.status === 'completed')
  const recommended: RunMode = followDone ? 'solo' : 'follow'
  // 끝내지 않은 연습이 있으면 그 방식에 표시한다 (고르면 이어서 할지 묻는다)
  const unfinished = current && current.status !== 'completed' ? current.mode : null

  return (
    <div className={styles.page}>
      <TopBar title={scenario.name} onBack={goBack} backLabel="이전" />

      <main className={styles.content}>
        {/* 화면 제목은 위쪽 바의 시나리오 이름 하나. 본문은 질문으로 시작한다 */}
        <TaskBanner task={scenario.task} />
        <h2 className={styles.question}>어떻게 연습할까요?</h2>

        <ul className={styles.list}>
          {MODES.map((m) => (
            <li key={m.mode}>
              <button type="button" className={styles.option} onClick={() => navigate(m.path(scenario.id), { state: { assigned } })}>
                <span className={styles.optionHead}>
                  <span className={styles.optionTitle}>{m.title}</span>
                  {m.mode === recommended && <span className={styles.badge}>추천</span>}
                  {m.mode === unfinished && <span className={styles.badgeSoft}>하던 연습 있음</span>}
                </span>
                <span className={styles.optionDesc}>{m.desc}</span>
              </button>
            </li>
          ))}
        </ul>
      </main>
    </div>
  )
}
