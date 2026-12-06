import { useEffect, useState } from 'react'
import { instructorErrorMessage } from '../../lib/instructorApi'

type QueryResult<T> =
  | { data: T; error?: never }
  | { data?: never; error: string }

export default function useInstructorQuery<T>(load: () => Promise<T>) {
  const [revision, setRevision] = useState(0)
  const [result, setResult] = useState<{ load: typeof load; revision: number; value: QueryResult<T> }>()

  useEffect(() => {
    let mounted = true
    void load().then(
      (data) => { if (mounted) setResult({ load, revision, value: { data } }) },
      (error: unknown) => {
        if (mounted) setResult({ load, revision, value: { error: instructorErrorMessage(error) } })
      },
    )
    return () => { mounted = false }
  }, [load, revision])

  const current = result?.load === load && result.revision === revision ? result.value : undefined
  return { data: current?.data, error: current?.error, refresh: () => setRevision((previous) => previous + 1) }
}
