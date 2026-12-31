import { notifyUnauthorized } from "@/lib/auth";

/** 처리 실패 문구 (E-04). 네트워크 오류나 JSON이 아닌 응답도 이 문구로 보여 줍니다 */
export const PROCESS_FAILED_MESSAGE = "처리하지 못했습니다. 아무것도 바뀌지 않았으니 다시 시도해 주세요";

/** 서버가 보낸 오류 (api-spec 1.5: code, message, fieldErrors, details) */
export class ApiError extends Error {
  constructor(status, body) {
    super(body.message);
    this.status = status;
    this.code = body.code;
    this.fieldErrors = body.fieldErrors || [];
    this.details = body.details || null;
  }
}

/**
 * 모든 API 호출이 거치는 fetch 함수. 실패 응답은 ApiError로 던집니다.
 * 로그인 토큰은 HttpOnly 쿠키라 브라우저가 같은 출처 요청에 자동으로 싣습니다(api-spec 1.3, architecture T-22).
 * 401 UNAUTHENTICATED(쿠키 없음·만료·위조·탈퇴)이면 로그인 화면으로 보냅니다(U-40).
 * 로그인 실패(LOGIN_FAILED)도 401이지만 코드가 달라 이동하지 않습니다.
 */
export async function request(path, method = "GET", body) {
  const options = { method, headers: { Accept: "application/json" }, cache: "no-store", credentials: "same-origin" };
  if (body !== undefined) {
    options.headers["Content-Type"] = "application/json";
    options.body = JSON.stringify(body);
  }

  let response;
  try {
    response = await fetch(`/api${path}`, options);
  } catch {
    throw new ApiError(0, { code: "PROCESS_FAILED", message: PROCESS_FAILED_MESSAGE });
  }

  let data = null;
  try {
    data = await response.json();
  } catch {
    data = null;
  }

  if (!response.ok) {
    if (response.status === 401 && data && data.code === "UNAUTHENTICATED") {
      notifyUnauthorized();
    }
    if (data && typeof data.code === "string") {
      throw new ApiError(response.status, data);
    }
    throw new ApiError(response.status, { code: "PROCESS_FAILED", message: PROCESS_FAILED_MESSAGE });
  }
  return data;
}

/** 4.1 회원가입. 로그인 쿠키는 주지 않으므로 로그인 화면으로 갑니다(U-41) */
export function signUp(form) {
  return request("/auth/signup", "POST", form);
}

/** 4.2 로그인. 서버가 HttpOnly 쿠키를 주고, 본문은 내 정보 { id, email, name } (api-spec API-7) */
export function login(email, password) {
  return request("/auth/login", "POST", { email, password });
}

/** 4.3 로그아웃. 서버가 로그인 쿠키를 지웁니다 */
export function logout() {
  return request("/auth/logout", "POST");
}

/** 4.4 내 정보. 새로 고친 뒤 로그인 여부와 이름 확인(U-40) */
export function getMe() {
  return request("/auth/me");
}

/** 6.1 내 업무 */
export function getMyTasks(includeDone) {
  return request(`/me/tasks?includeDone=${includeDone ? "true" : "false"}`);
}

/** 5.1 내 팀 목록. 왼쪽 메뉴에 씀 */
export function getMyTeams() {
  return request("/teams");
}

/** 5.3 팀 머리 */
export function getTeam(teamId) {
  return request(`/teams/${encodeURIComponent(teamId)}`);
}

/** 5.10 팀원 목록 (이번 단계는 담당자 선택 목록에만 씀) */
export function getMembers(teamId) {
  return request(`/teams/${encodeURIComponent(teamId)}/members`);
}

/** 6.2 팀 대시보드 */
export function getDashboard(teamId) {
  return request(`/teams/${encodeURIComponent(teamId)}/dashboard`);
}

/** 6.3 팀 업무 목록 */
export function getTeamTasks(teamId) {
  return request(`/teams/${encodeURIComponent(teamId)}/tasks`);
}

/** 6.4 업무 등록 */
export function createTask(teamId, task) {
  return request(`/teams/${encodeURIComponent(teamId)}/tasks`, "POST", task);
}

/** 6.5 업무 상세 */
export function getTask(taskId) {
  return request(`/tasks/${encodeURIComponent(taskId)}`);
}

/** 6.6 편집 시작 (잠금) */
export function acquireLock(taskId) {
  return request(`/tasks/${encodeURIComponent(taskId)}/lock`, "POST");
}

/** 6.7 편집 취소, 수정 중단시키기 */
export function releaseLock(taskId) {
  return request(`/tasks/${encodeURIComponent(taskId)}/lock`, "DELETE");
}

/** 6.8 업무 내용 수정 */
export function updateTask(taskId, content) {
  return request(`/tasks/${encodeURIComponent(taskId)}`, "PATCH", content);
}

/** 6.9 상태 변경 */
export function changeStatus(taskId, status) {
  return request(`/tasks/${encodeURIComponent(taskId)}/status`, "PATCH", { status });
}

/** 6.10 담당자 배정·변경·해제. null이면 해제 */
export function changeAssignee(taskId, assigneeId) {
  return request(`/tasks/${encodeURIComponent(taskId)}/assignee`, "PATCH", { assigneeId });
}

/** 6.11 업무 삭제 */
export function deleteTask(taskId) {
  return request(`/tasks/${encodeURIComponent(taskId)}`, "DELETE");
}
