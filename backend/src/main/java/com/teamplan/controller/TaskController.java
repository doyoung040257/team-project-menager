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
import com.teamplan.repository.UserRepository;
import com.teamplan.service.TaskService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 업무 API (api-spec 6장). 요청한 사람은 로그인 전 단계라 UserRepository.CURRENT_USER_ID (0장 결정 1) */
@RestController
@RequiredArgsConstructor
public class TaskController {

    private final TaskService taskService;

    /** 내 업무 (api-spec 6.1) */
    @GetMapping("/api/me/tasks")
    public ResponseEntity<MyTaskListResponse> getMyTasks(
            @RequestParam(defaultValue = "false") boolean includeDone) {
        return ResponseEntity.ok(taskService.getMyTasks(UserRepository.CURRENT_USER_ID, includeDone));
    }

    /** 팀 대시보드 (api-spec 6.2) */
    @GetMapping("/api/teams/{teamId}/dashboard")
    public ResponseEntity<DashboardResponse> getDashboard(@PathVariable Long teamId) {
        return ResponseEntity.ok(taskService.getDashboard(teamId, UserRepository.CURRENT_USER_ID));
    }

    /** 팀 업무 목록 (api-spec 6.3) */
    @GetMapping("/api/teams/{teamId}/tasks")
    public ResponseEntity<TaskListResponse> getTeamTasks(@PathVariable Long teamId) {
        return ResponseEntity.ok(taskService.getTeamTasks(teamId, UserRepository.CURRENT_USER_ID));
    }

    /** 업무 등록 (api-spec 6.4). 성공하면 201 + TaskRow */
    @PostMapping("/api/teams/{teamId}/tasks")
    public ResponseEntity<TaskRow> createTask(@PathVariable Long teamId,
                                              @Valid @RequestBody TaskCreateRequest request) {
        TaskRow response = taskService.createTask(teamId, UserRepository.CURRENT_USER_ID, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /** 업무 상세 (api-spec 6.5) */
    @GetMapping("/api/tasks/{taskId}")
    public ResponseEntity<TaskDetailResponse> getTask(@PathVariable Long taskId) {
        return ResponseEntity.ok(taskService.getTaskDetail(taskId, UserRepository.CURRENT_USER_ID));
    }

    /** 편집 시작 (api-spec 6.6) */
    @PostMapping("/api/tasks/{taskId}/lock")
    public ResponseEntity<LockResponse> acquireLock(@PathVariable Long taskId) {
        return ResponseEntity.ok(taskService.acquireLock(taskId, UserRepository.CURRENT_USER_ID));
    }

    /** 편집 취소, 수정 중단시키기 (api-spec 6.7). 성공하면 204 */
    @DeleteMapping("/api/tasks/{taskId}/lock")
    public ResponseEntity<Void> releaseLock(@PathVariable Long taskId) {
        taskService.releaseLock(taskId, UserRepository.CURRENT_USER_ID);
        return ResponseEntity.noContent().build();
    }

    /** 업무 내용 수정 (api-spec 6.8) */
    @PatchMapping("/api/tasks/{taskId}")
    public ResponseEntity<TaskDetailResponse> updateTask(@PathVariable Long taskId,
                                                         @Valid @RequestBody TaskUpdateRequest request) {
        return ResponseEntity.ok(taskService.updateTask(taskId, UserRepository.CURRENT_USER_ID, request));
    }

    /** 상태 변경 (api-spec 6.9) */
    @PatchMapping("/api/tasks/{taskId}/status")
    public ResponseEntity<TaskRow> changeStatus(@PathVariable Long taskId,
                                                @Valid @RequestBody TaskStatusRequest request) {
        return ResponseEntity.ok(taskService.changeStatus(taskId, UserRepository.CURRENT_USER_ID, request));
    }

    /** 담당자 배정·변경·해제 (api-spec 6.10) */
    @PatchMapping("/api/tasks/{taskId}/assignee")
    public ResponseEntity<TaskRow> changeAssignee(@PathVariable Long taskId,
                                                  @RequestBody TaskAssigneeRequest request) {
        return ResponseEntity.ok(taskService.changeAssignee(taskId, UserRepository.CURRENT_USER_ID, request));
    }

    /** 업무 삭제 (api-spec 6.11). 성공하면 204 */
    @DeleteMapping("/api/tasks/{taskId}")
    public ResponseEntity<Void> deleteTask(@PathVariable Long taskId) {
        taskService.deleteTask(taskId, UserRepository.CURRENT_USER_ID);
        return ResponseEntity.noContent().build();
    }
}
