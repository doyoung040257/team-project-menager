"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { ToastProvider } from "@/components/ui/Toast";

/**
 * 공통 틀 (ui-spec 5.1): 왼쪽 메뉴 + 위쪽 막대 + 내용.
 * 내 팀 목록(5.1 API), "+ 새 팀"(M-01), 계정 메뉴는 팀·로그인 작업(W-08, W-10)에서 붙입니다.
 */
export default function AppShell({ children }) {
  const pathname = usePathname();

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
        <header className="topbar" />
        <main className="main">{children}</main>
      </div>
    </ToastProvider>
  );
}
