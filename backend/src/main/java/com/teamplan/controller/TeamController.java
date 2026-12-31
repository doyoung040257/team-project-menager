package com.teamplan.controller;

import com.teamplan.dto.MemberListResponse;
import com.teamplan.dto.TeamHeader;
import com.teamplan.dto.TeamListResponse;
import com.teamplan.service.TeamService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class TeamController {

    private final TeamService teamService;

    /** 내 팀 목록 (api-spec 5.1) */
    @GetMapping("/api/teams")
    public ResponseEntity<TeamListResponse> getMyTeams(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(teamService.getMyTeams(userId(jwt)));
    }

    /** 팀 머리 (api-spec 5.3) */
    @GetMapping("/api/teams/{teamId}")
    public ResponseEntity<TeamHeader> getTeamHeader(@AuthenticationPrincipal Jwt jwt, @PathVariable Long teamId) {
        TeamHeader response = teamService.getTeamHeader(teamId, userId(jwt));
        return ResponseEntity.ok(response);
    }

    /** 팀원 목록 (api-spec 5.10). 이번 단계는 읽기 전용, 담당자 선택 목록에 씀 */
    @GetMapping("/api/teams/{teamId}/members")
    public ResponseEntity<MemberListResponse> getMembers(@AuthenticationPrincipal Jwt jwt, @PathVariable Long teamId) {
        return ResponseEntity.ok(teamService.getMembers(teamId, userId(jwt)));
    }

    /**
     * 요청한 사람 = 서명·issuer·만료가 검증된 토큰의 sub(회원 id). 요청 본문의 값은 쓰지 않습니다.
     * 없거나 탈퇴한 회원의 토큰은 JwtUserConverter가 이미 401로 막았습니다.
     * 팀 소속·역할 권한은 Service가 이 id로 DB에서 확인합니다
     */
    private Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
