import { badgeLabel } from "@/lib/format";

/** 지연은 빨간 배지, 임박은 주황 배지 (U-18, U-29). badge가 null이면 아무것도 그리지 않습니다 */
export default function DeadlineBadge({ badge }) {
  if (!badge) {
    return null;
  }
  const kind = badge.type === "OVERDUE" ? "overdue" : "soon";
  return <span className={`badge badge--${kind}`}>{badgeLabel(badge)}</span>;
}
