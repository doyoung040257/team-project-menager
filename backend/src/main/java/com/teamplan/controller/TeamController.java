package com.teamplan.controller;

import com.teamplan.dto.MemberListResponse;
import com.teamplan.dto.TeamHeader;
import com.teamplan.repository.UserRepository;
import com.teamplan.service.TeamService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class TeamController {

    private final TeamService teamService;

    /** 팀 머리 (api-spec 5.3) */
    @GetMapping("/api/teams/{teamId}")
    public ResponseEntity<TeamHeader> getTeamHeader(@PathVariable Long teamId) {
        TeamHeader response = teamService.getTeamHeader(teamId, UserRepository.CURRENT_USER_ID);
        return ResponseEntity.ok(response);
    }

    /** 팀원 목록 (api-spec 5.10). 이번 단계는 읽기 전용, 담당자 선택 목록에 씀 */
    @GetMapping("/api/teams/{teamId}/members")
    public ResponseEntity<MemberListResponse> getMembers(@PathVariable Long teamId) {
        return ResponseEntity.ok(teamService.getMembers(teamId, UserRepository.CURRENT_USER_ID));
    }
}
