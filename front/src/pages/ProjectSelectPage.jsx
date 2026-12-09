import { useEffect, useState } from 'react'
import { Navigate, useNavigate } from 'react-router-dom'
import { fetchProjects, selectProject } from '../api/project'
import { useAuth } from '../context/AuthContext'
import { isComingSoonProject } from '../utils/comingSoonProjects'

/**
 * 처음 가입한 사람이 닉네임 설정 다음에 보는 프로젝트 선택 화면.
 * 흐름: 구글 로그인 -> 닉네임 설정(/user/signup) -> 프로젝트 선택(/projects) -> 홈(/)
 *
 * RequireAuth가 user.project === null인 사람을 여기로 보낸다. 이미 프로젝트를 고른 사람이 주소로
 * 직접 들어오면 홈으로 돌려보낸다 - 프로젝트를 바꾸는 건 홈 상단의 프로젝트 버튼(ProjectSwitcher)이 맡는다.
 *
 * 닉네임 설정 화면처럼 Layout(상단 메뉴) 없이 단독으로 보여준다 - 프로젝트를 고르기 전에는
 * 메뉴 탭이 가리킬 데이터가 없기 때문.
 *
 * POST /project는 { projectId }만 돌려주므로, 헤더에 바로 이름이 보이도록 방금 고른
 * 프로젝트의 이름은 여기서 직접 로컬 user 상태에 반영한다.
 */
export default function ProjectSelectPage() {
  const { user, updateUser } = useAuth()
  const navigate = useNavigate()

  const [projects, setProjects] = useState([])
  const [loadState, setLoadState] = useState('loading') // 'loading' | 'error' | 'done'
  const [reloadKey, setReloadKey] = useState(0)
  const [pendingId, setPendingId] = useState(null)
  const [error, setError] = useState(null)

  useEffect(() => {
    let ignore = false
    setLoadState('loading')

    fetchProjects()
      .then((data) => {
        if (ignore) return
        setProjects(data)
        setLoadState('done')
      })
      .catch(() => {
        if (!ignore) setLoadState('error')
      })

    return () => {
      ignore = true
    }
  }, [reloadKey])

  async function handleSelect(project) {
    if (pendingId !== null) return

    setPendingId(project.projectId)
    setError(null)

    try {
      await selectProject(project.projectId)
      updateUser({ project: { projectId: project.projectId, name: project.name } })
      navigate('/', { replace: true })
    } catch {
      setError('프로젝트를 선택하지 못했어요. 잠시 후 다시 시도해주세요.')
      setPendingId(null)
    }
  }

  // 이미 프로젝트가 있는 사람은 홈으로. (방금 고른 직후에는 pendingId가 남아 있어서 여기를 안 탄다.)
  if (user?.project && pendingId === null) {
    return <Navigate to="/" replace />
  }

  return (
    <div className="flex min-h-screen flex-col bg-stone-50">
      <main className="mx-auto w-full max-w-md flex-1 px-4 pb-8 pt-14">
        <div className="text-center">
          <p className="text-lg font-semibold leading-tight text-stone-900">먹세편살</p>
          <p className="text-xs text-stone-500">비공식 팬 페이지</p>
        </div>

        <h1 className="mt-10 text-center text-xl font-bold text-stone-900">
          어떤 프로젝트를 볼까요?
        </h1>
        <p className="mt-1.5 text-center text-sm text-stone-500">
          나중에 상단에서 언제든 바꿀 수 있어요.
        </p>

        {loadState === 'loading' && (
          <p className="mt-10 text-center text-sm text-stone-400">불러오는 중…</p>
        )}

        {loadState === 'error' && (
          <div className="mt-10 text-center">
            <p className="text-sm text-red-500">프로젝트 목록을 불러오지 못했어요.</p>
            <button
              type="button"
              onClick={() => setReloadKey((k) => k + 1)}
              className="mt-3 rounded-full border border-stone-200 bg-white px-4 py-1.5 text-sm text-stone-600 transition hover:border-orange-200 hover:bg-orange-50"
            >
              다시 시도
            </button>
          </div>
        )}

        {loadState === 'done' && (
          <div className="mt-7 flex flex-col gap-3">
            {projects.map((project) => {
              const isPending = pendingId === project.projectId
              const isComingSoon = isComingSoonProject(project.projectId)

              return (
                <button
                  key={project.projectId}
                  type="button"
                  onClick={() => handleSelect(project)}
                  disabled={isComingSoon || pendingId !== null}
                  className={[
                    'flex w-full items-center justify-between gap-3 rounded-2xl border border-stone-200 bg-white px-5 py-5 text-left shadow-sm transition',
                    isComingSoon
                      ? 'cursor-not-allowed opacity-60'
                      : 'hover:border-orange-200 hover:bg-orange-50',
                    pendingId !== null && !isPending && !isComingSoon ? 'opacity-60' : '',
                  ].join(' ')}
                >
                  <span className="min-w-0 text-[17px] font-semibold text-stone-900">
                    {project.name}
                  </span>

                  {isComingSoon ? (
                    <span className="shrink-0 rounded-full border border-stone-200 bg-stone-100 px-2 py-0.5 text-[11px] font-semibold text-stone-500">
                      준비 중
                    </span>
                  ) : isPending ? (
                    <span className="shrink-0 text-xs text-stone-400">선택 중…</span>
                  ) : (
                    <span aria-hidden="true" className="shrink-0 text-lg text-orange-500">
                      ›
                    </span>
                  )}
                </button>
              )
            })}
          </div>
        )}

        {error && <p className="mt-4 text-center text-sm text-red-500">{error}</p>}
      </main>

      {/* 유튜버(먹세편살)와의 협의에 따라, 이용자가 공식 사이트로 착각하지 않도록 항상 표기한다. */}
      <footer className="bg-stone-200 px-4 py-6 text-center text-xs leading-relaxed text-stone-600">
        해당 사이트는 먹세편살 님의 팬이 만든 비공식 사이트입니다.
      </footer>
    </div>
  )
}
