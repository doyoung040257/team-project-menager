package com.teamplan.dto;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** 업무 상세의 유효한 잠금 (api-spec 6.5 lock). 잠금이 없으면 lock 자체가 null */
@Getter
@AllArgsConstructor
public class LockInfo {

    private Person lockedBy;
    private boolean lockedByMe;
    private Instant expiresAt;
}
