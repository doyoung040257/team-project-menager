"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useEffect, useRef, useState } from "react";
import { getMe, logout, PROCESS_FAILED_MESSAGE } from "@/lib/api";
import { clearCurrentUser, loginPath, setCurrentUser, setUnauthorizedHandler, useCurrentUser } from "@/lib/auth";
import { ToastProvider, useToast } from "@/components/ui/Toast";

/** 지금 주소(경로 + 쿼리). 로그인 뒤 돌아올 곳 */
function currentPath() {
  return window.location.pathname + window.location.search;
}

/**
 * 계정 메뉴 (ui-spec 5.1). 지금은 "로그아웃"만 있습니다(U-42).
 * 로그아웃은 서버가 로그인 쿠키를 지운 뒤 로그인 화면으로 가고, 실패하면 화면에 남아 E-04를 안내합니다
 */
function AccountMenu({ name, loggingOutRef }) {
  const router = useRouter();
  const showToast = useToast();

  async function handleLogout() {
    if (loggingOutRef.current) {
      return;
    }
    loggingOutRef.current = true;
    try {
      await logout();
      router.replace("/login");
      clearCurrentUser();
    } catch {
      loggingOutRef.current = false;
      showToast(PROCESS_FAILED_MESSAGE);
    }
  }

  return (
    <details className="account-menu">
      <summary className="account-menu__toggle">{name} ▾</summary>
      <div className="account-menu__list">
        <button type="button" onClick={handleLogout}>
          로그아웃
        </button>
      </div>
    </details>
  );
}

/**
 * 공통 틀 (ui-spec 5.1): 왼쪽 메뉴 + 위쪽 막대 + 내용.
 * 처음 열 때(새로 고침 포함) GET /api/auth/me로 로그인 쿠키가 유효한지 확인하고, 로그인하지 않았으면
 * 내용을 그리지 않고 로그인 화면으로 보냅니다(U-40).
 * 내 팀 목록(5.1 API), "+ 새 팀"(M-01), 계정 설정은 팀·계정 작업(W-07, W-08, W-10)에서 붙입니다.
 */
export default function AppShell({ children }) {
  const pathname = usePathname();
  const router = useRouter();
  const user = useCurrentUser();
  const loggingOutRef = useRef(false);
  const [checkFailed, setCheckFailed] = useState(false);

  // API가 401 UNAUTHENTICATED를 받으면 로그인 화면으로 (lib/api.js)
  useEffect(() => {
    setUnauthorizedHandler(() => router.replace(loginPath(currentPath())));
    return () => setUnauthorizedHandler(null);
  }, [router]);

  // 아직 확인 전이면 내 정보를 물어봅니다. 401이면 lib/api.js가 로그인 화면으로 보냅니다
  useEffect(() => {
    if (user !== undefined) {
      return;
    }
    let active = true;
    getMe()
      .then((me) => {
        if (active) {
          setCurrentUser(me);
        }
      })
      .catch((error) => {
        if (active && error.code !== "UNAUTHENTICATED") {
          setCheckFailed(true);
        }
      });
    return () => {
      active = false;
    };
  }, [user]);

  useEffect(() => {
    if (user === null && !loggingOutRef.current) {
      router.replace(loginPath(currentPath()));
    }
  }, [user, router]);

  if (checkFailed) {
    return (
      <section className="public">
        <p className="form__error-summary">{PROCESS_FAILED_MESSAGE}</p>
      </section>
    );
  }
  if (!user) {
    return null;
  }

  return (
    <ToastProvider>
      <div className="app">
        <aside className="sidebar">
          <Link className="sidebar__brand" href="/">
            팀플랜
          </Link>
          <nav className="sidebar__nav">
            <Link className={`sidebar__link${pathname === "/" ? " is-current" : ""}`} href="/">
              내 업무
            </Link>
          </nav>
          <footer className="sidebar__footer">
            <span>문의: (배포 전 결정)</span>
          </footer>
        </aside>
        <header className="topbar">
          <AccountMenu name={user.name} loggingOutRef={loggingOutRef} />
        </header>
        <main className="main">{children}</main>
      </div>
    </ToastProvider>
  );
}
