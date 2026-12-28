"use client";

import Link from "next/link";
import { useParams, useSearchParams } from "next/navigation";
import { useEffect, useState } from "react";
import { changeStatus, getTeamTasks, PROCESS_FAILED_MESSAGE } from "@/lib/api";
import { CURRENT_USER_ID } from "@/lib/currentUser";
import { formatDate } from "@/lib/format";
import { needsLeftAssigneeConfirm } from "@/lib/taskRules";
import { useTeam } from "@/components/team/TeamContext";
import ConfirmModal from "@/components/ui/ConfirmModal";
import DeadlineBadge from "@/components/ui/DeadlineBadge";
import PersonName from "@/components/ui/PersonName";
import StatusPill from "@/components/ui/StatusPill";
import StatusSelect from "@/components/ui/StatusSelect";
import { useToast } from "@/components/ui/Toast";

/** 마감일순: 마감일 → 등록 시각 → id */
function compareByDue(a, b) {
  if (a.dueDate !== b.dueDate) {
    return a.dueDate < b.dueDate ? -1 : 1;
  }
  return compareByCreated(a, b);
}

/** 등록순: 먼저 등록한 업무가 위 (development-plan 9장) */
function compareByCreated(a, b) {
  if (a.createdAt !== b.createdAt) {
    return a.createdAt < b.createdAt ? -1 : 1;
  }
  return a.id - b.id;
}

/** 담당자 필터: ALL 전체 / ME 나 / UNASSIGNED 미배정 / 숫자 현재 팀원 (U-17) */
function matchesAssignee(task, assigneeFilter) {
  if (assigneeFilter === "ALL") {
    return true;
  }
  if (assigneeFilter === "ME") {
    return task.assignee !== null && task.assignee.userId === CURRENT_USER_ID;
  }
  if (assigneeFilter === "UNASSIGNED") {
    return task.assignee === null;
  }
  return task.assignee !== null && task.assignee.userId === Number(assigneeFilter);
}

/** 대시보드의 팀원 이름에서 넘어오면 ?assignee=userId로 담당자 필터를 정합니다(ui-spec 6.7) */
function initialAssigneeFilter(value) {
  if (!value) {
    return "ALL";
  }
  if (Number(value) === CURRENT_USER_ID) {
    return "ME";
  }
  return value;
}

/**
 * SCR-07 업무 탭 (ui-spec 6.8, C2). 서버는 팀 업무 전체를 주고, 필터와 정렬은 화면에서 합니다(T-12).
 * 상태는 권한이 있으면 드롭다운(고르는 즉시 저장, U-12), 없으면 읽기 전용 알약입니다(P-5).
 */
