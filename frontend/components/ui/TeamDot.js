/** 팀 색 점. 항상 팀 이름과 함께 씁니다(design-guide 2.6, G-3) */
export default function TeamDot({ color }) {
  return <span className="team-dot" style={{ "--team": `var(--team-${color.toLowerCase()})` }} aria-hidden="true" />;
}
