/** 사람 이름 (ui-spec 5.2). 표시 이름은 서버가 만들고, 담당자가 없으면 "미배정" */
export default function PersonName({ person }) {
  if (!person) {
    return <span className="unassigned">미배정</span>;
  }
  if (person.state !== "MEMBER") {
    return <span className="left-member">{person.displayName}</span>;
  }
  return <>{person.displayName}</>;
}
