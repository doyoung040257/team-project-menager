import TeamShell from "@/components/team/TeamShell";

/** 팀 화면 공통 머리와 탭 (ui-spec 6.6) */
export default function TeamLayout({ children }) {
  return <TeamShell>{children}</TeamShell>;
}
