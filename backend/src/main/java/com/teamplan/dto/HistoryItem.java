package com.teamplan.dto;

import com.teamplan.entity.HistoryType;
import com.teamplan.entity.TaskStatus;
import java.time.Instant;
import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** 변경 이력 한 줄 (api-spec 6.5 histories[]). 종류에 맞지 않는 칸은 null */
@Getter
@AllArgsConstructor
public class HistoryItem {

    private Long id;
    private Instant createdAt;
    private Person actor;
    /** true면 화면이 "(자동)"을 붙임 */
    private boolean auto;
    private HistoryType type;
    private TaskStatus oldStatus;
    private TaskStatus newStatus;
    private Person oldAssignee;
    private Person newAssignee;
    private LocalDate oldDueDate;
    private LocalDate newDueDate;
}
