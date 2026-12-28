import AppShell from "@/components/layout/AppShell";

/** 공통 틀 (ui-spec 5.1) */
export default function MainLayout({ children }) {
  return <AppShell>{children}</AppShell>;
}
