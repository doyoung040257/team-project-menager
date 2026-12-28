import { formatDate, formatDateTime, STATUS_LABEL } from "@/lib/format";

function personName(person) {
  return person === null ? "미배정" : person.displayName;
}

/** 이력 한 줄의 "항목 · 이전 값 → 새 값" (ui-spec 6.10 ③) */
function describe(history) {
  if (history.type === "CREATED") {
    return `업무 등록 (마감일 ${formatDate(history.newDueDate)}, 담당자 ${personName(history.newAssignee)})`;
  }
  if (history.type === "STATUS") {
    return `상태 · ${STATUS_LABEL[history.oldStatus]} → ${STATUS_LABEL[history.newStatus]}`;
  }
  if (history.type === "ASSIGNEE") {
    return `담당자 · ${personName(history.oldAssignee)} → ${personName(history.newAssignee)}`;
  }
  return `마감일 · ${formatDate(history.oldDueDate)} → ${formatDate(history.newDueDate)}`;
}

/** 변경 이력 (F2). 등록부터 시간순, 수정·삭제 버튼 없음(D-3). 자동 변경은 "(자동)"(S-10) */
export default function HistoryList({ histories }) {
  return (
    <ol className="history">
      {histories.map((history) => (
        <li key={history.id} className={history.auto ? "history__item history__item--auto" : "history__item"}>
          <span className="history__time">{formatDateTime(history.createdAt)}</span>
          <span className="history__who">
            {history.actor.displayName}
            {history.auto ? " (자동)" : ""}
          </span>
          <span className="history__what">{describe(history)}</span>
        </li>
      ))}
    </ol>
  );
}
