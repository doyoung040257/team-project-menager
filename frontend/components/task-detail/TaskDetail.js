"use client";

import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { useEffect, useRef, useState } from "react";
import {
  acquireLock,
  changeAssignee,
  changeStatus,
  deleteTask,
  getTask,
  PROCESS_FAILED_MESSAGE,
  releaseLock,
  updateTask,
} from "@/lib/api";
import { charCount, formatDate, todayKst } from "@/lib/format";
import { needsLeftAssigneeConfirm } from "@/lib/taskRules";
import HistoryList from "@/components/task-detail/HistoryList";
import AccessDenied from "@/components/ui/AccessDenied";
import ConfirmModal from "@/components/ui/ConfirmModal";
import DeadlineBadge from "@/components/ui/DeadlineBadge";
import PersonName from "@/components/ui/PersonName";
import StatusPill from "@/components/ui/StatusPill";
import StatusSelect from "@/components/ui/StatusSelect";
import { useToast } from "@/components/ui/Toast";

const TITLE_MAX = 50;
const DESCRIPTION_MAX = 1000;
const FIELD_ORDER = ["title", "description", "dueDate"];

/**
 * SCR-09 업무 상세 (ui-spec 6.10): 업무 정보, 상태·담당자 변경, 편집 모드(잠금), 삭제, 변경 이력.
 * 권한이 없는 버튼은 숨기고, 다른 사람이 수정 중이면 권한이 있는 버튼만 "누를 수 없음"으로 둡니다(P-5, U-23).
 * 잠금이 풀리기까지 남은 시간은 보여 주지 않습니다(U-39). 댓글 영역은 W-16에서 붙입니다.
 */
