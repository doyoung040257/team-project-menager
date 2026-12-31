package com.teamplan.repository;

import com.teamplan.entity.TeamMember;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** 멤버십 (erd 3.4 team_member). leftAt이 비어 있으면 현재 팀원 */
public interface TeamMemberRepository extends JpaRepository<TeamMember, Long> {

    /** 그 팀에 속했던 사람 전체(떠난 팀원 포함). 팀장 → 참여 순서 → id ('LEADER'가 'MEMBER'보다 앞) */
    List<TeamMember> findByTeamIdOrderByRoleAscJoinedAtAscIdAsc(Long teamId);

    /** 그 사람이 지금 속한 팀의 멤버십 (내 업무, api-spec 6.1) */
    List<TeamMember> findByUserIdAndLeftAtIsNull(Long userId);

    /** 그 사람이 지금 속한 팀의 멤버십, 참여한 순서(내 팀 목록, api-spec 5.1) */
    List<TeamMember> findByUserIdAndLeftAtIsNullOrderByJoinedAtAscIdAsc(Long userId);

    /** 현재 팀원의 멤버십. 떠났거나 팀원이 아니면 비어 있음 */
    Optional<TeamMember> findByTeamIdAndUserIdAndLeftAtIsNull(Long teamId, Long userId);
}
