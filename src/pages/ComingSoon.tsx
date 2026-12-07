import { Link } from 'react-router-dom'

/** 아직 만들지 않은 화면 자리. 화면을 만들 때 이 라우트를 실제 페이지로 바꾼다. */
export default function ComingSoon({ name }: { name: string }) {
  return (
    <main style={{ padding: 24 }}>
      <p>{name} (구현 예정)</p>
      <Link to="/home">홈으로</Link>
    </main>
  )
}
