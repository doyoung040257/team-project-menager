"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { useEffect, useState } from "react";
import { changeAssignee, getDashboard, getMembers, PROCESS_FAILED_MESSAGE } from "@/lib/api";
import { formatDate } from "@/lib/format";
import { completionPercent } from "@/lib/taskRules";
import { useTeam } from "@/components/team/TeamContext";
import DeadlineBadge from "@/components/ui/DeadlineBadge";
import PersonName from "@/components/ui/PersonName";
import { useToast } from "@/components/ui/Toast";

/**
 * SCR-06 대시보드 탭 (ui-spec 6.7, E2): 숫자 카드 4개 → 완료율 → 2열(주의할 업무 / 팀원별 현황).
 * 모든 숫자는 서버가 같은 업무 목록으로 계산합니다(architecture 6.6). 완료율 %만 화면이 버림으로 계산합니다(U-38).
 */
export default function TeamDashboard() {
  const { teamId } = useParams();
  const { team, createdTasks, openCreateTask, markNotFound, reloadTeam } = useTeam();
  const showToast = useToast();
  const [data, setData] = useState(null);
  const [failed, setFailed] = useState(false);
  const [members, setMembers] = useState([]);
  const [reloadCount, setReloadCount] = useState(0);
  const [savingId, setSavingId] = useState(null);

  // 업무를 등록하면(createdTasks가 늘면) 숫자를 다시 계산해야 하므로 다시 불러옵니다(M-02 "이후")
  const createdCount = createdTasks.length;

  useEffect(() => {
    let active = true;
    getDashboard(teamId)
      .then((result) => {
        if (active) {
          setData(result);
          setFailed(false);
        }
      })
      .catch((error) => {
        if (!active) {
          return;
        }
        if (error.code === "NOT_FOUND") {
          markNotFound();
        } else {
          setFailed(true);
        }
      });
    return () => {
      active = false;
    };
    // markNotFound는 TeamShell이 매번 새로 만드는 함수라 다시 불러오는 조건에서 뺍니다
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [teamId, reloadCount, createdCount]);

  // 팀장만 "담당자 지정" 선택 목록이 필요합니다(5.10)
  useEffect(() => {
    if (!team.isLeader) {
      return;
    }
    let active = true;
    getMembers(teamId)
      .then((result) => {
        if (active) {
          setMembers(result.members);
        }
      })
      .catch(() => {
        // 목록을 못 받으면 선택지가 비어 있을 뿐, 대시보드는 그대로 봅니다
      });
    return () => {
      active = false;
    };
  }, [teamId, team.isLeader]);

  async function assign(task, value) {
    if (value === "") {
      return;
    }
    setSavingId(task.id);
    try {
      await changeAssignee(task.id, Number(value));
      showToast("담당자를 지정했습니다");
      setReloadCount((count) => count + 1);
    } catch (error) {
      if (error.code === "TASK_LOCKED") {
        showToast(error.message);
      } else if (error.code === "FORBIDDEN") {
        showToast("권한이 없습니다");
        reloadTeam();
        setReloadCount((count) => count + 1);
      } else if (error.code === "VALIDATION" && error.fieldErrors.length > 0) {
        showToast(error.fieldErrors[0].message);
        setReloadCount((count) => count + 1);
      } else if (error.code === "NOT_FOUND") {
        setReloadCount((count) => count + 1);
      } else {
        showToast(PROCESS_FAILED_MESSAGE);
      }
    } finally {
      setSavingId(null);
    }
  }

  if (failed) {
    return <p className="form__error-summary">{PROCESS_FAILED_MESSAGE}</p>;
  }
  if (!data) {
    return <p className="loading">불러오는 중…</p>;
  }

  const { counts, attention } = data;
  const percent = completionPercent(counts.done, counts.total);

  return (
    <>
      <div className="stat-cards">
        <div className="stat-card">
          <span className="stat-card__label">전체</span>
          <span className="stat-card__value">{counts.total}</span>
        </div>
        <div className="stat-card stat-card--done">
          <span className="stat-card__label">완료</span>
          <span className="stat-card__value">{counts.done}</span>
        </div>
        <div className="stat-card stat-card--overdue" data-zero={counts.overdue === 0 ? "true" : undefined}>
          <span className="stat-card__label">지연</span>
          <span className="stat-card__value">{counts.overdue}</span>
        </div>
        <div className="stat-card stat-card--soon" data-zero={counts.imminent === 0 ? "true" : undefined}>
          <span className="stat-card__label">임박</span>
          <span className="stat-card__value">{counts.imminent}</span>
        </div>
      </div>

      <div className="card">
        <h2 className="card__title">전체 완료율</h2>
        {counts.total === 0 ? (
          <div className="empty">
            <p className="empty__title">아직 등록된 업무가 없습니다</p>
            <button className="btn btn--primary" type="button" onClick={openCreateTask}>
              + 업무 등록
            </button>
          </div>
        ) : (
          <div className="progress-summary">
            <span className="progress-summary__number">
              {percent}%{" "}
              <small>
                완료 {counts.done} / 전체 {counts.total}
              </small>
            </span>
            <div className="progress">
              <div className="progress__bar" style={{ "--value": `${percent}%` }} />
            </div>
          </div>
        )}
      </div>

      <div className="dashboard-columns">
        <div className="card">
          <h2 className="card__title">주의할 업무</h2>
          <div className="attention">
            <div className="attention__group">
              <h3 className="attention__heading">
                미배정 <span className="count">{attention.unassigned.length}</span>
              </h3>
              {attention.unassigned.length === 0 ? (
                <p className="text-muted">미배정 업무가 없습니다</p>
              ) : (
                <ul className="mini-list">
                  {attention.unassigned.map((task) => (
                    <li className="mini-row" key={task.id}>
                      <div className="mini-row__main">
                        <Link href={`/tasks/${task.id}`}>{task.title}</Link>
                        <span className="mini-row__meta">
                          {formatDate(task.dueDate)} <DeadlineBadge badge={task.badge} />
                        </span>
                      </div>
                      {data.canAssign && (
                        <select
                          className="select select--sm"
                          aria-label={`${task.title} 담당자 지정`}
                          value=""
                          disabled={savingId === task.id}
                          onChange={(event) => assign(task, event.target.value)}
                        >
                          <option value="">담당자 지정</option>
                          {members.map((member) => (
                            <option key={member.userId} value={String(member.userId)}>
                              {member.name} ({member.maskedEmail})
                            </option>
                          ))}
                        </select>
                      )}
                    </li>
                  ))}
                </ul>
              )}
            </div>
            <AttentionGroup title="지연" emptyText="지연된 업무가 없습니다" tasks={attention.overdue} />
            <AttentionGroup title="임박" emptyText="임박한 업무가 없습니다" tasks={attention.imminent} />
          </div>
        </div>

        <div className="card">
          <h2 className="card__title">팀원별 현황</h2>
          <ul className="member-stats">
            {data.memberStats.map((stat) => (
              <li className="member-stat" key={stat.member.userId}>
                <Link className="member-stat__name" href={`/teams/${teamId}/tasks?assignee=${stat.member.userId}`}>
                  {stat.member.displayName}
                </Link>
                {stat.assigned === 0 ? (
                  <span className="member-stat__empty">배정된 업무 없음</span>
                ) : (
                  <>
                    <div className="progress progress--sm">
                      <div
                        className="progress__bar"
                        style={{ "--value": `${completionPercent(stat.done, stat.assigned)}%` }}
                      />
                    </div>
                    <span className="member-stat__ratio">
                      완료 {stat.done} / 담당 {stat.assigned}
                    </span>
                    <span className="member-stat__detail">
                      진행 중 {stat.inProgress} ·{" "}
                      <span className={stat.overdue > 0 ? "is-overdue" : undefined}>지연 {stat.overdue}</span>
                    </span>
                  </>
                )}
              </li>
            ))}
          </ul>
        </div>
      </div>
    </>
  );
}

/** 지연·임박 묶음: 행마다 제목, 담당자 · 마감일, 배지 */
function AttentionGroup({ title, emptyText, tasks }) {
  return (
    <div className="attention__group">
      <h3 className="attention__heading">
        {title} <span className="count">{tasks.length}</span>
      </h3>
      {tasks.length === 0 ? (
        <p className="text-muted">{emptyText}</p>
      ) : (
        <ul className="mini-list">
          {tasks.map((task) => (
            <li className="mini-row" key={task.id}>
              <div className="mini-row__main">
                <Link href={`/tasks/${task.id}`}>{task.title}</Link>
                <span className="mini-row__meta">
                  <PersonName person={task.assignee} /> · {formatDate(task.dueDate)}
                </span>
              </div>
              <DeadlineBadge badge={task.badge} />
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
