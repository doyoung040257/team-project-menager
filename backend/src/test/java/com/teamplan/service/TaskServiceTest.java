package com.teamplan.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.teamplan.dto.FieldErrorItem;
import com.teamplan.dto.FilterMember;
import com.teamplan.dto.HistoryItem;
import com.teamplan.dto.MemberOption;
import com.teamplan.dto.Person;
import com.teamplan.dto.TaskCreateRequest;
import com.teamplan.dto.TaskDetailResponse;
import com.teamplan.dto.TaskListResponse;
import com.teamplan.dto.TaskRow;
import com.teamplan.dto.TaskStatusRequest;
import com.teamplan.dto.DeadlineBadge;
import com.teamplan.entity.HistoryType;
import com.teamplan.entity.Task;
import com.teamplan.entity.TaskHistory;
import com.teamplan.entity.TaskStatus;
import com.teamplan.entity.Team;
import com.teamplan.entity.TeamMember;
import com.teamplan.entity.TeamRole;
import com.teamplan.entity.User;
import com.teamplan.repository.TaskHistoryRepository;
import com.teamplan.repository.TaskRepository;
import com.teamplan.repository.TeamMemberRepository;
import com.teamplan.repository.TeamRepository;
import com.teamplan.repository.UserRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * TaskService 단위 테스트: 업무 등록(6.4), 팀 업무 목록(6.3), 업무 상세(6.5), 상태 변경(6.9).
 * 실제 TaskService 메서드를 부르고 Repository만 Mockito로 가짜로 만듭니다. Spring 컨텍스트와 MySQL은 쓰지 않습니다.
 *
 * 공통 데이터 (팀 1 "캡스톤 3조")
 *   1 김민지 팀장 / 2 이서연 팀원 / 3 박준호 팀원 / 4 한지우 떠난 팀원 / 9 다른 팀만 속한 사람(팀 1의 팀원 아님)
 */
