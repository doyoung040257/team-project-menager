"use client";

import Link from "next/link";
import { useParams, usePathname } from "next/navigation";
import { useEffect, useState } from "react";
import { getTeam, PROCESS_FAILED_MESSAGE } from "@/lib/api";
import { TeamContext } from "@/components/team/TeamContext";
import TaskCreateModal from "@/components/tasks/TaskCreateModal";
import AccessDenied from "@/components/ui/AccessDenied";
import TeamDot from "@/components/ui/TeamDot";
import { useToast } from "@/components/ui/Toast";

/** 팀 화면 공통 머리 (ui-spec 6.6): 팀 색 점 + 이름, 설명, 탭 3개, "+ 업무 등록" */
export default function TeamShell({ children }) {
  const { teamId } = useParams();
  const pathname = usePathname();
  const showToast = useToast();
  const [team, setTeam] = useState(null);
  const [notFound, setNotFound] = useState(false);
  const [failed, setFailed] = useState(false);
  const [creating, setCreating] = useState(false);
  const [createdTasks, setCreatedTasks] = useState([]);
  const [reloadCount, setReloadCount] = useState(0);

  useEffect(() => {
    let active = true;
    getTeam(teamId)
      .then((header) => {
        if (active) {
          setTeam(header);
          setNotFound(false);
          setFailed(false);
        }
      })
      .catch((error) => {
        if (!active) {
          return;
        }
        if (error.code === "NOT_FOUND") {
          setNotFound(true);
        } else {
          setFailed(true);
        }
      });
    return () => {
      active = false;
    };
  }, [teamId, reloadCount]);

  if (notFound) {
    return <AccessDenied />;
  }
  if (failed) {
    return <p className="form__error-summary">{PROCESS_FAILED_MESSAGE}</p>;
  }
  if (!team) {
    return <p className="loading">불러오는 중…</p>;
  }

  const base = `/teams/${team.id}`;
  const tabs = [
    { href: base, label: "대시보드" },
    { href: `${base}/tasks`, label: "업무" },
    { href: `${base}/members`, label: "팀" },
  ];

  const context = {
    team,
    createdTasks,
    openCreateTask: () => setCreating(true),
    markNotFound: () => setNotFound(true),
    reloadTeam: () => setReloadCount((count) => count + 1),
  };

  return (
    <TeamContext.Provider value={context}>
      <section className="screen">
        <div className="team-head">
          <div className="team-head__info">
            <h1 className="title-lg">
              <TeamDot color={team.color} />
              {team.name}
            </h1>
            {team.description && <p className="team-head__desc">{team.description}</p>}
          </div>
          <button className="btn btn--primary" type="button" onClick={() => setCreating(true)}>
            + 업무 등록
          </button>
        </div>
        <nav className="tabs">
          {tabs.map((tab) => {
            const active = pathname === tab.href;
            return (
              <Link
                key={tab.href}
                className={`tabs__item${active ? " is-active" : ""}`}
                href={tab.href}
                aria-current={active ? "page" : undefined}
              >
                {tab.label}
              </Link>
            );
          })}
        </nav>
        {children}
      </section>

      {creating && (
        <TaskCreateModal
          teamId={teamId}
          isLeader={team.isLeader}
          onClose={() => setCreating(false)}
          onCreated={(row) => {
            setCreating(false);
            setCreatedTasks((list) => [...list, { teamId, row }]);
            showToast("업무를 등록했습니다");
          }}
          onForbidden={() => {
            // E-03: 권한이 바뀌었으면 팀 정보를 다시 불러와 현재 권한대로 그립니다
            setCreating(false);
            showToast("권한이 없습니다");
            setReloadCount((count) => count + 1);
          }}
          onNotFound={() => {
            setCreating(false);
            setNotFound(true);
          }}
        />
      )}
    </TeamContext.Provider>
  );
}
