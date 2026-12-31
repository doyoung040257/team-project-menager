package com.teamplan.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.teamplan.dto.TeamListItem;
import com.teamplan.dto.TeamListResponse;
import com.teamplan.entity.Team;
import com.teamplan.entity.TeamColor;
import com.teamplan.entity.TeamMember;
import com.teamplan.entity.TeamRole;
import com.teamplan.repository.TeamMemberRepository;
import com.teamplan.repository.TeamRepository;
import com.teamplan.repository.UserRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * TeamService.getMyTeams 단위 테스트 (api-spec 5.1 내 팀 목록).
 * 떠난 팀 제외·참여 순서 정렬은 Repository 쿼리 메서드 이름이 담당하므로,
 * 여기서는 Service가 그 메서드를 호출하고 받은 순서를 지키는지만 확인합니다. DB는 쓰지 않습니다.
 */
@ExtendWith(MockitoExtension.class)
class TeamServiceTest {

    private static final Long USER_ID = 1L;

    @Mock
    private TeamRepository teamRepository;
    @Mock
    private TeamMemberRepository teamMemberRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private EmailMasker emailMasker;

    private TeamService teamService;

    @BeforeEach
    void setUp() {
        teamService = new TeamService(teamRepository, teamMemberRepository, userRepository, emailMasker);
    }

    private Team team(Long id, String name, TeamColor color) {
        Team team = new Team();
        ReflectionTestUtils.setField(team, "id", id);
        ReflectionTestUtils.setField(team, "name", name);
        ReflectionTestUtils.setField(team, "color", color);
        return team;
    }

    private TeamMember membership(Long id, Long teamId, TeamRole role) {
        TeamMember member = new TeamMember();
        ReflectionTestUtils.setField(member, "id", id);
        ReflectionTestUtils.setField(member, "teamId", teamId);
        ReflectionTestUtils.setField(member, "userId", USER_ID);
        ReflectionTestUtils.setField(member, "role", role);
        ReflectionTestUtils.setField(member, "joinedAt", Instant.parse("2026-12-01T00:00:00Z"));
        return member;
    }

    @Test
    @DisplayName("5.1 Repository가 준 멤버십 순서(참여한 순서)대로 팀을 반환하고 현재 소속 조회 메서드를 호출한다")
    void getMyTeams_keepsMembershipOrder() {
        // teamRepository.findAllById가 멤버십 순서와 다른 순서로 돌려줘도 응답은 멤버십 순서를 따라야 한다
        List<TeamMember> memberships = new ArrayList<>();
        memberships.add(membership(11L, 2L, TeamRole.MEMBER));
        memberships.add(membership(12L, 1L, TeamRole.LEADER));
        memberships.add(membership(13L, 3L, TeamRole.MEMBER));
        when(teamMemberRepository.findByUserIdAndLeftAtIsNullOrderByJoinedAtAscIdAsc(USER_ID)).thenReturn(memberships);

        List<Team> teams = new ArrayList<>();
        teams.add(team(1L, "캡스톤 3조", TeamColor.BLUE));
        teams.add(team(3L, "스터디", TeamColor.GREEN));
        teams.add(team(2L, "웹프로그래밍 2팀", TeamColor.PINK));
        when(teamRepository.findAllById(List.of(2L, 1L, 3L))).thenReturn(teams);

        TeamListResponse response = teamService.getMyTeams(USER_ID);

        assertEquals(3, response.getTeams().size());
        assertEquals(2L, response.getTeams().get(0).getId());
        assertEquals("웹프로그래밍 2팀", response.getTeams().get(0).getName());
        assertEquals(TeamColor.PINK, response.getTeams().get(0).getColor());
        assertEquals(1L, response.getTeams().get(1).getId());
        assertEquals(3L, response.getTeams().get(2).getId());
        verify(teamMemberRepository).findByUserIdAndLeftAtIsNullOrderByJoinedAtAscIdAsc(USER_ID);
    }

