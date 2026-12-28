package com.teamplan.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.teamplan.entity.TeamRole;
import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** 팀원 목록 한 줄 (api-spec 5.10 members[]: MemberOption + 역할·나·접속 상태) */
@Getter
@AllArgsConstructor
public class MemberItem {

    private Long userId;
    private String name;
    private String maskedEmail;
    private TeamRole role;

    /** Lombok getter는 isMe()이고, JSON 이름은 명세대로 "isMe"로 지정합니다 */
    @JsonProperty("isMe")
    private boolean me;

    /** 접속 신호(W-09) 전이라 지금은 항상 false (development-plan 0장) */
    private boolean online;

    /** 접속 신호(W-09) 전이라 지금은 항상 null */
    private Instant lastSeenAt;
}