@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final Long TEAM_ID = 1L;
    private static final Long LEADER_ID = 1L;
    private static final Long MEMBER_ID = 2L;
    private static final Long OTHER_MEMBER_ID = 3L;
    private static final Long LEFT_MEMBER_ID = 4L;
    private static final Long OUTSIDER_ID = 9L;
    private static final Long TASK_ID = 10L;

    @Mock
    private TaskRepository taskRepository;
    @Mock
    private TaskHistoryRepository taskHistoryRepository;
    @Mock
    private TeamRepository teamRepository;
    @Mock
    private TeamMemberRepository teamMemberRepository;
    @Mock
    private UserRepository userRepository;

    private TaskService taskService;
    private Team team;
    private LocalDate today;
    private final List<TeamMember> memberships = new ArrayList<>();

    @BeforeEach
    void setUp() {
        // EmailMasker는 의존 객체가 없는 계산 클래스라 실제 객체를 씁니다
        taskService = new TaskService(taskRepository, taskHistoryRepository, teamRepository, teamMemberRepository,
                userRepository, new EmailMasker());
        today = LocalDate.now(KST);
        team = team(TEAM_ID, "캡스톤 3조");

        memberships.add(membership(1L, TEAM_ID, LEADER_ID, TeamRole.LEADER, null));
        memberships.add(membership(2L, TEAM_ID, MEMBER_ID, TeamRole.MEMBER, null));
        memberships.add(membership(3L, TEAM_ID, OTHER_MEMBER_ID, TeamRole.MEMBER, null));
        memberships.add(membership(4L, TEAM_ID, LEFT_MEMBER_ID, TeamRole.MEMBER, Instant.parse("2026-12-20T00:00:00Z")));
        memberships.add(membership(5L, 2L, OUTSIDER_ID, TeamRole.LEADER, null));

        List<User> users = new ArrayList<>();
        users.add(user(LEADER_ID, "김민지", "kim@mail.com"));
        users.add(user(MEMBER_ID, "이서연", "seoyeon@gmail.com"));
        users.add(user(OTHER_MEMBER_ID, "박준호", "junho@naver.com"));
        users.add(user(LEFT_MEMBER_ID, "한지우", "jiwoo@gmail.com"));
        users.add(user(OUTSIDER_ID, "최다른", "other@gmail.com"));

        // team_member 조회는 DB처럼 위 목록에서 찾아 답합니다(현재 팀원 = leftAt이 비어 있음).
        // 테스트마다 부르는 조회가 달라 공통 데이터만 lenient로 둡니다
        lenient().when(teamMemberRepository.findByTeamIdAndUserIdAndLeftAtIsNull(anyLong(), anyLong()))
                .thenAnswer(invocation -> findCurrentMembership(invocation.getArgument(0), invocation.getArgument(1)));
        lenient().when(teamMemberRepository.findByTeamIdOrderByRoleAscJoinedAtAscIdAsc(anyLong()))
                .thenAnswer(invocation -> findMembershipsOfTeam(invocation.getArgument(0)));
        lenient().when(userRepository.findAll()).thenReturn(users);
    }

    // ===================================================================
    // 6.4 업무 등록
    // ===================================================================

    @Nested
    @DisplayName("createTask — 업무 등록 (api-spec 6.4)")
    class CreateTask {

        @Test
        @DisplayName("정상: 팀원이 담당자 없이 등록하면 TODO·미배정으로 저장하고 등록 이력을 남긴다")
        void memberCreatesUnassignedTask() {
            givenTeamLocked();
            when(taskRepository.countByTeamId(TEAM_ID)).thenReturn(0L);
            givenSaveAssignsId(100L);
            TaskCreateRequest request = createRequest("  발표 자료 초안  ", null, today.plusDays(5), null);

            TaskRow row = taskService.createTask(TEAM_ID, MEMBER_ID, request);

            assertEquals(100L, row.getId());
            assertEquals("발표 자료 초안", row.getTitle());
            assertEquals(TaskStatus.TODO, row.getStatus());
            assertNull(row.getAssignee());
            assertNull(row.getBadge());
            assertFalse(row.isCanChangeStatus(), "미배정 업무의 상태는 팀장만 바꿀 수 있음(P-4)");

            ArgumentCaptor<Task> savedTask = ArgumentCaptor.forClass(Task.class);
            verify(taskRepository).save(savedTask.capture());
            assertEquals(TEAM_ID, savedTask.getValue().getTeamId());
            assertEquals(MEMBER_ID, savedTask.getValue().getCreatorId());
            assertEquals("", savedTask.getValue().getDescription(), "설명이 없으면 빈 문자열");
            assertNull(savedTask.getValue().getAssigneeId());

            ArgumentCaptor<TaskHistory> savedHistory = ArgumentCaptor.forClass(TaskHistory.class);
            verify(taskHistoryRepository).save(savedHistory.capture());
            assertEquals(HistoryType.CREATED, savedHistory.getValue().getType());
            assertEquals(100L, savedHistory.getValue().getTaskId());
            assertEquals(MEMBER_ID, savedHistory.getValue().getActorId());
            assertEquals(today.plusDays(5), savedHistory.getValue().getNewDueDate());
            assertNull(savedHistory.getValue().getNewAssigneeId());
        }

        @Test
        @DisplayName("정상: 팀장이 담당자를 정해 등록하면 담당자가 들어간 TaskRow를 돌려주고 이력에도 처음 담당자를 남긴다")
        void leaderCreatesTaskWithAssignee() {
            givenTeamLocked();
            when(taskRepository.countByTeamId(TEAM_ID)).thenReturn(3L);
            givenSaveAssignsId(101L);
            TaskCreateRequest request = createRequest("참고 문헌 정리", "논문 5편", today.plusDays(7), MEMBER_ID);

            TaskRow row = taskService.createTask(TEAM_ID, LEADER_ID, request);

            assertNotNull(row.getAssignee());
            assertEquals(MEMBER_ID, row.getAssignee().getUserId());
            assertEquals("이서연", row.getAssignee().getDisplayName());
            assertEquals(Person.State.MEMBER, row.getAssignee().getState());
            assertTrue(row.isCanChangeStatus());

            ArgumentCaptor<TaskHistory> savedHistory = ArgumentCaptor.forClass(TaskHistory.class);
            verify(taskHistoryRepository).save(savedHistory.capture());
            assertEquals(MEMBER_ID, savedHistory.getValue().getNewAssigneeId());
        }

        @Test
        @DisplayName("정상(경계): 마감일이 오늘이고 업무가 499개면 등록되고 '임박 오늘' 배지가 붙는다")
        void dueTodayAndLastSlot() {
            givenTeamLocked();
            when(taskRepository.countByTeamId(TEAM_ID)).thenReturn(499L);
            givenSaveAssignsId(102L);
            TaskCreateRequest request = createRequest("오늘 마감", "가".repeat(1000), today, null);

            TaskRow row = taskService.createTask(TEAM_ID, MEMBER_ID, request);

            assertEquals(DeadlineBadge.Type.IMMINENT, row.getBadge().getType());
            assertEquals(0, row.getBadge().getDays());
            verify(taskRepository).save(any(Task.class));
        }

        @Test
        @DisplayName("실패: 팀원이 아니면 팀이 있어도 404 NOT_FOUND, 저장하지 않는다")
        void outsiderGetsNotFound() {
            TaskCreateRequest request = createRequest("제목", null, today.plusDays(1), null);

            ApiException e = assertThrows(ApiException.class,
                    () -> taskService.createTask(TEAM_ID, OUTSIDER_ID, request));

            assertError(e, ErrorCode.NOT_FOUND, HttpStatus.NOT_FOUND);
            verifyNothingSaved();
        }

        @Test
        @DisplayName("실패: 떠난 팀원은 404 NOT_FOUND (R-P4)")
        void leftMemberGetsNotFound() {
            TaskCreateRequest request = createRequest("제목", null, today.plusDays(1), null);

            ApiException e = assertThrows(ApiException.class,
                    () -> taskService.createTask(TEAM_ID, LEFT_MEMBER_ID, request));

            assertError(e, ErrorCode.NOT_FOUND, HttpStatus.NOT_FOUND);
            verifyNothingSaved();
        }

        @Test
        @DisplayName("실패: 팀원이 assigneeId를 보내면 403 FORBIDDEN, 저장하지 않는다 (P-6)")
        void memberSendingAssigneeGetsForbidden() {
            givenTeamLocked();
            TaskCreateRequest request = createRequest("제목", null, today.plusDays(1), MEMBER_ID);

            ApiException e = assertThrows(ApiException.class,
                    () -> taskService.createTask(TEAM_ID, MEMBER_ID, request));

            assertError(e, ErrorCode.FORBIDDEN, HttpStatus.FORBIDDEN);
            verifyNothingSaved();
        }

        @Test
        @DisplayName("실패: 설명 1,001자와 지난 마감일은 400 VALIDATION, 칸별 오류를 한 번에 보내고 저장하지 않는다")
        void invalidDescriptionAndPastDueDate() {
            givenTeamLocked();
            TaskCreateRequest request = createRequest("제목", "가".repeat(1001), today.minusDays(1), null);

            ApiException e = assertThrows(ApiException.class,
                    () -> taskService.createTask(TEAM_ID, MEMBER_ID, request));

            assertError(e, ErrorCode.VALIDATION, HttpStatus.BAD_REQUEST);
            List<FieldErrorItem> fieldErrors = e.getFieldErrors();
            assertEquals(2, fieldErrors.size());
            assertEquals("description", fieldErrors.get(0).getField());
            assertEquals("1,000자 이하로 입력해 주세요", fieldErrors.get(0).getMessage());
            assertEquals("dueDate", fieldErrors.get(1).getField());
            assertEquals("오늘 이후 날짜를 선택해 주세요", fieldErrors.get(1).getMessage());
            verify(taskRepository, never()).countByTeamId(anyLong());
            verifyNothingSaved();
        }

        @Test
        @DisplayName("실패: 팀장이 떠난 팀원을 담당자로 고르면 400 VALIDATION assigneeId 칸 오류")
        void leaderChoosingLeftMemberAsAssignee() {
            givenTeamLocked();
            TaskCreateRequest request = createRequest("제목", null, today.plusDays(1), LEFT_MEMBER_ID);

            ApiException e = assertThrows(ApiException.class,
                    () -> taskService.createTask(TEAM_ID, LEADER_ID, request));

            assertError(e, ErrorCode.VALIDATION, HttpStatus.BAD_REQUEST);
            assertEquals(1, e.getFieldErrors().size());
            assertEquals("assigneeId", e.getFieldErrors().get(0).getField());
            assertEquals("현재 팀원이 아닙니다. 다시 선택해 주세요", e.getFieldErrors().get(0).getMessage());
            verifyNothingSaved();
        }

        @Test
        @DisplayName("실패: 팀 업무가 이미 500개면 409 LIMIT_EXCEEDED(TASKS_PER_TEAM, 500), 저장하지 않는다 (O-7)")
        void taskLimitExceeded() {
            givenTeamLocked();
            when(taskRepository.countByTeamId(TEAM_ID)).thenReturn(500L);
            TaskCreateRequest request = createRequest("제목", null, today.plusDays(1), null);

            ApiException e = assertThrows(ApiException.class,
                    () -> taskService.createTask(TEAM_ID, MEMBER_ID, request));

            assertError(e, ErrorCode.LIMIT_EXCEEDED, HttpStatus.CONFLICT);
            assertEquals("팀의 업무는 최대 500개까지 등록할 수 있습니다", e.getMessage());
            Map<String, Object> details = e.getDetails();
            assertEquals("TASKS_PER_TEAM", details.get("limit"));
            assertEquals(500, details.get("max"));
            verifyNothingSaved();
        }
    }

    // ===================================================================
    // 6.3 팀 업무 목록
    // ===================================================================

    @Nested
    @DisplayName("getTeamTasks — 팀 업무 목록 (api-spec 6.3)")
    class GetTeamTasks {

        @Test
        @DisplayName("정상: 팀원이 보면 배지·담당자 표시·상태 변경 가능 여부가 정책대로 계산된다")
        void memberSeesRowsWithPolicyValues() {
            Task overdueMine = task(11L, today.minusDays(1), TaskStatus.TODO, MEMBER_ID, LEADER_ID);
            Task imminentUnassigned = task(12L, today.plusDays(2), TaskStatus.DOING, null, MEMBER_ID);
            Task laterOthers = task(13L, today.plusDays(3), TaskStatus.TODO, OTHER_MEMBER_ID, LEADER_ID);
            Task doneByLeftMember = task(14L, today.minusDays(5), TaskStatus.DONE, LEFT_MEMBER_ID, LEADER_ID);
            when(taskRepository.findByTeamIdOrderByDueDateAscCreatedAtAscIdAsc(TEAM_ID))
                    .thenReturn(List.of(doneByLeftMember, overdueMine, imminentUnassigned, laterOthers));

            TaskListResponse response = taskService.getTeamTasks(TEAM_ID, MEMBER_ID);

            List<TaskRow> rows = response.getTasks();
            assertEquals(4, rows.size());

            TaskRow done = rows.get(0);
            assertNull(done.getBadge(), "완료 업무는 지연이어도 배지 없음");
            assertEquals("한지우 (나간 팀원)", done.getAssignee().getDisplayName());
            assertEquals(Person.State.LEFT, done.getAssignee().getState());
            assertFalse(done.isCanChangeStatus());

            TaskRow overdue = rows.get(1);
            assertEquals(DeadlineBadge.Type.OVERDUE, overdue.getBadge().getType());
            assertEquals(1, overdue.getBadge().getDays());
            assertTrue(overdue.isCanChangeStatus(), "내가 담당자");

            TaskRow imminent = rows.get(2);
            assertEquals(DeadlineBadge.Type.IMMINENT, imminent.getBadge().getType());
            assertEquals(2, imminent.getBadge().getDays());
            assertNull(imminent.getAssignee());
            assertFalse(imminent.isCanChangeStatus(), "미배정은 팀장만");

            TaskRow later = rows.get(3);
            assertNull(later.getBadge(), "3일 남으면 배지 없음");
            assertFalse(later.isCanChangeStatus(), "다른 사람의 업무");
        }

        @Test
        @DisplayName("정상: 담당자 필터 선택지는 현재 팀원만 팀장 → 참여 순서로 담는다")
        void filterMembersAreCurrentMembersOnly() {
            when(taskRepository.findByTeamIdOrderByDueDateAscCreatedAtAscIdAsc(TEAM_ID)).thenReturn(List.of());

            TaskListResponse response = taskService.getTeamTasks(TEAM_ID, MEMBER_ID);

            assertTrue(response.getTasks().isEmpty());
            List<FilterMember> filterMembers = response.getFilterMembers();
            assertEquals(3, filterMembers.size());
            assertEquals(LEADER_ID, filterMembers.get(0).getUserId());
            assertEquals("김민지", filterMembers.get(0).getDisplayName());
            assertEquals(MEMBER_ID, filterMembers.get(1).getUserId());
            assertEquals(OTHER_MEMBER_ID, filterMembers.get(2).getUserId());
        }

        @Test
        @DisplayName("정상: 팀장이 보면 모든 업무의 상태를 바꿀 수 있다")
        void leaderCanChangeEveryStatus() {
            Task unassigned = task(12L, today.plusDays(5), TaskStatus.TODO, null, MEMBER_ID);
            Task others = task(13L, today.plusDays(5), TaskStatus.TODO, OTHER_MEMBER_ID, MEMBER_ID);
            when(taskRepository.findByTeamIdOrderByDueDateAscCreatedAtAscIdAsc(TEAM_ID))
                    .thenReturn(List.of(unassigned, others));

            TaskListResponse response = taskService.getTeamTasks(TEAM_ID, LEADER_ID);

            assertTrue(response.getTasks().get(0).isCanChangeStatus());
            assertTrue(response.getTasks().get(1).isCanChangeStatus());
        }

        @Test
        @DisplayName("실패: 팀원이 아니면 404 NOT_FOUND, 업무를 읽지 않는다")
        void outsiderGetsNotFound() {
            ApiException e = assertThrows(ApiException.class, () -> taskService.getTeamTasks(TEAM_ID, OUTSIDER_ID));

            assertError(e, ErrorCode.NOT_FOUND, HttpStatus.NOT_FOUND);
            verify(taskRepository, never()).findByTeamIdOrderByDueDateAscCreatedAtAscIdAsc(anyLong());
        }
    }

    // ===================================================================
    // 6.5 업무 상세
    // ===================================================================

    @Nested
    @DisplayName("getTaskDetail — 업무 상세 (api-spec 6.5)")
    class GetTaskDetail {

        @Test
        @DisplayName("정상: 등록자인 팀원이 다른 사람에게 배정된 업무를 보면 수정만 가능하고 담당자 선택지는 비어 있다")
        void creatorMemberPermissions() {
            Task task = task(TASK_ID, today.plusDays(4), TaskStatus.DOING, OTHER_MEMBER_ID, MEMBER_ID);
            when(taskRepository.findById(TASK_ID)).thenReturn(Optional.of(task));
            when(teamRepository.findById(TEAM_ID)).thenReturn(Optional.of(team));
            TaskHistory created = TaskHistory.created(TASK_ID, MEMBER_ID, task.getDueDate(), OTHER_MEMBER_ID,
                    Instant.parse("2026-12-20T01:00:00Z"));
            ReflectionTestUtils.setField(created, "id", 101L);
            when(taskHistoryRepository.findByTaskIdOrderByCreatedAtAscIdAsc(TASK_ID)).thenReturn(List.of(created));

            TaskDetailResponse detail = taskService.getTaskDetail(TASK_ID, MEMBER_ID);

            assertEquals(TASK_ID, detail.getId());
            assertEquals("캡스톤 3조", detail.getTeam().getName());
            assertEquals("이서연", detail.getCreator().getDisplayName());
            assertEquals("박준호", detail.getAssignee().getDisplayName());
            assertNull(detail.getLock());
            assertTrue(detail.getPermissions().isCanEditContent(), "등록자(P-2)");
            assertFalse(detail.getPermissions().isCanChangeStatus());
            assertFalse(detail.getPermissions().isCanAssign());
            assertFalse(detail.getPermissions().isCanDelete(), "담당자가 있으면 등록자는 삭제 불가");
            assertFalse(detail.getPermissions().isCanForceUnlock());
            assertTrue(detail.getAssigneeOptions().isEmpty());
            assertTrue(detail.getComments().isEmpty());

            assertEquals(1, detail.getHistories().size());
            HistoryItem history = detail.getHistories().get(0);
            assertEquals(HistoryType.CREATED, history.getType());
            assertEquals("이서연", history.getActor().getDisplayName());
            assertEquals("박준호", history.getNewAssignee().getDisplayName());
            assertEquals(task.getDueDate(), history.getNewDueDate());
        }

        @Test
        @DisplayName("정상: 팀장이 다른 사람이 잠근 업무를 보면 모든 권한·수정 중단 가능, 선택지는 현재 팀원과 가린 이메일")
        void leaderSeesLockAndOptions() {
            Task task = task(TASK_ID, today.plusDays(4), TaskStatus.TODO, null, MEMBER_ID);
            Instant expiresAt = Instant.now().plusSeconds(300);
            task.lock(OTHER_MEMBER_ID, "token-1", expiresAt);
            when(taskRepository.findById(TASK_ID)).thenReturn(Optional.of(task));
            when(teamRepository.findById(TEAM_ID)).thenReturn(Optional.of(team));
            when(taskHistoryRepository.findByTaskIdOrderByCreatedAtAscIdAsc(TASK_ID)).thenReturn(List.of());

            TaskDetailResponse detail = taskService.getTaskDetail(TASK_ID, LEADER_ID);

            assertNotNull(detail.getLock());
            assertEquals("박준호", detail.getLock().getLockedBy().getDisplayName());
            assertFalse(detail.getLock().isLockedByMe());
            assertEquals(expiresAt, detail.getLock().getExpiresAt());
            assertTrue(detail.getPermissions().isCanEditContent());
            assertTrue(detail.getPermissions().isCanChangeStatus());
            assertTrue(detail.getPermissions().isCanAssign());
            assertTrue(detail.getPermissions().isCanDelete());
            assertTrue(detail.getPermissions().isCanForceUnlock());

            List<MemberOption> options = detail.getAssigneeOptions();
            assertEquals(3, options.size(), "떠난 팀원은 선택지에 없음");
            assertEquals("김민지", options.get(0).getName());
            assertEquals("k***@mail.com", options.get(0).getMaskedEmail());
            assertEquals("seo***@gmail.com", options.get(1).getMaskedEmail());
            assertEquals("jun***@naver.com", options.get(2).getMaskedEmail());
        }

        @Test
        @DisplayName("실패: 없는 업무는 404 NOT_FOUND")
        void missingTask() {
            when(taskRepository.findById(TASK_ID)).thenReturn(Optional.empty());

            ApiException e = assertThrows(ApiException.class, () -> taskService.getTaskDetail(TASK_ID, MEMBER_ID));

            assertError(e, ErrorCode.NOT_FOUND, HttpStatus.NOT_FOUND);
        }

        @Test
        @DisplayName("실패: 다른 팀의 업무는 있어도 404 NOT_FOUND, 이력을 읽지 않는다 (P-1)")
        void taskOfOtherTeam() {
            Task task = task(TASK_ID, today.plusDays(4), TaskStatus.TODO, null, LEADER_ID);
            when(taskRepository.findById(TASK_ID)).thenReturn(Optional.of(task));

            ApiException e = assertThrows(ApiException.class, () -> taskService.getTaskDetail(TASK_ID, OUTSIDER_ID));

            assertError(e, ErrorCode.NOT_FOUND, HttpStatus.NOT_FOUND);
            verify(taskHistoryRepository, never()).findByTaskIdOrderByCreatedAtAscIdAsc(anyLong());
        }
    }

    // ===================================================================
    // 6.9 상태 변경
    // ===================================================================

    @Nested
    @DisplayName("changeStatus — 상태 변경 (api-spec 6.9)")
    class ChangeStatus {

        @Test
        @DisplayName("정상: 담당자가 TODO → DOING으로 바꾸면 상태가 바뀌고 STATUS 이력을 남긴다")
        void assigneeChangesStatus() {
            Task task = task(TASK_ID, today.plusDays(5), TaskStatus.TODO, MEMBER_ID, LEADER_ID);
            givenTaskForUpdate(task);

            TaskRow row = taskService.changeStatus(TASK_ID, MEMBER_ID, statusRequest(TaskStatus.DOING));

            assertEquals(TaskStatus.DOING, row.getStatus());
            assertEquals(TaskStatus.DOING, task.getStatus());
            ArgumentCaptor<TaskHistory> savedHistory = ArgumentCaptor.forClass(TaskHistory.class);
            verify(taskHistoryRepository).save(savedHistory.capture());
            assertEquals(HistoryType.STATUS, savedHistory.getValue().getType());
            assertEquals(MEMBER_ID, savedHistory.getValue().getActorId());
            assertEquals(TaskStatus.TODO, savedHistory.getValue().getOldStatus());
            assertEquals(TaskStatus.DOING, savedHistory.getValue().getNewStatus());
            assertFalse(savedHistory.getValue().isAuto());
        }

        @Test
        @DisplayName("정상: 팀장은 미배정 업무의 상태를 바꿀 수 있다")
        void leaderChangesUnassignedTask() {
            Task task = task(TASK_ID, today.plusDays(5), TaskStatus.TODO, null, MEMBER_ID);
            givenTaskForUpdate(task);

            TaskRow row = taskService.changeStatus(TASK_ID, LEADER_ID, statusRequest(TaskStatus.DONE));

            assertEquals(TaskStatus.DONE, row.getStatus());
            assertNull(row.getBadge(), "완료되면 배지 없음");
            verify(taskHistoryRepository).save(any(TaskHistory.class));
        }

        @Test
        @DisplayName("정상: 지금과 같은 상태면 200처럼 TaskRow를 돌려주고 이력을 남기지 않는다 (API-1)")
        void sameStatusSavesNothing() {
            Task task = task(TASK_ID, today.plusDays(5), TaskStatus.DOING, MEMBER_ID, LEADER_ID);
            givenTaskForUpdate(task);

            TaskRow row = taskService.changeStatus(TASK_ID, MEMBER_ID, statusRequest(TaskStatus.DOING));

            assertEquals(TaskStatus.DOING, row.getStatus());
            assertEquals(TaskStatus.DOING, task.getStatus());
            verify(taskHistoryRepository, never()).save(any());
        }

        @Test
        @DisplayName("정상: 내가 잡은 잠금이 있어도 상태를 바꿀 수 있다 (U-23)")
        void ownLockDoesNotBlock() {
            Task task = task(TASK_ID, today.plusDays(5), TaskStatus.TODO, MEMBER_ID, LEADER_ID);
            task.lock(MEMBER_ID, "my-token", Instant.now().plusSeconds(300));
            givenTaskForUpdate(task);

            TaskRow row = taskService.changeStatus(TASK_ID, MEMBER_ID, statusRequest(TaskStatus.DOING));

            assertEquals(TaskStatus.DOING, row.getStatus());
        }

        @Test
        @DisplayName("정상: 다른 사람의 잠금이 만료됐으면 상태를 바꿀 수 있다")
        void expiredLockDoesNotBlock() {
            Task task = task(TASK_ID, today.plusDays(5), TaskStatus.TODO, MEMBER_ID, LEADER_ID);
            task.lock(OTHER_MEMBER_ID, "old-token", Instant.now().minusSeconds(1));
            givenTaskForUpdate(task);

            TaskRow row = taskService.changeStatus(TASK_ID, MEMBER_ID, statusRequest(TaskStatus.DOING));

            assertEquals(TaskStatus.DOING, row.getStatus());
        }

        @Test
        @DisplayName("정상: 떠난 팀원이 담당한 완료 업무를 팀장이 TODO로 되돌리면 미배정이 되고 자동 담당자 이력을 남긴다 (R-M6)")
        void undoDoneOfLeftAssigneeUnassigns() {
            Task task = task(TASK_ID, today.plusDays(5), TaskStatus.DONE, LEFT_MEMBER_ID, LEADER_ID);
            givenTaskForUpdate(task);

            TaskRow row = taskService.changeStatus(TASK_ID, LEADER_ID, statusRequest(TaskStatus.TODO));

            assertEquals(TaskStatus.TODO, row.getStatus());
            assertNull(row.getAssignee());
            assertNull(task.getAssigneeId());

            ArgumentCaptor<TaskHistory> savedHistory = ArgumentCaptor.forClass(TaskHistory.class);
            verify(taskHistoryRepository, times(2)).save(savedHistory.capture());
            TaskHistory statusHistory = savedHistory.getAllValues().get(0);
            TaskHistory assigneeHistory = savedHistory.getAllValues().get(1);
            assertEquals(HistoryType.STATUS, statusHistory.getType());
            assertEquals(HistoryType.ASSIGNEE, assigneeHistory.getType());
            assertTrue(assigneeHistory.isAuto());
            assertEquals(LEADER_ID, assigneeHistory.getActorId(), "일으킨 사람 = 요청한 팀장");
            assertEquals(LEFT_MEMBER_ID, assigneeHistory.getOldAssigneeId());
            assertNull(assigneeHistory.getNewAssigneeId());
        }

        @Test
        @DisplayName("정상: 떠난 팀원이 담당한 업무를 완료로 바꾸면 담당자를 유지한다")
        void completingLeftAssigneeTaskKeepsAssignee() {
            Task task = task(TASK_ID, today.plusDays(5), TaskStatus.DOING, LEFT_MEMBER_ID, LEADER_ID);
            givenTaskForUpdate(task);

            TaskRow row = taskService.changeStatus(TASK_ID, LEADER_ID, statusRequest(TaskStatus.DONE));

            assertEquals(LEFT_MEMBER_ID, row.getAssignee().getUserId());
            assertEquals(LEFT_MEMBER_ID, task.getAssigneeId());
            verify(taskHistoryRepository, times(1)).save(any(TaskHistory.class));
        }

        @Test
        @DisplayName("실패: 담당자가 아닌 팀원은 403 FORBIDDEN, 상태와 이력이 그대로다")
        void nonAssigneeGetsForbidden() {
            Task task = task(TASK_ID, today.plusDays(5), TaskStatus.TODO, MEMBER_ID, LEADER_ID);
            givenTaskForUpdate(task);

            ApiException e = assertThrows(ApiException.class,
                    () -> taskService.changeStatus(TASK_ID, OTHER_MEMBER_ID, statusRequest(TaskStatus.DONE)));

            assertError(e, ErrorCode.FORBIDDEN, HttpStatus.FORBIDDEN);
            assertEquals(TaskStatus.TODO, task.getStatus());
            verify(taskHistoryRepository, never()).save(any());
        }

        @Test
        @DisplayName("실패: 팀원이 미배정 업무의 상태를 바꾸면 403 FORBIDDEN (등록자여도)")
        void memberChangingUnassignedTaskGetsForbidden() {
            Task task = task(TASK_ID, today.plusDays(5), TaskStatus.TODO, null, MEMBER_ID);
            givenTaskForUpdate(task);

            ApiException e = assertThrows(ApiException.class,
                    () -> taskService.changeStatus(TASK_ID, MEMBER_ID, statusRequest(TaskStatus.DOING)));

            assertError(e, ErrorCode.FORBIDDEN, HttpStatus.FORBIDDEN);
            assertEquals(TaskStatus.TODO, task.getStatus());
            verify(taskHistoryRepository, never()).save(any());
        }

        @Test
        @DisplayName("실패: 팀원이 아니면 업무가 있어도 404 NOT_FOUND, 상태가 그대로다")
        void outsiderGetsNotFound() {
            Task task = task(TASK_ID, today.plusDays(5), TaskStatus.TODO, MEMBER_ID, LEADER_ID);
            givenTaskForUpdate(task);

            ApiException e = assertThrows(ApiException.class,
                    () -> taskService.changeStatus(TASK_ID, OUTSIDER_ID, statusRequest(TaskStatus.DONE)));

            assertError(e, ErrorCode.NOT_FOUND, HttpStatus.NOT_FOUND);
            assertEquals(TaskStatus.TODO, task.getStatus());
            verify(taskHistoryRepository, never()).save(any());
        }

        @Test
        @DisplayName("실패: 없는 업무는 404 NOT_FOUND, 팀 잠금도 잡지 않는다")
        void missingTask() {
            when(taskRepository.findTeamIdById(TASK_ID)).thenReturn(Optional.empty());

            ApiException e = assertThrows(ApiException.class,
                    () -> taskService.changeStatus(TASK_ID, MEMBER_ID, statusRequest(TaskStatus.DONE)));

            assertError(e, ErrorCode.NOT_FOUND, HttpStatus.NOT_FOUND);
            verify(teamRepository, never()).findWithLockById(anyLong());
            verify(taskHistoryRepository, never()).save(any());
        }

        @Test
        @DisplayName("실패: 다른 사람이 수정 중이면 409 TASK_LOCKED와 수정 중인 사람 이름, 상태가 그대로다 (O-8)")
        void lockedByOtherGetsConflict() {
            Task task = task(TASK_ID, today.plusDays(5), TaskStatus.TODO, MEMBER_ID, LEADER_ID);
            task.lock(OTHER_MEMBER_ID, "other-token", Instant.now().plusSeconds(300));
            givenTaskForUpdate(task);

            ApiException e = assertThrows(ApiException.class,
                    () -> taskService.changeStatus(TASK_ID, MEMBER_ID, statusRequest(TaskStatus.DONE)));

            assertError(e, ErrorCode.TASK_LOCKED, HttpStatus.CONFLICT);
            assertEquals("박준호 님이 수정 중입니다. 수정이 끝난 뒤 다시 시도해 주세요", e.getMessage());
            Map<?, ?> lockedBy = (Map<?, ?>) e.getDetails().get("lockedBy");
            assertEquals("박준호", lockedBy.get("displayName"));
            assertEquals(TaskStatus.TODO, task.getStatus());
            verify(taskHistoryRepository, never()).save(any());
        }

        @Test
        @DisplayName("실패: 팀장이어도 다른 사람이 수정 중이면 409 TASK_LOCKED")
        void leaderAlsoBlockedByOthersLock() {
            Task task = task(TASK_ID, today.plusDays(5), TaskStatus.TODO, MEMBER_ID, LEADER_ID);
            task.lock(MEMBER_ID, "member-token", Instant.now().plusSeconds(300));
            givenTaskForUpdate(task);

            ApiException e = assertThrows(ApiException.class,
                    () -> taskService.changeStatus(TASK_ID, LEADER_ID, statusRequest(TaskStatus.DONE)));

            assertError(e, ErrorCode.TASK_LOCKED, HttpStatus.CONFLICT);
            assertEquals(TaskStatus.TODO, task.getStatus());
        }
    }

    // ===================================================================
    // 준비·확인 도우미
    // ===================================================================

    private void givenTeamLocked() {
        when(teamRepository.findWithLockById(TEAM_ID)).thenReturn(Optional.of(team));
    }

    /** 저장하면 DB가 id를 정해 주는 것처럼 id를 넣습니다 */
    private void givenSaveAssignsId(Long id) {
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> {
            Task task = invocation.getArgument(0);
            ReflectionTestUtils.setField(task, "id", id);
            return task;
        });
    }

    /** 바꿀 업무 읽기: 팀 id → 팀 잠금 → 업무 잠금 읽기 (requireTaskForUpdate) */
    private void givenTaskForUpdate(Task task) {
        when(taskRepository.findTeamIdById(task.getId())).thenReturn(Optional.of(task.getTeamId()));
        when(teamRepository.findWithLockById(task.getTeamId())).thenReturn(Optional.of(team));
        when(taskRepository.findWithLockById(task.getId())).thenReturn(Optional.of(task));
    }

    private void verifyNothingSaved() {
        verify(taskRepository, never()).save(any());
        verify(taskHistoryRepository, never()).save(any());
    }

    private void assertError(ApiException e, ErrorCode expectedCode, HttpStatus expectedStatus) {
        assertEquals(expectedCode, e.getErrorCode());
        assertEquals(expectedStatus, e.getErrorCode().getStatus());
    }

    private Optional<TeamMember> findCurrentMembership(Long teamId, Long userId) {
        for (TeamMember membership : memberships) {
            if (membership.getTeamId().equals(teamId) && membership.getUserId().equals(userId)
                    && membership.isCurrent()) {
                return Optional.of(membership);
            }
        }
        return Optional.empty();
    }

    private List<TeamMember> findMembershipsOfTeam(Long teamId) {
        List<TeamMember> result = new ArrayList<>();
        for (TeamMember membership : memberships) {
            if (membership.getTeamId().equals(teamId)) {
                result.add(membership);
            }
        }
        return result;
    }

    private TaskCreateRequest createRequest(String title, String description, LocalDate dueDate, Long assigneeId) {
        TaskCreateRequest request = new TaskCreateRequest();
        request.setTitle(title);
        request.setDescription(description);
        request.setDueDate(dueDate);
        request.setAssigneeId(assigneeId);
        return request;
    }

    private TaskStatusRequest statusRequest(TaskStatus status) {
        TaskStatusRequest request = new TaskStatusRequest();
        request.setStatus(status);
        return request;
    }

    private Task task(Long id, LocalDate dueDate, TaskStatus status, Long assigneeId, Long creatorId) {
        Task task = new Task(TEAM_ID, "업무 " + id, "", dueDate, status, assigneeId, creatorId,
                Instant.parse("2026-12-20T00:00:00Z").plusSeconds(id));
        ReflectionTestUtils.setField(task, "id", id);
        return task;
    }

    /** Entity에는 setter가 없어 테스트 데이터만 ReflectionTestUtils로 채웁니다(실제 코드는 바꾸지 않음) */
    private TeamMember membership(Long id, Long teamId, Long userId, TeamRole role, Instant leftAt) {
        TeamMember membership = new TeamMember();
        ReflectionTestUtils.setField(membership, "id", id);
        ReflectionTestUtils.setField(membership, "teamId", teamId);
        ReflectionTestUtils.setField(membership, "userId", userId);
        ReflectionTestUtils.setField(membership, "role", role);
        ReflectionTestUtils.setField(membership, "joinedAt", Instant.parse("2026-12-01T00:00:00Z").plusSeconds(id));
        ReflectionTestUtils.setField(membership, "leftAt", leftAt);
        return membership;
    }

    private User user(Long id, String name, String email) {
        User user = User.signUp(email, "hash", name, Instant.parse("2026-12-01T00:00:00Z"));
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    private Team team(Long id, String name) {
        Team newTeam = new Team();
        ReflectionTestUtils.setField(newTeam, "id", id);
        ReflectionTestUtils.setField(newTeam, "name", name);
        return newTeam;
    }
}
