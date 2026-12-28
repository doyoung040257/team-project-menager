/**
 * 담당자가 팀을 떠난 완료 업무를 완료가 아닌 상태로 바꾸면 미배정이 됩니다(R-M6).
 * 이때는 요청 전에 확인 창(M-03 "완료를 취소할까요?")을 띄웁니다(ui-spec 6.13)
 */
export function needsLeftAssigneeConfirm(task, newStatus) {
  return task.status === "DONE" && newStatus !== "DONE" && task.assignee !== null && task.assignee.state !== "MEMBER";
}

/** 완료율(%)은 소수점 아래를 버립니다(ui-spec U-38) */
export function completionPercent(done, total) {
  if (total === 0) {
    return 0;
  }
  return Math.floor((done * 100) / total);
}
