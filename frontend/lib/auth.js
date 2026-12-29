import { useSyncExternalStore } from "react";

/**
 * 로그인 상태 (ui-spec U-40). 토큰은 서버가 준 HttpOnly 쿠키에 있어 화면 JS는 볼 수 없습니다.
 * 여기에는 내 정보만 둡니다: undefined = 아직 확인 전, null = 로그인 안 함, { id, email, name } = 로그인함.
 * 새로 고치면 다시 확인 전이 되고, 공통 틀이 GET /api/auth/me로 확인합니다.
 */
let currentUser;
let unauthorizedHandler = null;
const listeners = new Set();

function emit() {
  for (const listener of listeners) {
    listener();
  }
}

export function getCurrentUser() {
  return currentUser;
}

/** 로그인 성공(4.2)이나 내 정보 확인(4.4) */
export function setCurrentUser(user) {
  currentUser = user;
  emit();
}

/** 로그아웃, 인증 실패 */
export function clearCurrentUser() {
  currentUser = null;
  emit();
}

function subscribe(listener) {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

/** 서버에서 그릴 때는 아직 확인 전입니다 */
function getServerUser() {
  return undefined;
}

/** 화면에서 로그인 상태를 읽고, 바뀌면 다시 그립니다 */
export function useCurrentUser() {
  return useSyncExternalStore(subscribe, getCurrentUser, getServerUser);
}

/** 401 UNAUTHENTICATED를 받았을 때 할 일(로그인 화면으로 이동). 공통 틀이 정합니다 */
export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = handler;
}

export function notifyUnauthorized() {
  clearCurrentUser();
  if (unauthorizedHandler) {
    unauthorizedHandler();
  }
}

/** 로그인 화면 주소. 로그인하면 next로 돌아옵니다(E-02) */
export function loginPath(next) {
  if (!next || next === "/") {
    return "/login";
  }
  return `/login?next=${encodeURIComponent(next)}`;
}

/** 로그인 뒤 돌아갈 주소. 이 사이트 안의 경로만 허용합니다(다른 사이트로 보내지 않게) */
export function safeNextPath(next) {
  if (typeof next !== "string" || !next.startsWith("/") || next.startsWith("//") || next.startsWith("/\\")) {
    return "/";
  }
  if (next.startsWith("/login") || next.startsWith("/signup")) {
    return "/";
  }
  return next;
}
