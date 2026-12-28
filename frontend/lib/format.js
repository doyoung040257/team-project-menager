/** 상태 이름 (design-guide 5.3) */
export const STATUS_LABEL = { TODO: "할 일", DOING: "진행 중", DONE: "완료" };

/** "2026-12-22" → "2026.12.22" (U-32) */
export function formatDate(isoDate) {
  return isoDate.replaceAll("-", ".");
}

/** "2026-12-22T05:03:00Z" → "2026.12.22 14:03" (한국 시간, 24시간제, U-32) */
export function formatDateTime(isoDateTime) {
  const parts = new Intl.DateTimeFormat("en-CA", {
    timeZone: "Asia/Seoul",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
    hourCycle: "h23",
  }).formatToParts(new Date(isoDateTime));
  const value = {};
  for (const part of parts) {
    value[part.type] = part.value;
  }
  return `${value.year}.${value.month}.${value.day} ${value.hour}:${value.minute}`;
}

/** 한국 시간 기준 오늘 "YYYY-MM-DD" (D-2). 마감일 선택기의 최솟값에 씁니다 */
export function todayKst() {
  return new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Seoul" }).format(new Date());
}

/** 지연 D+1 / 임박 D-2 / 임박 오늘 (U-29). 판정은 서버가 합니다 */
export function badgeLabel(badge) {
  if (badge.type === "OVERDUE") {
    return `지연 D+${badge.days}`;
  }
  if (badge.days === 0) {
    return "임박 오늘";
  }
  return `임박 D-${badge.days}`;
}

/** 글자 수. 한글·이모지도 한 글자 (api-spec 1.4) */
export function charCount(value) {
  return Array.from(value).length;
}
