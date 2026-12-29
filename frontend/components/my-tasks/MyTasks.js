"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { changeStatus, getMyTasks, PROCESS_FAILED_MESSAGE } from "@/lib/api";
import { formatDate } from "@/lib/format";
import DeadlineBadge from "@/components/ui/DeadlineBadge";
import StatusSelect from "@/components/ui/StatusSelect";
import TeamDot from "@/components/ui/TeamDot";
import { useToast } from "@/components/ui/Toast";

/** 구역 순서와 제목 (U-30). 업무가 없는 구역은 제목도 숨깁니다 */
const SECTIONS = [
  { key: "OVERDUE", title: "지연" },
  { key: "IMMINENT", title: "임박" },
  { key: "LATER", title: "그 이후" },
  { key: "DONE", title: "완료" },
];

/**
 * SCR-05 내 업무 (ui-spec 6.5, E1): 지금 속한 팀에서 나에게 배정된 업무.
 * 상태를 바꾸면 이동하지 않고 이 화면에서 값과 배지만 바꿉니다(U-43). 화면을 다시 열기 전까지 그 행은 원래 구역에 남겨 둡니다
 * (실수로 바꾼 것을 바로 되돌릴 수 있게). 실패하면 원래 상태를 두고 오류를 안내합니다.
 */
export default function MyTasks() {
  const showToast = useToast();
  const [includeDone, setIncludeDone] = useState(false);
  const [data, setData] = useState(null);
  const [failed, setFailed] = useState(false);
  const [reloadCount, setReloadCount] = useState(0);
  const [savingId, setSavingId] = useState(null);

  useEffect(() => {
    let active = true;
    getMyTasks(includeDone)
      .then((result) => {
        if (active) {
          setData(result);
          setFailed(false);
        }
      })
      .catch(() => {
        if (active) {
          setFailed(true);
        }
      });
    return () => {
      active = false;
    };
  }, [includeDone, reloadCount]);

  async function saveStatus(task, newStatus) {
    setSavingId(task.id);
    try {
      const row = await changeStatus(task.id, newStatus);
      // 안내 메시지 없이 값과 배지만 바꿉니다(ui-spec 6.5, U-43). 구역(section)은 그대로 둡니다
      setData((current) => ({
        ...current,
        tasks: current.tasks.map((item) =>
          item.id === row.id ? { ...item, status: row.status, badge: row.badge, canChangeStatus: row.canChangeStatus } : item,
        ),
      }));
    } catch (error) {
      // 실패하면 드롭다운은 원래 값으로 남고(값을 응답으로만 바꿈) 오류를 안내합니다
      if (error.code === "TASK_LOCKED") {
        showToast(error.message);
      } else if (error.code === "FORBIDDEN" || error.code === "NOT_FOUND") {
        // 그 사이 담당자가 바뀌었거나 팀을 떠남 → 다시 불러와 지금 상태로
        showToast(error.code === "FORBIDDEN" ? "권한이 없습니다" : error.message);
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

  const toggle = (
    <label className="toggle">
      <input type="checkbox" checked={includeDone} onChange={(event) => setIncludeDone(event.target.checked)} /> 완료한
      업무 보기
    </label>
  );

  // 빈 화면 (ui-spec 6.5). 빈 화면에서는 요약 숫자를 보여 주지 않습니다
  if (!data.hasTeams) {
    return (
      <section className="screen">
        <div className="page-head">
          <h1 className="title-lg">내 업무</h1>
        </div>
        <div className="empty">
          <div className="placeholder-icon" aria-hidden="true" />
          <p className="empty__title">아직 속한 팀이 없습니다</p>
          <p className="text-muted">초대 링크를 받았다면 링크를 열어 주세요</p>
        </div>
      </section>
    );
  }
  if (!data.hasAssignedTasks) {
    return (
      <section className="screen">
        <div className="page-head">
          <h1 className="title-lg">내 업무</h1>
        </div>
        <div className="empty">
          <p className="empty__title">나에게 배정된 업무가 없습니다</p>
        </div>
      </section>
    );
  }
  if (data.tasks.length === 0) {
    return (
      <section className="screen">
        <div className="page-head">
          <h1 className="title-lg">내 업무</h1>
          <div className="page-head__side">{toggle}</div>
        </div>
        <div className="empty">
          <p className="empty__title">남은 업무가 없습니다</p>
          <p className="text-muted">&quot;완료한 업무 보기&quot;를 켜면 완료한 업무를 볼 수 있습니다</p>
        </div>
      </section>
    );
  }

  // 요약(U-30)은 화면의 행으로 셉니다. 상태를 바꾸면 바로 반영됩니다
  let remaining = 0;
  let overdue = 0;
  let imminent = 0;
  for (const task of data.tasks) {
    if (task.status === "DONE") {
      continue;
    }
    remaining++;
    if (task.badge && task.badge.type === "OVERDUE") {
      overdue++;
    }
    if (task.badge && task.badge.type === "IMMINENT") {
      imminent++;
    }
  }

  return (
    <section className="screen">
      <div className="page-head">
        <h1 className="title-lg">내 업무</h1>
        <div className="page-head__side">
          <p className="summary">
            <span className="summary__item">
              남은 업무 <strong>{remaining}</strong>
            </span>
            <span className="summary__item summary__item--overdue">
              지연 <strong>{overdue}</strong>
            </span>
            <span className="summary__item summary__item--soon">
              임박 <strong>{imminent}</strong>
            </span>
          </p>
          {toggle}
        </div>
      </div>

      {SECTIONS.map((section) => {
        const rows = data.tasks.filter((task) => task.section === section.key);
        if (rows.length === 0) {
          return null;
        }
        return (
          <div className="task-group" key={section.key}>
            <h2 className="task-group__title">{section.title}</h2>
            <ul className="task-list">
              {rows.map((task) => (
                <li key={task.id} className={task.section === "OVERDUE" ? "task-row task-row--overdue" : "task-row"}>
                  <div className="task-row__main">
                    <Link className="task-row__title" href={`/tasks/${task.id}`}>
                      {task.title}
                    </Link>
                    <span className="task-row__meta">
                      <TeamDot color={task.team.color} />
                      <Link href={`/teams/${task.team.id}`}>{task.team.name}</Link> · {formatDate(task.dueDate)} 마감
                    </span>
                  </div>
                  {task.badge ? <DeadlineBadge badge={task.badge} /> : <span className="badge badge--none" />}
                  <StatusSelect
                    status={task.status}
                    disabled={!task.canChangeStatus || savingId === task.id}
                    onChange={(newStatus) => saveStatus(task, newStatus)}
                  />
                </li>
              ))}
            </ul>
          </div>
        );
      })}
    </section>
  );
}
