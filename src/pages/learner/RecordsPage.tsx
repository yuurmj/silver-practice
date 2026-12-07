// 연습 기록 목록 (FR-RES-02, UC-10). Figma 시안 없음. 홈의 "지난 연습 기록 보기"에서 들어온다.
import { useEffect, useState } from 'react'
import { Navigate, useNavigate } from 'react-router-dom'
import TopBar from '../../components/layout/TopBar'
import Button from '../../components/ui/Button'
import { reportLoadError } from '../../lib/api'
import { getPracticeScenario, type PracticeScenario } from '../../lib/practice'
import { useRuns, type Run } from '../../lib/practiceRun'
import { useSession } from '../../lib/session'
import { useGoBack } from '../../lib/useGoBack'
import styles from './RecordsPage.module.css'

type RecordItem = {
  run: Run
  review: boolean
  /** 이어 할 수 있는 연습인지: 마지막으로 하던 연습만 이어 할 수 있다 */
  resumable: boolean
}

const dateFormat = new Intl.DateTimeFormat('ko-KR', {
  month: 'long',
  day: 'numeric',
  weekday: 'short',
  hour: 'numeric',
  minute: '2-digit',
})

export default function RecordsPage() {
  const navigate = useNavigate()
  const goBack = useGoBack()
  const learnerId = useSession((s) => s.learnerId)
  const runs = useRuns((s) => s.runs)
  const history = useRuns((s) => s.history)
  const [scenarios, setScenarios] = useState<Record<string, PracticeScenario>>({})

  // 이 학습자의 기록 키: "학습자:시나리오" 또는 "학습자:시나리오:review"
  const prefix = `${learnerId}:`
  const keys = [...new Set([...Object.keys(runs), ...Object.keys(history)])].filter((k) => k.startsWith(prefix))
  const scenarioIds = [...new Set(keys.map((k) => k.slice(prefix.length).split(':')[0]))].sort().join(',')

  useEffect(() => {
    if (!scenarioIds) return
    let cancelled = false
    Promise.all(scenarioIds.split(',').map((id) => getPracticeScenario(id))).then((list) => {
      if (cancelled) return
      setScenarios(Object.fromEntries(list.filter((sc): sc is PracticeScenario => sc !== null).map((sc) => [sc.id, sc])))
    }).catch(reportLoadError)
    return () => {
      cancelled = true
    }
  }, [scenarioIds])

  if (!learnerId) return <Navigate to="/" replace />

  // 끝냈거나 멈춘 연습만 (UC-10 사전 조건). 최신순
  const items: RecordItem[] = keys
    .flatMap((k) => {
      const review = k.endsWith(':review')
      const current = runs[k]
      return [
        ...(current ? [{ run: current, review, resumable: current.status !== 'completed' }] : []),
        ...(history[k] ?? []).map((run) => ({ run, review, resumable: false })),
      ]
    })
    .filter((item) => scenarios[item.run.scenarioId])
    .sort((a, b) => b.run.updatedAt - a.run.updatedAt)

  const modeLabel = (item: RecordItem) =>
    item.review ? '다시 연습' : item.run.mode === 'solo' ? '혼자 하기' : '따라 하기'

  const statusText = (item: RecordItem, scenario: PracticeScenario) => {
    if (item.run.status === 'completed') return '끝까지 해냈어요'
    const step = scenario.steps[item.run.index]
    return `‘${step?.label ?? ''}’에서 멈췄어요`
  }

  const open = (item: RecordItem) => {
    const id = item.run.scenarioId
    if (item.run.status === 'completed') {
      // 그때의 결과 화면 (FR-RES-01)
      navigate(`/${item.review ? 'review' : 'practice'}/${id}/result?at=${item.run.startedAt}`)
    } else if (item.resumable) {
      // 이어 하기 (UC-10 A3). 연습 화면이 이어서 할지 묻는다
      navigate(item.review ? `/review/${id}` : item.run.mode === 'solo' ? `/practice/${id}/solo` : `/practice/${id}`)
    }
  }

  return (
    <div className={styles.page}>
      <TopBar title="연습 기록" onBack={goBack} backLabel="이전" />

      <main className={styles.content}>
        {items.length === 0 ? (
          <div className={styles.empty}>
            <p className={styles.emptyTitle}>아직 연습 기록이 없어요</p>
            <p className={styles.emptyText}>연습을 끝내거나 멈추면 여기에 남아요.</p>
            <Button fullWidth onClick={() => navigate('/home')}>
              연습하러 가기
            </Button>
          </div>
        ) : (
          <ul className={styles.list}>
            {items.map((item) => {
              const scenario = scenarios[item.run.scenarioId]
              const action =
                item.run.status === 'completed' ? '결과 보기' : item.resumable ? '이어 하기' : null
              const body = (
                <>
                  <span className={styles.date}>{dateFormat.format(item.run.updatedAt)}</span>
                  <span className={styles.name}>
                    {scenario.name} · {modeLabel(item)}
                  </span>
                  <span className={item.run.status === 'completed' ? styles.done : styles.stopped}>
                    {item.run.status === 'completed' && <span aria-hidden="true">✓ </span>}
                    {statusText(item, scenario)}
                  </span>
                  {action && <span className={styles.action}>{action} →</span>}
                </>
              )
              return (
                <li key={`${item.review ? 'r' : 'p'}-${item.run.scenarioId}-${item.run.startedAt}`}>
                  {action ? (
                    <button type="button" className={styles.row} onClick={() => open(item)}>
                      {body}
                    </button>
                  ) : (
                    // 지난 중단 기록은 이어 할 수 없어서 보기만 한다
                    <div className={`${styles.row} ${styles.static}`}>{body}</div>
                  )}
                </li>
              )
            })}
          </ul>
        )}
      </main>
    </div>
  )
}
