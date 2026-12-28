import { STATUS_LABEL } from "@/lib/format";

/** 읽기 전용 상태 알약 (design-guide 5.3, P-5). 상태 드롭다운(U-12)은 상태 변경 API(W-14)와 함께 붙입니다 */
export default function StatusPill({ status }) {
  return <span className={`status-pill status-pill--${status.toLowerCase()}`}>{STATUS_LABEL[status]}</span>;
}
