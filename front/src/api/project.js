import { apiFetch } from './client'

/**
 * 선택할 수 있는 프로젝트(유튜브 재생목록) 목록.
 * 백엔드: GET /project
 * Response: [{ projectId, name }]
 */
export async function fetchProjects() {
  return apiFetch('/project')
}

/**
 * 지금 볼 프로젝트를 선택(전환)한다. 서버에서 users.project_id에 저장된다.
 * 백엔드: POST /project
 * Request Body: { projectId: number }
 * Response: { projectId: number } - 이름은 안 내려오므로, 호출한 쪽에서 방금 고른 프로젝트의
 * 이름을 AuthContext.updateUser로 로컬 user 상태에 직접 반영해줘야 한다.
 */
export async function selectProject(projectId) {
  return apiFetch('/project', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ projectId }),
  })
}