export default function TeamTasks() {
  const { teamId } = useParams();
  const searchParams = useSearchParams();
  const { createdTasks, openCreateTask, markNotFound, reloadTeam } = useTeam();
  const showToast = useToast();
  const [data, setData] = useState(null);
  const [failed, setFailed] = useState(false);
  const [reloadCount, setReloadCount] = useState(0);
  const [statusFilter, setStatusFilter] = useState("ALL");
  const [assigneeFilter, setAssigneeFilter] = useState(() => initialAssigneeFilter(searchParams.get("assignee")));
  const [sort, setSort] = useState("DUE");
  const [savingId, setSavingId] = useState(null);
  const [confirm, setConfirm] = useState(null);

  useEffect(() => {
    let active = true;
    getTeamTasks(teamId)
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
  }, [teamId, reloadCount]);

  /** 서버가 돌려준 한 줄로 바꿉니다. 방금 등록해 아직 목록에 없는 업무면 더합니다 */
  function replaceTask(row) {
    setData((current) => {
      let found = false;
      const tasks = current.tasks.map((task) => {
        if (task.id === row.id) {
          found = true;
          return row;
        }
        return task;
      });
      if (!found) {
        tasks.push(row);
      }
      return { ...current, tasks };
    });
  }

  function requestStatusChange(task, newStatus) {
    if (needsLeftAssigneeConfirm(task, newStatus)) {
      setConfirm({ task, newStatus });
      return;
    }
    saveStatus(task, newStatus);
  }

  async function saveStatus(task, newStatus) {
    setConfirm(null);
    setSavingId(task.id);
    try {
      const row = await changeStatus(task.id, newStatus);
      replaceTask(row);
    } catch (error) {
      // 실패하면 드롭다운은 원래 값으로 남습니다(상태를 응답으로만 바꾸므로)
      if (error.code === "TASK_LOCKED") {
        showToast(error.message);
      } else if (error.code === "FORBIDDEN") {
        // E-03: 권한이 바뀌었으면 다시 불러와 현재 권한대로 그립니다
        showToast("권한이 없습니다");
        reloadTeam();
        setReloadCount((count) => count + 1);
      } else if (error.code === "NOT_FOUND") {
        // 업무가 지워졌거나 팀원이 아니게 됨 → 다시 불러오면 목록 또는 E-01로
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

  // 방금 등록한 업무는 다시 불러오지 않고 목록에 더합니다(M-02 "이후", U-3). 이미 받은 업무는 건너뜁니다
  const tasks = [...data.tasks];
  for (const created of createdTasks) {
    if (String(created.teamId) === String(teamId) && !tasks.some((task) => task.id === created.row.id)) {
      tasks.push(created.row);
    }
  }

  if (tasks.length === 0) {
    return (
      <div className="empty">
        <p className="empty__title">아직 등록된 업무가 없습니다</p>
        <button className="btn btn--primary" type="button" onClick={openCreateTask}>
          + 업무 등록
        </button>
      </div>
    );
  }

  const rows = [];
  for (const task of tasks) {
    if ((statusFilter === "ALL" || task.status === statusFilter) && matchesAssignee(task, assigneeFilter)) {
      rows.push(task);
    }
  }
  rows.sort(sort === "DUE" ? compareByDue : compareByCreated);

  // "나"는 따로 있으므로 현재 팀원별 선택지에서는 뺍니다(development-plan 9장)
  const otherMembers = data.filterMembers.filter((member) => member.userId !== CURRENT_USER_ID);

  return (
    <>
      <div className="toolbar">
        <label className="toolbar__item">
          상태
          <select className="select select--sm" value={statusFilter} onChange={(event) => setStatusFilter(event.target.value)}>
            <option value="ALL">전체</option>
            <option value="TODO">할 일</option>
            <option value="DOING">진행 중</option>
            <option value="DONE">완료</option>
          </select>
        </label>
        <label className="toolbar__item">
          담당자
          <select
            className="select select--sm"
            value={assigneeFilter}
            onChange={(event) => setAssigneeFilter(event.target.value)}
          >
            <option value="ALL">전체</option>
            <option value="ME">나</option>
            <option value="UNASSIGNED">미배정</option>
            {otherMembers.map((member) => (
              <option key={member.userId} value={String(member.userId)}>
                {member.displayName}
              </option>
            ))}
          </select>
        </label>
        <label className="toolbar__item toolbar__item--end">
          정렬
          <select className="select select--sm" value={sort} onChange={(event) => setSort(event.target.value)}>
            <option value="DUE">마감일순</option>
            <option value="CREATED">등록순</option>
          </select>
        </label>
      </div>

      {rows.length === 0 ? (
        <div className="empty">
          <p className="empty__title">조건에 맞는 업무가 없습니다</p>
          <button
            className="btn btn--secondary"
            type="button"
            onClick={() => {
              setStatusFilter("ALL");
              setAssigneeFilter("ALL");
            }}
          >
            필터 초기화
          </button>
        </div>
      ) : (
        <table className="table table--tasks">
          <thead>
            <tr>
              <th>제목</th>
              <th>담당자</th>
              <th>마감일</th>
              <th>
                <span className="sr-only">지연·임박</span>
              </th>
              <th>상태</th>
            </tr>
          </thead>
          <tbody>
            {rows.map((task) => (
              <tr key={task.id} className={task.badge && task.badge.type === "OVERDUE" ? "is-overdue" : undefined}>
                <td className="cell-title">
                  <Link href={`/tasks/${task.id}`}>{task.title}</Link>
                </td>
                <td className="cell-meta">
                  <PersonName person={task.assignee} />
                </td>
                <td className="cell-meta">{formatDate(task.dueDate)}</td>
                <td className="cell-meta">
                  <DeadlineBadge badge={task.badge} />
                </td>
                <td className="cell-status">
                  {task.canChangeStatus ? (
                    <StatusSelect
                      status={task.status}
                      disabled={savingId === task.id}
                      onChange={(newStatus) => requestStatusChange(task, newStatus)}
                    />
                  ) : (
                    <StatusPill status={task.status} />
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      {confirm && (
        <ConfirmModal
          title="완료를 취소할까요?"
          body="담당자가 팀을 떠난 업무라 미배정으로 바뀝니다"
          actionLabel="변경"
          onConfirm={() => saveStatus(confirm.task, confirm.newStatus)}
          onCancel={() => setConfirm(null)}
        />
      )}
    </>
  );
}
