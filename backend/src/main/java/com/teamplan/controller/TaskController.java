package com.teamplan.controller;

import com.teamplan.dto.DashboardResponse;
import com.teamplan.dto.LockResponse;
import com.teamplan.dto.MyTaskListResponse;
import com.teamplan.dto.TaskAssigneeRequest;
import com.teamplan.dto.TaskCreateRequest;
import com.teamplan.dto.TaskDetailResponse;
import com.teamplan.dto.TaskListResponse;
import com.teamplan.dto.TaskRow;
import com.teamplan.dto.TaskStatusRequest;
import com.teamplan.dto.TaskUpdateRequest;
import com.teamplan.service.TaskService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 업무 API (api-spec 6장). 요청한 사람은 로그인 전 단계라 userId(jwt) (0장 결정 1) */
@RestController
@RequiredArgsConstructor
public class TaskController {

    private final TaskService taskService;

    /** 내 업무 (api-spec 6.1) */
    @GetMapping("/api/me/tasks")
    public ResponseEntity<MyTaskListResponse> getMyTasks(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "false") boolean includeDone) {
        return ResponseEntity.ok(taskService.getMyTasks(userId(jwt), includeDone));
    }

    /** 팀 대시보드 (api-spec 6.2) */
    @GetMapping("/api/teams/{teamId}/dashboard")
    public ResponseEntity<DashboardResponse> getDashboard(@AuthenticationPrincipal Jwt jwt, @PathVariable Long teamId) {
        return ResponseEntity.ok(taskService.getDashboard(teamId, userId(jwt)));
    }

    /** 팀 업무 목록 (api-spec 6.3) */
    @GetMapping("/api/teams/{teamId}/tasks")
    public ResponseEntity<TaskListResponse> getTeamTasks(@AuthenticationPrincipal Jwt jwt, @PathVariable Long teamId) {
        return ResponseEntity.ok(taskService.getTeamTasks(teamId, userId(jwt)));
    }

    /** 업무 등록 (api-spec 6.4). 성공하면 201 + TaskRow */
    @PostMapping("/api/teams/{teamId}/tasks")
    public ResponseEntity<TaskRow> createTask(@AuthenticationPrincipal Jwt jwt, @PathVariable Long teamId,
                                              @Valid @RequestBody TaskCreateRequest request) {
        TaskRow response = taskService.createTask(teamId, userId(jwt), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /** 업무 상세 (api-spec 6.5) */
    @GetMapping("/api/tasks/{taskId}")
    public ResponseEntity<TaskDetailResponse> getTask(@AuthenticationPrincipal Jwt jwt, @PathVariable Long taskId) {
        return ResponseEntity.ok(taskService.getTaskDetail(taskId, userId(jwt)));
    }

    /** 편집 시작 (api-spec 6.6) */
    @PostMapping("/api/tasks/{taskId}/lock")
    public ResponseEntity<LockResponse> acquireLock(@AuthenticationPrincipal Jwt jwt, @PathVariable Long taskId) {
        return ResponseEntity.ok(taskService.acquireLock(taskId, userId(jwt)));
    }

    /** 편집 취소, 수정 중단시키기 (api-spec 6.7). 성공하면 204 */
    @DeleteMapping("/api/tasks/{taskId}/lock")
    public ResponseEntity<Void> releaseLock(@AuthenticationPrincipal Jwt jwt, @PathVariable Long taskId) {
        taskService.releaseLock(taskId, userId(jwt));
        return ResponseEntity.noContent().build();
    }

    /** 업무 내용 수정 (api-spec 6.8) */
    @PatchMapping("/api/tasks/{taskId}")
    public ResponseEntity<TaskDetailResponse> updateTask(@AuthenticationPrincipal Jwt jwt, @PathVariable Long taskId,
                                                         @Valid @RequestBody TaskUpdateRequest request) {
        return ResponseEntity.ok(taskService.updateTask(taskId, userId(jwt), request));
    }

    /** 상태 변경 (api-spec 6.9) */
    @PatchMapping("/api/tasks/{taskId}/status")
    public ResponseEntity<TaskRow> changeStatus(@AuthenticationPrincipal Jwt jwt, @PathVariable Long taskId,
                                                @Valid @RequestBody TaskStatusRequest request) {
        return ResponseEntity.ok(taskService.changeStatus(taskId, userId(jwt), request));
    }

    /** 담당자 배정·변경·해제 (api-spec 6.10) */
    @PatchMapping("/api/tasks/{taskId}/assignee")
    public ResponseEntity<TaskRow> changeAssignee(@AuthenticationPrincipal Jwt jwt, @PathVariable Long taskId,
                                                  @RequestBody TaskAssigneeRequest request) {
        return ResponseEntity.ok(taskService.changeAssignee(taskId, userId(jwt), request));
    }

    /** 업무 삭제 (api-spec 6.11). 성공하면 204 */
    @DeleteMapping("/api/tasks/{taskId}")
    public ResponseEntity<Void> deleteTask(@AuthenticationPrincipal Jwt jwt, @PathVariable Long taskId) {
        taskService.deleteTask(taskId, userId(jwt));
        return ResponseEntity.noContent().build();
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
