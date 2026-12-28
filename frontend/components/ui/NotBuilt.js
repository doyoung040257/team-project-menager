/** 아직 만들지 않은 화면 자리 (development-plan의 해당 작업에서 바꿉니다) */
export default function NotBuilt({ screen, task }) {
  return (
    <div className="empty">
      <p className="empty__title">{screen} 화면은 아직 만들지 않았습니다</p>
      <p className="text-muted">개발 계획 {task}에서 만듭니다.</p>
    </div>
  );
}
