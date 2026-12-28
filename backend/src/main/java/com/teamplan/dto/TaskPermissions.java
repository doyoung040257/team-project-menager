package com.teamplan.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** 업무 상세의 권한 플래그 (api-spec 6.5, prd 7.1). 역할만 보고 정합니다(잠금은 반영하지 않음) */
@Getter
@AllArgsConstructor
public class TaskPermissions {

    private boolean canEditContent;
    private boolean canChangeStatus;
    private boolean canAssign;
    private boolean canDelete;
    private boolean canForceUnlock;
}
