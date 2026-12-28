import Link from "next/link";

/** E-01: 존재 여부를 구분하지 않고 같은 문구 (ui-spec 7.3, P-1) */
export default function AccessDenied() {
  return (
    <div className="empty">
      <div className="placeholder-icon" aria-hidden="true" />
      <p className="empty__title">이 화면을 볼 수 없습니다</p>
      <p className="text-muted">팀을 떠났거나, 삭제되었거나, 없는 주소입니다.</p>
      <Link className="btn btn--primary" href="/">
        내 업무로
      </Link>
    </div>
  );
}
