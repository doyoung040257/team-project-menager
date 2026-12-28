package com.teamplan.dto;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** 편집 시작 성공 (api-spec 6.6) */
@Getter
@AllArgsConstructor
public class LockResponse {

    /** 저장(6.8)할 때 돌려보냄 */
    private String lockToken;
    private Instant expiresAt;
}
