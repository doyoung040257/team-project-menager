package com.teamplan.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** 지연·임박 (api-spec 2.3) */
@Getter
@AllArgsConstructor
public class DeadlineBadge {

    private Type type;
    private int days;

    public enum Type {
        OVERDUE,
        IMMINENT
    }
}