    @Test
    @DisplayName("5.1 팀장 멤버십은 isLeader=true, 팀원 멤버십은 false")
    void getMyTeams_setsLeaderFlag() {
        List<TeamMember> memberships = new ArrayList<>();
        memberships.add(membership(11L, 1L, TeamRole.LEADER));
        memberships.add(membership(12L, 2L, TeamRole.MEMBER));
        when(teamMemberRepository.findByUserIdAndLeftAtIsNullOrderByJoinedAtAscIdAsc(USER_ID)).thenReturn(memberships);
        List<Team> teams = new ArrayList<>();
        teams.add(team(1L, "캡스톤 3조", TeamColor.BLUE));
        teams.add(team(2L, "웹프로그래밍 2팀", TeamColor.PINK));
        when(teamRepository.findAllById(List.of(1L, 2L))).thenReturn(teams);

        TeamListResponse response = teamService.getMyTeams(USER_ID);

        assertTrue(response.getTeams().get(0).isLeader());
        assertFalse(response.getTeams().get(1).isLeader());
    }

    @Test
    @DisplayName("5.1 속한 팀이 없으면 빈 목록이다(오류·null 아님)")
    void getMyTeams_noMembership_returnsEmptyList() {
        when(teamMemberRepository.findByUserIdAndLeftAtIsNullOrderByJoinedAtAscIdAsc(USER_ID))
                .thenReturn(new ArrayList<>());
        when(teamRepository.findAllById(new ArrayList<Long>())).thenReturn(new ArrayList<>());

        TeamListResponse response = teamService.getMyTeams(USER_ID);

        assertEquals(0, response.getTeams().size());
    }

    @Test
    @DisplayName("멤버십은 있는데 팀이 조회되지 않으면 PROCESS_FAILED")
    void getMyTeams_teamMissing_throwsProcessFailed() {
        List<TeamMember> memberships = new ArrayList<>();
        memberships.add(membership(11L, 1L, TeamRole.LEADER));
        memberships.add(membership(12L, 2L, TeamRole.MEMBER));
        when(teamMemberRepository.findByUserIdAndLeftAtIsNullOrderByJoinedAtAscIdAsc(USER_ID)).thenReturn(memberships);
        List<Team> teams = new ArrayList<>();
        teams.add(team(1L, "캡스톤 3조", TeamColor.BLUE));
        when(teamRepository.findAllById(List.of(1L, 2L))).thenReturn(teams);

        ApiException exception = assertThrows(ApiException.class, () -> teamService.getMyTeams(USER_ID));

        assertEquals(ErrorCode.PROCESS_FAILED, exception.getErrorCode());
        verify(teamMemberRepository, never()).findByTeamIdAndUserIdAndLeftAtIsNull(1L, USER_ID);
    }

    @Test
    @DisplayName("5.1 응답 JSON의 키는 isLeader(leader 아님)이고 color는 BLUE 같은 문자열이다")
    void teamListResponse_serializesAsSpec() throws Exception {
        List<TeamListItem> items = new ArrayList<>();
        items.add(new TeamListItem(1L, "캡스톤 3조", TeamColor.BLUE, true));
        items.add(new TeamListItem(2L, "웹프로그래밍 2팀", TeamColor.PINK, false));

        JsonNode root = JsonMapper.builder().build().readTree(
                JsonMapper.builder().build().writeValueAsString(new TeamListResponse(items)));

        JsonNode first = root.get("teams").get(0);
        assertEquals(1L, first.get("id").asLong());
        assertEquals("캡스톤 3조", first.get("name").asString());
        assertTrue(first.get("color").isString());
        assertEquals("BLUE", first.get("color").asString());
        assertTrue(first.get("isLeader").asBoolean());
        assertFalse(first.has("leader"));
        assertFalse(root.get("teams").get(1).get("isLeader").asBoolean());
    }
}
