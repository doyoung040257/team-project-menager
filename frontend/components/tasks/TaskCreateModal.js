"use client";

import { useEffect, useRef, useState } from "react";
import { createTask, getMembers, PROCESS_FAILED_MESSAGE } from "@/lib/api";
import { charCount, formatDate, todayKst } from "@/lib/format";
import Modal from "@/components/ui/Modal";

const TITLE_MAX = 50;
const DESCRIPTION_MAX = 1000;
/** 첫 번째 오류 칸으로 이동할 때 쓰는 칸 순서 (ui-spec 5.5) */
const FIELD_ORDER = ["title", "description", "dueDate", "assigneeId"];

/**
 * M-02 업무 등록 (ui-spec 6.12, C1).
 * "등록"을 누를 때 서버와 같은 규칙으로 검사하고, 오류는 칸 바로 아래에 보여 줍니다(ui-spec 5.5).
 * 담당자 칸은 팀장에게만 보입니다(R-T2, P-6). 선택지는 팀원 목록(5.10)의 이름과 가린 이메일입니다(U-4).
 */
export default function TaskCreateModal({ teamId, isLeader, onClose, onCreated, onForbidden, onNotFound }) {
  const today = todayKst();
  const [title, setTitle] = useState("");
  const [description, setDescription] = useState("");
  const [dueDate, setDueDate] = useState("");
  const [assigneeId, setAssigneeId] = useState("");
  const [members, setMembers] = useState([]);
  const [errors, setErrors] = useState({});
  const [formError, setFormError] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const formRef = useRef(null);

  useEffect(() => {
    if (!isLeader) {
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
        // 선택지를 못 받아도 "담당자 없음"으로 등록할 수 있습니다
      });
    return () => {
      active = false;
    };
  }, [teamId, isLeader]);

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
    } else if (dueDate < today) {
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

  async function handleSubmit(event) {
    event.preventDefault();
    if (submitting) {
      return;
    }
    setFormError("");
    const clientErrors = validate();
    if (Object.keys(clientErrors).length > 0) {
      showErrors(clientErrors);
      return;
    }
    setErrors({});
    setSubmitting(true);

    try {
      const row = await createTask(teamId, {
        title: title.trim(),
        description: description.trim(),
        dueDate,
        assigneeId: isLeader && assigneeId !== "" ? Number(assigneeId) : null,
      });
      onCreated(row);
    } catch (error) {
      setSubmitting(false);
      if (error.code === "VALIDATION" && error.fieldErrors.length > 0) {
        const serverErrors = {};
        for (const item of error.fieldErrors) {
          if (FIELD_ORDER.includes(item.field) && !serverErrors[item.field]) {
            serverErrors[item.field] = item.message;
          }
        }
        showErrors(serverErrors);
      } else if (error.code === "FORBIDDEN") {
        onForbidden();
      } else if (error.code === "NOT_FOUND") {
        onNotFound();
      } else if (error.code === "VALIDATION") {
        setFormError("입력 내용을 확인해 주세요");
      } else if (error.code === "LIMIT_EXCEEDED") {
        // 한도 초과(O-7): 모달 안에 보여 주고 입력은 그대로 둡니다
        setFormError(error.message);
      } else {
        setFormError(PROCESS_FAILED_MESSAGE);
      }
    }
  }

  return (
    <Modal title="업무 등록" onClose={onClose}>
      <form className="form" ref={formRef} onSubmit={handleSubmit} noValidate>
        {formError && <p className="form__error-summary">{formError}</p>}

        <label className="field">
          <span className="field__label">제목 (필수)</span>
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
            rows={3}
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
          <span className="field__label">마감일 (필수)</span>
          <input
            className={`input input--narrow${errors.dueDate ? " input--error" : ""}`}
            type="date"
            name="dueDate"
            min={today}
            value={dueDate}
            onChange={(event) => setDueDate(event.target.value)}
            aria-invalid={errors.dueDate ? true : undefined}
          />
          {errors.dueDate && <span className="field__error">{errors.dueDate}</span>}
          <span className="field__help">오늘({formatDate(today)}, 한국 시간) 이전 날짜는 고를 수 없습니다</span>
        </label>

        {isLeader ? (
          <label className="field">
            <span className="field__label">담당자</span>
            <select
              className={`select${errors.assigneeId ? " input--error" : ""}`}
              name="assigneeId"
              value={assigneeId}
              onChange={(event) => setAssigneeId(event.target.value)}
              aria-invalid={errors.assigneeId ? true : undefined}
            >
              <option value="">담당자 없음</option>
              {members.map((member) => (
                <option key={member.userId} value={member.userId}>
                  {member.name} ({member.maskedEmail})
                </option>
              ))}
            </select>
            {errors.assigneeId && <span className="field__error">{errors.assigneeId}</span>}
          </label>
        ) : (
          <p className="notice">등록한 업무는 팀장이 담당자를 정합니다</p>
        )}

        <div className="modal__actions">
          <button className="btn btn--ghost" type="button" onClick={onClose}>
            취소
          </button>
          <button className="btn btn--primary" type="submit" disabled={submitting}>
            {submitting ? "등록하는 중…" : "등록"}
          </button>
        </div>
      </form>
    </Modal>
  );
}
