import { Link, NavLink, Outlet } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import ProjectSwitcher from './ProjectSwitcher'
import UpdateBanner from './UpdateBanner'

const navLinkClass = ({ isActive }) =>
  [
    'whitespace-nowrap rounded-full px-3 py-2 text-sm font-medium transition-colors sm:px-4',
    isActive
      ? 'bg-orange-500 text-white'
      : 'text-stone-600 hover:bg-orange-100 hover:text-orange-700',
  ].join(' ')

export default function Layout() {
  const { user, logout } = useAuth()

  return (
    <div className="flex min-h-screen flex-col bg-stone-50">
      <header className="border-b border-stone-200 bg-white">
        <div className="mx-auto max-w-4xl px-4 sm:px-6">
          {/* 윗줄: 서비스 이름 / 현재 프로젝트 / 로그아웃 */}
          <div className="relative flex items-center gap-3 py-3">
            <Link to="/" className="shrink-0 transition hover:opacity-80">
              <p className="text-lg font-semibold leading-tight text-stone-900">먹세편살</p>
              <p className="text-xs text-stone-500">비공식 팬 페이지</p>
            </Link>

            {/* 현재 프로젝트 이름. 누르면 프로젝트 목록이 펼쳐져서 바로 바꿀 수 있다.
                가운데 칸이 flex-1이라 로그아웃 버튼은 항상 오른쪽에 붙는다. */}
            <ProjectSwitcher />

            {user && (
              <button
                type="button"
                onClick={logout}
                className="shrink-0 rounded-full px-3 py-1.5 text-xs font-medium text-stone-500 transition hover:bg-stone-100 hover:text-stone-700"
              >
                로그아웃
              </button>
            )}
          </div>

          {/* 아랫줄: 메뉴 탭 */}
          <nav className="-mx-3 flex items-center justify-center-safe gap-5 overflow-x-auto border-t border-stone-200 py-2 sm:gap-8">
            <NavLink to="/" end className={navLinkClass}>
              홈
            </NavLink>
            <NavLink to="/menus" className={navLinkClass}>
              일별 메뉴
            </NavLink>
            <NavLink to="/ingredients" className={navLinkClass}>
              재료 확인
            </NavLink>
            <NavLink to="/favorites" className={navLinkClass}>
              즐겨찾기
            </NavLink>
          </nav>
        </div>
      </header>

      <UpdateBanner />

      <main className="mx-auto w-full max-w-4xl flex-1 px-4 py-8 sm:px-6">
        {/* 프로젝트가 바뀌면 key가 바뀌어 페이지가 새로 마운트되므로, 각 페이지가 새 프로젝트의
            데이터를 다시 불러온다. */}
        <Outlet key={user?.project?.projectId ?? 'none'} />
      </main>

      {/* 유튜버(먹세편살)와의 협의에 따라, 이용자가 공식 사이트로 착각하지 않도록 항상 표기한다. */}
      <footer className="bg-stone-200 px-4 py-6 text-center text-xs leading-relaxed text-stone-600">
        <p>해당 사이트는 먹세편살 님의 팬이 만든 비공식 사이트입니다.</p>
        <p className="mt-1">
          문의·건의사항은{' '}
          <a
            href="https://forms.gle/Pa5GbkFThY42RVY77"
            target="_blank"
            rel="noopener noreferrer"
            className="underline underline-offset-2 hover:text-stone-800"
          >
            여기
          </a>
          로 남겨 주세요.
        </p>
      </footer>
    </div>
  )
}
