"use client";

import { STATUS_LABEL } from "@/lib/format";

/**
 * 상태 드롭다운 (design-guide 5.3, U-12). 고르는 즉시 onChange("TODO"|"DOING"|"DONE")로 저장합니다.
 * 상태 색은 CSS가 선택된 option의 소문자 value로 고르므로 value를 소문자로 둡니다
 */
export default function StatusSelect({ status, disabled, onChange }) {
  return (
    <select
      className="select select--sm status"
      aria-label="상태"
      value={status.toLowerCase()}
      disabled={disabled}
      onChange={(event) => onChange(event.target.value.toUpperCase())}
    >
      <option value="todo">{STATUS_LABEL.TODO}</option>
      <option value="doing">{STATUS_LABEL.DOING}</option>
      <option value="done">{STATUS_LABEL.DONE}</option>
    </select>
  );
}
