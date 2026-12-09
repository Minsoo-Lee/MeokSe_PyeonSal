import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { fetchProjects, selectProject } from '../api/project'
import { useAuth } from '../context/AuthContext'
import { isComingSoonProject } from '../utils/comingSoonProjects'

/**
 * 헤더 가운데의 "현재 프로젝트" 버튼. 누르면 프로젝트 목록이 아래로 펼쳐지고, 하나를 고르면
 * POST /project로 서버에 저장한 뒤 홈(/)으로 이동한다.
 *
 * - 목록(GET /project)은 처음 펼칠 때 한 번만 불러온다.
 * - 펼친 목록은 바깥을 누르거나 Esc를 누르면 닫힌다.
 * - 목록 패널은 가장 가까운 relative 조상(Layout 헤더의 윗줄)을 기준으로 가운데에 놓인다.
 *   그래서 화면이 좁아도 패널이 화면 밖으로 나가지 않는다.
 * - POST /project는 { projectId }만 돌려주므로, 헤더 이름은 방금 고른 프로젝트의 이름으로
 *   AuthContext.updateUser를 통해 로컬 user 상태에 직접 반영한다.
 */
export default function ProjectSwitcher() {
  const { user, updateUser } = useAuth()
  const navigate = useNavigate()
  const rootRef = useRef(null)

  const [open, setOpen] = useState(false)
  const [projects, setProjects] = useState([])
  const [loadState, setLoadState] = useState('idle') // 'idle' | 'loading' | 'error' | 'done'
  const [pendingId, setPendingId] = useState(null)
  const [error, setError] = useState(null)

  const current = user?.project ?? null

  useEffect(() => {
    if (!open) return

    function handlePointerDown(e) {
      if (rootRef.current && !rootRef.current.contains(e.target)) setOpen(false)
    }
    function handleKeyDown(e) {
      if (e.key === 'Escape') setOpen(false)
    }

    document.addEventListener('pointerdown', handlePointerDown)
    document.addEventListener('keydown', handleKeyDown)
    return () => {
      document.removeEventListener('pointerdown', handlePointerDown)
      document.removeEventListener('keydown', handleKeyDown)
    }
  }, [open])

  function loadProjects() {
    setLoadState('loading')
    fetchProjects()
      .then((data) => {
        setProjects(data)
        setLoadState('done')
      })
      .catch(() => setLoadState('error'))
  }

  function handleToggle() {
    const next = !open
    setOpen(next)
    setError(null)
    if (next && loadState !== 'done' && loadState !== 'loading') loadProjects()
  }

  async function handleSelect(project) {
    if (pendingId !== null) return

    // 지금 보고 있는 프로젝트를 다시 누르면 서버 호출 없이 닫기만 한다.
    if (project.projectId === current?.projectId) {
      setOpen(false)
      return
    }

    setPendingId(project.projectId)
    setError(null)

    try {
      await selectProject(project.projectId)
      updateUser({ project: { projectId: project.projectId, name: project.name } })
      setOpen(false)
      navigate('/')
    } catch {
      setError('프로젝트를 바꾸지 못했어요. 잠시 후 다시 시도해주세요.')
    } finally {
      setPendingId(null)
    }
  }

  return (
    <div ref={rootRef} className="flex min-w-0 flex-1 justify-center">
      <button
        type="button"
        onClick={handleToggle}
        aria-haspopup="true"
        aria-expanded={open}
        aria-label="프로젝트 전환"
        className="flex min-w-0 max-w-full items-center gap-1 rounded-full border border-stone-200 px-3 py-1.5 text-sm font-semibold text-orange-600 transition hover:border-orange-200 hover:bg-orange-50"
      >
        <span className="truncate">{current?.name ?? '프로젝트 선택'}</span>
        <span
          aria-hidden="true"
          className={`shrink-0 text-xs transition-transform ${open ? 'rotate-180' : ''}`}
        >
          ▾
        </span>
      </button>

      {open && (
        <div className="absolute left-1/2 top-full z-30 mt-1 w-[min(20rem,calc(100vw_-_2rem))] -translate-x-1/2 overflow-hidden rounded-2xl border border-stone-200 bg-white py-1.5 shadow-lg">
          {loadState === 'loading' && (
            <p className="px-4 py-3 text-center text-sm text-stone-400">불러오는 중…</p>
          )}

          {loadState === 'error' && (
            <div className="px-4 py-3 text-center">
              <p className="text-sm text-red-500">프로젝트 목록을 불러오지 못했어요.</p>
              <button
                type="button"
                onClick={loadProjects}
                className="mt-2 rounded-full border border-stone-200 px-3 py-1 text-xs text-stone-600 transition hover:border-orange-200 hover:bg-orange-50"
              >
                다시 시도
              </button>
            </div>
          )}

          {loadState === 'done' && (
            <ul>
              {projects.map((project) => {
                const isCurrent = project.projectId === current?.projectId
                const isPending = pendingId === project.projectId
                const isComingSoon = isComingSoonProject(project.projectId)

                return (
                  <li key={project.projectId}>
                    <button
                      type="button"
                      onClick={() => handleSelect(project)}
                      disabled={isComingSoon || pendingId !== null}
                      aria-current={isCurrent ? 'true' : undefined}
                      className={[
                        'flex w-full items-center justify-between gap-3 px-4 py-3 text-left text-sm transition',
                        isCurrent ? 'bg-orange-50 font-semibold text-orange-600' : 'text-stone-700',
                        isComingSoon
                          ? 'cursor-not-allowed text-stone-400'
                          : 'hover:bg-orange-50 disabled:hover:bg-transparent',
                      ].join(' ')}
                    >
                      <span className="min-w-0 truncate">{project.name}</span>

                      {isComingSoon ? (
                        <span className="shrink-0 rounded-full border border-stone-200 bg-stone-100 px-2 py-0.5 text-[11px] font-semibold text-stone-500">
                          준비 중
                        </span>
                      ) : isPending ? (
                        <span className="shrink-0 text-xs text-stone-400">바꾸는 중…</span>
                      ) : isCurrent ? (
                        <span aria-hidden="true" className="shrink-0 text-orange-500">
                          ✓
                        </span>
                      ) : null}
                    </button>
                  </li>
                )
              })}
            </ul>
          )}

          {error && <p className="px-4 pb-2 pt-1 text-center text-xs text-red-500">{error}</p>}
        </div>
      )}
    </div>
  )
}
