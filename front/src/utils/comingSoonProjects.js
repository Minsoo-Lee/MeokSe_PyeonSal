/**
 * 아직 영상이 제작 중이라 선택할 수 없게 막아둘 프로젝트 ID.
 * (3: 100만원으로 100일 살기) 메뉴 데이터를 올리고 공개할 때 이 목록에서 빼면 된다.
 * 프로젝트 선택 화면(ProjectSelectPage)과 헤더의 프로젝트 전환(ProjectSwitcher)이 같이 쓴다.
 */
export const COMING_SOON_PROJECT_IDS = [3]

export function isComingSoonProject(projectId) {
  return COMING_SOON_PROJECT_IDS.includes(projectId)
}
