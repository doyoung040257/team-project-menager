package com.teamplan.entity;

/** 시도 제한 종류 (erd 3.2 attempt_failure.kind) */
public enum AttemptKind {
    LOGIN,
    PASSWORD_CHECK,
    INVITE
}
