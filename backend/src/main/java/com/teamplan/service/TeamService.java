package com.teamplan.service;

import com.teamplan.dto.MemberItem;
import com.teamplan.dto.MemberListResponse;
import com.teamplan.dto.TeamHeader;
import com.teamplan.dto.TeamListItem;
import com.teamplan.dto.TeamListResponse;
import com.teamplan.entity.Team;
import com.teamplan.entity.TeamMember;
import com.teamplan.entity.User;
import com.teamplan.repository.TeamMemberRepository;
import com.teamplan.repository.TeamRepository;
import com.teamplan.repository.UserRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TeamService {

    /** 팀 인원 한도 (O-7) */
    private static final int MAX_MEMBERS_PER_TEAM = 10;

    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final UserRepository userRepository;
    private final EmailMasker emailMasker;

    /** 내 팀 목록 (api-spec 5.1). 현재 속한 팀만, 참여한 순서. 팀은 id 목록으로 한 번에 조회 */
    public TeamListResponse getMyTeams(Long userId) {
        List<TeamMember> memberships = teamMemberRepository.findByUserIdAndLeftAtIsNullOrderByJoinedAtAscIdAsc(userId);

        List<Long> teamIds = new ArrayList<>();
        for (TeamMember membership : memberships) {
            teamIds.add(membership.getTeamId());
        }
        Map<Long, Team> teamsById = new HashMap<>();
        for (Team team : teamRepository.findAllById(teamIds)) {
            teamsById.put(team.getId(), team);
        }

        List<TeamListItem> items = new ArrayList<>();
        for (TeamMember membership : memberships) {
            Team team = teamsById.get(membership.getTeamId());
            if (team == null) {
                throw new ApiException(ErrorCode.PROCESS_FAILED);
            }
            items.add(new TeamListItem(team.getId(), team.getName(), team.getColor(), membership.isLeader()));
        }
        return new TeamListResponse(items);
    }

    /** 팀 머리 (api-spec 5.3). 현재 팀원이 아니면 팀이 있어도 404 (P-1) */
    public TeamHeader getTeamHeader(Long teamId, Long userId) {
        TeamMember me = teamMemberRepository.findByTeamIdAndUserIdAndLeftAtIsNull(teamId, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));

        return new TeamHeader(
                team.getId(),
                team.getName(),
                team.getDescription(),
                team.getColor(),
                me.getRole(),
                me.isLeader());
    }

    /**
     * 팀원 목록 (api-spec 5.10). 현재 팀원만, 팀장 → 참여한 순서.
     * 접속 신호(W-09) 전이라 online·lastSeenAt·leaderAbsent는 고정값입니다(development-plan 0장).
     */
    public MemberListResponse getMembers(Long teamId, Long userId) {
        teamMemberRepository.findByTeamIdAndUserIdAndLeftAtIsNull(teamId, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));

        List<MemberItem> members = new ArrayList<>();
        for (TeamMember membership : teamMemberRepository.findByTeamIdOrderByRoleAscJoinedAtAscIdAsc(teamId)) {
            if (!membership.isCurrent()) {
                continue;
            }
            User user = userRepository.findById(membership.getUserId())
                    .orElseThrow(() -> new ApiException(ErrorCode.PROCESS_FAILED));
            members.add(new MemberItem(
                    user.getId(),
                    user.getName(),
                    emailMasker.mask(user.getEmail()),
                    membership.getRole(),
                    user.getId().equals(userId),
                    false,
                    null));
        }
        return new MemberListResponse(members.size(), MAX_MEMBERS_PER_TEAM, false, members);
    }
}
