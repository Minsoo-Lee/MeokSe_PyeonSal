import { Navigate, Outlet, useLocation } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'

const SIGNUP_PATH = '/user/signup'
const PROJECT_PATH = '/projects'

/**
 * 로그인 안 된 상태로 보호된 라우트에 접근하면 /login으로 돌려보낸다.
 * loading 중(토큰은 있는데 /auth/me 응답을 기다리는 중)에는 잠깐 로딩 문구만 보여주고,
 * 섣불리 리다이렉트하지 않는다 (안 그러면 새로고침할 때마다 로그인 페이지가 깜빡임).
 *
 * 로그인은 됐지만 아직 닉네임을 안 정한 사람(user.nicknameSet === false)은 /user/signup으로
 * 보낸다. 지금 이미 /user/signup에 있다면 또 리다이렉트하면 무한루프가 나니까 그건 제외.
 *
 * 닉네임까지 정했지만 아직 볼 프로젝트를 안 고른 사람(user.project === null, 처음 가입한 사람)은
 * /projects로 보낸다. 순서는 닉네임 설정 -> 프로젝트 선택이라 닉네임 검사가 먼저다. 기존 사용자는
 * DB에서 project_id가 채워져 있어서 /auth/me가 project를 내려주므로 이 분기를 타지 않는다.
 */
export default function RequireAuth() {
  const { token, user, loading } = useAuth()
  const location = useLocation()

  if (loading) {
    return <p className="py-12 text-center text-sm text-stone-400">불러오는 중…</p>
  }

  if (!token) {
    return <Navigate to="/login" replace />
  }

  if (user && !user.nicknameSet && location.pathname !== SIGNUP_PATH) {
    return <Navigate to={SIGNUP_PATH} replace />
  }

  if (user && user.nicknameSet && !user.project && location.pathname !== PROJECT_PATH) {
    return <Navigate to={PROJECT_PATH} replace />
  }

  return <Outlet />
}