export default function TaskDetail() {
  const { taskId } = useParams();
  const router = useRouter();
  const showToast = useToast();
  const [task, setTask] = useState(null);
  const [notFound, setNotFound] = useState(false);
  const [failed, setFailed] = useState(false);
  const [reloadCount, setReloadCount] = useState(0);
  const [busy, setBusy] = useState(false);
  const [confirm, setConfirm] = useState(null);

  // 편집 모드 (C4). lockToken이 있으면 편집 중
  const [lockToken, setLockToken] = useState(null);
  const [title, setTitle] = useState("");
  const [description, setDescription] = useState("");
  const [dueDate, setDueDate] = useState("");
  const [errors, setErrors] = useState({});
  const [editAlert, setEditAlert] = useState("");
  const formRef = useRef(null);
  const lockTokenRef = useRef(null);

  useEffect(() => {
    let active = true;
    getTask(taskId)
      .then((result) => {
        if (active) {
          setTask(result);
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
  }, [taskId, reloadCount]);

  // 편집 중에 다른 화면으로 가면 잠금을 풀어 다른 사람이 10분을 기다리지 않게 합니다
  useEffect(() => {
    return () => {
      if (lockTokenRef.current) {
        releaseLock(taskId).catch(() => {});
      }
    };
  }, [taskId]);

  function reload() {
    setReloadCount((count) => count + 1);
  }

  function startEditing(token) {
    lockTokenRef.current = token;
    setLockToken(token);
    setTitle(task.title);
    setDescription(task.description);
    setDueDate(task.dueDate);
    setErrors({});
    setEditAlert("");
  }

  function stopEditing() {
    lockTokenRef.current = null;
    setLockToken(null);
    setErrors({});
    setEditAlert("");
  }

  /** 상태·담당자·삭제·잠금 요청이 거부됐을 때 공통 처리 (ui-spec 5.7, 7.3, 7.4) */
  function handleActionError(error) {
    if (error.code === "TASK_LOCKED") {
      showToast(error.message);
      reload();
    } else if (error.code === "FORBIDDEN") {
      showToast("권한이 없습니다");
      reload();
    } else if (error.code === "NOT_FOUND") {
      setNotFound(true);
    } else if (error.code === "VALIDATION" && error.fieldErrors.length > 0) {
      showToast(error.fieldErrors[0].message);
      reload();
    } else {
      showToast(PROCESS_FAILED_MESSAGE);
    }
  }

  // ---------- 상태 (C6) ----------
  function requestStatusChange(newStatus) {
    if (needsLeftAssigneeConfirm(task, newStatus)) {
      setConfirm({ type: "LEFT_ASSIGNEE", newStatus });
      return;
    }
    saveStatus(newStatus);
  }

  async function saveStatus(newStatus) {
    setConfirm(null);
    setBusy(true);
    try {
      await changeStatus(task.id, newStatus);
      reload(); // 이력을 보여 주려고 상세를 다시 불러옵니다(api-spec 6.9)
    } catch (error) {
      handleActionError(error);
    } finally {
      setBusy(false);
    }
  }

  // ---------- 담당자 (C5) ----------
  async function saveAssignee(value) {
    const assigneeId = value === "" ? null : Number(value);
    const wasUnassigned = task.assignee === null;
    setBusy(true);
    try {
      await changeAssignee(task.id, assigneeId);
      showToast(wasUnassigned && assigneeId !== null ? "담당자를 지정했습니다" : "담당자를 바꿨습니다");
      reload();
    } catch (error) {
      handleActionError(error);
    } finally {
      setBusy(false);
    }
  }

  // ---------- 삭제 (C7) ----------
  async function confirmDelete() {
    setBusy(true);
    try {
      await deleteTask(task.id);
      showToast("업무를 삭제했습니다");
      router.push(`/teams/${task.team.id}/tasks`);
    } catch (error) {
      setConfirm(null);
      handleActionError(error);
      setBusy(false);
    }
  }

  // ---------- 수정 중단시키기 (U-24) ----------
  async function confirmForceUnlock() {
    setBusy(true);
    try {
      await releaseLock(task.id);
      showToast("수정을 중단시켰습니다");
      setConfirm(null);
      reload();
    } catch (error) {
      setConfirm(null);
      handleActionError(error);
    } finally {
      setBusy(false);
    }
  }

  // ---------- 편집 (C4, U-23) ----------
  async function handleEditClick() {
    setBusy(true);
    try {
      const result = await acquireLock(task.id);
      startEditing(result.lockToken);
    } catch (error) {
      handleActionError(error);
    } finally {
      setBusy(false);
    }
  }

  async function handleCancelEdit() {
    stopEditing();
    try {
      await releaseLock(task.id);
    } catch {
      // 잠금은 10분 뒤 저절로 풀립니다(T-8)
    }
  }

  function validate() {
    const result = {};
    const trimmedTitle = title.trim();
    if (trimmedTitle === "") {
      result.title = "제목을 입력해 주세요";
    } else if (charCount(trimmedTitle) > TITLE_MAX) {
      result.title = "50자 이하로 입력해 주세요";
    }
    if (charCount(description.trim()) > DESCRIPTION_MAX) {
      result.description = "1,000자 이하로 입력해 주세요";
    }
    if (dueDate === "") {
      result.dueDate = "마감일을 선택해 주세요";
    } else if (dueDate !== task.dueDate && dueDate < todayKst()) {
      // 마감일은 바꿀 때만 오늘 이후(R-T3)
      result.dueDate = "오늘 이후 날짜를 선택해 주세요";
    }
    return result;
  }

  function showErrors(nextErrors) {
    setErrors(nextErrors);
    for (const field of FIELD_ORDER) {
      if (nextErrors[field]) {
        const input = formRef.current.querySelector(`[name="${field}"]`);
        if (input) {
          input.focus();
        }
        return;
      }
    }
  }

  async function handleSave(event) {
    event.preventDefault();
    if (busy) {
      return;
    }
    const clientErrors = validate();
    if (Object.keys(clientErrors).length > 0) {
      showErrors(clientErrors);
      return;
    }
    setErrors({});
    setBusy(true);
    try {
      const result = await updateTask(task.id, {
        title: title.trim(),
        description: description.trim(),
        dueDate,
        lockToken,
      });
      stopEditing();
      setTask(result);
      showToast("업무를 수정했습니다");
    } catch (error) {
      if (error.code === "LOCK_LOST" || error.code === "TASK_LOCKED") {
        // U-24: 입력 내용은 지우지 않고 편집 영역 위쪽에 안내
        setEditAlert("수정이 중단되었습니다. 새로 고친 뒤 다시 시도해 주세요.");
      } else if (error.code === "VALIDATION" && error.fieldErrors.length > 0) {
        const serverErrors = {};
        for (const item of error.fieldErrors) {
          if (FIELD_ORDER.includes(item.field) && !serverErrors[item.field]) {
            serverErrors[item.field] = item.message;
          }
        }
        showErrors(serverErrors);
      } else if (error.code === "FORBIDDEN") {
        stopEditing();
        showToast("권한이 없습니다");
        reload();
      } else if (error.code === "NOT_FOUND") {
        setNotFound(true);
      } else {
        setEditAlert(PROCESS_FAILED_MESSAGE);
      }
    } finally {
      setBusy(false);
    }
  }

  function handleRefreshAfterLockLost() {
    stopEditing();
    reload();
  }

  if (notFound) {
    return <AccessDenied />;
  }
  if (failed) {
    return <p className="form__error-summary">{PROCESS_FAILED_MESSAGE}</p>;
  }
  if (!task) {
    return <p className="loading">불러오는 중…</p>;
  }

  const permissions = task.permissions;
  const lockedByOther = task.lock !== null && !task.lock.lockedByMe;
  const editing = lockToken !== null;

  return (
    <section className="screen">
      <p className="breadcrumb">
        <Link href={`/teams/${task.team.id}/tasks`}>← 팀 업무 목록</Link> · {task.team.name}
      </p>

      {lockedByOther && !editing && (
        <div className="lock-bar">
          <span>{task.lock.lockedBy.displayName} 님이 수정 중입니다.</span>
          {permissions.canForceUnlock && (
            <span className="perm">
              <button className="btn btn--ghost btn--sm" type="button" onClick={() => setConfirm({ type: "FORCE_UNLOCK" })}>
                수정 중단시키기
              </button>
            </span>
          )}
        </div>
      )}

      {editing ? (
        <div className="card">
          {editAlert && (
            <div className="alert">
              <span>{editAlert}</span>
              <button className="btn btn--ghost btn--sm" type="button" onClick={handleRefreshAfterLockLost}>
                새로 고침
              </button>
            </div>
          )}
          <form className="form" ref={formRef} onSubmit={handleSave} noValidate>
            <label className="field">
              <span className="field__label">제목</span>
              <input
                className={`input${errors.title ? " input--error" : ""}`}
                type="text"
                name="title"
                value={title}
                onChange={(event) => setTitle(event.target.value)}
                aria-invalid={errors.title ? true : undefined}
              />
              {errors.title && <span className="field__error">{errors.title}</span>}
              <span className="field__count">
                {charCount(title)}/{TITLE_MAX}
              </span>
            </label>
            <label className="field">
              <span className="field__label">설명</span>
              <textarea
                className={`textarea${errors.description ? " input--error" : ""}`}
                name="description"
                rows={4}
                value={description}
                onChange={(event) => setDescription(event.target.value)}
                aria-invalid={errors.description ? true : undefined}
              />
              {errors.description && <span className="field__error">{errors.description}</span>}
              <span className="field__count">
                {charCount(description)}/{DESCRIPTION_MAX}
              </span>
            </label>
            <label className="field">
              <span className="field__label">마감일</span>
              <input
                className={`input input--narrow${errors.dueDate ? " input--error" : ""}`}
                type="date"
                name="dueDate"
                min={todayKst()}
                value={dueDate}
                onChange={(event) => setDueDate(event.target.value)}
                aria-invalid={errors.dueDate ? true : undefined}
              />
              {errors.dueDate && <span className="field__error">{errors.dueDate}</span>}
              <span className="field__help">바꿀 때만 오늘({formatDate(todayKst())}) 이후 날짜를 고를 수 있습니다</span>
            </label>
            <div className="modal__actions">
              <button className="btn btn--ghost" type="button" onClick={handleCancelEdit}>
                취소
              </button>
              <button className="btn btn--primary" type="submit" disabled={busy}>
                {busy ? "저장하는 중…" : "저장"}
              </button>
            </div>
          </form>
        </div>
      ) : (
        <div className="card">
          <div className="detail-head">
            <h1 className="title-lg">{task.title}</h1>
            <div className="detail-head__actions">
              {permissions.canEditContent && (
                <button
                  className="btn btn--secondary btn--sm"
                  type="button"
                  disabled={lockedByOther || busy}
                  onClick={handleEditClick}
                >
                  수정
                </button>
              )}
              {permissions.canDelete && (
                <button
                  className="btn btn--danger-outline btn--sm"
                  type="button"
                  disabled={lockedByOther || busy}
                  onClick={() => setConfirm({ type: "DELETE" })}
                >
                  삭제
                </button>
              )}
            </div>
          </div>

          <dl className="info">
            <dt>상태</dt>
            <dd>
              {permissions.canChangeStatus ? (
                <StatusSelect status={task.status} disabled={lockedByOther || busy} onChange={requestStatusChange} />
              ) : (
                <StatusPill status={task.status} />
              )}
            </dd>
            <dt>담당자</dt>
            <dd>
              {permissions.canAssign ? (
                <AssigneeSelect task={task} disabled={lockedByOther || busy} onChange={saveAssignee} />
              ) : (
                <PersonName person={task.assignee} />
              )}
            </dd>
            <dt>마감일</dt>
            <dd>
              {formatDate(task.dueDate)} <DeadlineBadge badge={task.badge} />
            </dd>
            <dt>등록자</dt>
            <dd>
              <PersonName person={task.creator} />
            </dd>
            <dt>설명</dt>
            <dd>{task.description}</dd>
          </dl>
        </div>
      )}

      <div className="card">
        <h2 className="card__title">변경 이력</h2>
        <HistoryList histories={task.histories} />
      </div>

      {confirm && confirm.type === "LEFT_ASSIGNEE" && (
        <ConfirmModal
          title="완료를 취소할까요?"
          body="담당자가 팀을 떠난 업무라 미배정으로 바뀝니다"
          actionLabel="변경"
          busy={busy}
          onConfirm={() => saveStatus(confirm.newStatus)}
          onCancel={() => setConfirm(null)}
        />
      )}
      {confirm && confirm.type === "DELETE" && <DeleteConfirm task={task} busy={busy} onConfirm={confirmDelete} onCancel={() => setConfirm(null)} />}
      {confirm && confirm.type === "FORCE_UNLOCK" && (
        <ConfirmModal
          title={`${task.lock.lockedBy.displayName} 님의 수정을 중단시킬까요?`}
          body={`${task.lock.lockedBy.displayName} 님이 저장하지 않은 내용은 반영되지 않습니다`}
          actionLabel="중단시키기"
          danger
          busy={busy}
          onConfirm={confirmForceUnlock}
          onCancel={() => setConfirm(null)}
        />
      )}
    </section>
  );
}

/**
 * 담당자 드롭다운 (팀장, C5): "담당자 없음" + 현재 팀원(이름과 가린 이메일, U-4).
 * 담당자가 떠난 팀원이면 그 이름을 보여 주되 다시 고를 수는 없습니다(ui-spec 6.10)
 */
function AssigneeSelect({ task, disabled, onChange }) {
  const current = task.assignee;
  const currentIsOption = current !== null && task.assigneeOptions.some((option) => option.userId === current.userId);
  return (
    <select
      className="select select--sm"
      aria-label="담당자"
      value={current === null ? "" : String(current.userId)}
      disabled={disabled}
      onChange={(event) => onChange(event.target.value)}
    >
      <option value="">담당자 없음</option>
      {current !== null && !currentIsOption && (
        <option value={String(current.userId)} disabled>
          {current.displayName}
        </option>
      )}
      {task.assigneeOptions.map((option) => (
        <option key={option.userId} value={String(option.userId)}>
          {option.name} ({option.maskedEmail})
        </option>
      ))}
    </select>
  );
}

/** 업무 삭제 확인 창. 완료된 업무는 다른 경고 문구 (ui-spec 6.13, U-22) */
function DeleteConfirm({ task, busy, onConfirm, onCancel }) {
  if (task.status === "DONE") {
    const owner = task.assignee ? `${task.assignee.displayName} 님의 ` : "";
    return (
      <ConfirmModal
        title="완료된 업무를 삭제할까요?"
        body={
          <>
            <strong>{owner}완료 기록과 변경 이력이 모두 사라지며 되돌릴 수 없습니다.</strong> 댓글도 함께 사라집니다.
          </>
        }
        actionLabel="삭제"
        danger
        busy={busy}
        onConfirm={onConfirm}
        onCancel={onCancel}
      />
    );
  }
  return (
    <ConfirmModal
      title="업무를 삭제할까요?"
      body="이 업무의 댓글과 변경 이력도 함께 사라집니다"
      actionLabel="삭제"
      danger
      busy={busy}
      onConfirm={onConfirm}
      onCancel={onCancel}
    />
  );
}
