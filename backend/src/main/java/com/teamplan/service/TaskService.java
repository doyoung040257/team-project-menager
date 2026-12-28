package com.teamplan.service;

import com.teamplan.dto.DashboardAttention;
import com.teamplan.dto.DashboardCounts;
import com.teamplan.dto.DashboardResponse;
import com.teamplan.dto.DeadlineBadge;
import com.teamplan.dto.FieldErrorItem;
import com.teamplan.dto.FilterMember;
import com.teamplan.dto.HistoryItem;
import com.teamplan.dto.LockInfo;
import com.teamplan.dto.LockResponse;
import com.teamplan.dto.MemberOption;
import com.teamplan.dto.MemberStat;
import com.teamplan.dto.MyTaskListResponse;
import com.teamplan.dto.MyTaskRow;
import com.teamplan.dto.MyTaskSummary;
import com.teamplan.dto.Person;
import com.teamplan.dto.TaskAssigneeRequest;
import com.teamplan.dto.TaskCreateRequest;
import com.teamplan.dto.TaskDetailResponse;
import com.teamplan.dto.TaskListResponse;
import com.teamplan.dto.TaskPermissions;
import com.teamplan.dto.TaskRow;
import com.teamplan.dto.TaskStatusRequest;
import com.teamplan.dto.TaskUpdateRequest;
import com.teamplan.dto.TeamBrief;
import com.teamplan.dto.TeamRef;
import com.teamplan.entity.Task;
import com.teamplan.entity.TaskHistory;
import com.teamplan.entity.TaskStatus;
import com.teamplan.entity.Team;
import com.teamplan.entity.TeamMember;
import com.teamplan.entity.User;
import com.teamplan.repository.TaskHistoryRepository;
import com.teamplan.repository.TaskRepository;
import com.teamplan.repository.TeamMemberRepository;
import com.teamplan.repository.TeamRepository;
import com.teamplan.repository.UserRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 업무 기능 (api-spec 6장).
 * 검사 순서는 api-spec 1.3: 현재 팀원(404) → 권한(403) → 잠금(409) → 입력값(400) → 한도(409).
 * 바꾸는 메서드는 @Transactional 안에서 팀 행 → 업무 행 순서로 쓰기 잠금을 잡은 뒤 검사·저장합니다
 * (SELECT … FOR UPDATE, architecture T-18, 6.7). 수정은 엔티티 수정 메서드 + 변경 감지로 저장됩니다.
 */
@Service
@RequiredArgsConstructor
public class TaskService {

    /** "오늘"은 한국 시간 기준 (D-2) */
    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    /** 마감 2일 전부터 임박 (C8) */
    private static final int IMMINENT_DAYS = 2;
    /** 팀당 업무 한도 (O-7) */
    private static final int MAX_TASKS_PER_TEAM = 500;
    /** 업무 설명 최대 글자 수 (api-spec 6.4, 6.8) */
    private static final int MAX_DESCRIPTION_LENGTH = 1000;
    /** 편집 잠금 유지 시간 (T-8) */
    private static final Duration LOCK_DURATION = Duration.ofMinutes(10);
    private static final String WITHDRAWN_NAME = "(탈퇴한 사용자)";
    private static final String LEFT_SUFFIX = " (나간 팀원)";

    private final TaskRepository taskRepository;
    private final TaskHistoryRepository taskHistoryRepository;
    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final UserRepository userRepository;
    private final EmailMasker emailMasker;

    // ===================================================================
    // 조회
    // ===================================================================

    /** 팀 업무 목록 (api-spec 6.3) */
    public TaskListResponse getTeamTasks(Long teamId, Long userId) {
        TeamMember viewer = requireCurrentMember(teamId, userId);
        TeamPeople people = loadPeople(teamId);
        LocalDate today = today();

        List<TaskRow> rows = new ArrayList<>();
        for (Task task : taskRepository.findByTeamIdOrderByDueDateAscCreatedAtAscIdAsc(teamId)) {
            rows.add(toTaskRow(task, viewer, today, people));
        }

        List<FilterMember> filterMembers = new ArrayList<>();
        for (TeamMember membership : people.memberships) {
            if (membership.isCurrent()) {
                Person person = people.toPerson(membership.getUserId());
                filterMembers.add(new FilterMember(person.getUserId(), person.getDisplayName()));
            }
        }

        return new TaskListResponse(rows, filterMembers);
    }

    /** 업무 상세 (api-spec 6.5) */
    public TaskDetailResponse getTaskDetail(Long taskId, Long userId) {
        Task task = requireTask(taskId);
        TeamMember viewer = requireCurrentMember(task.getTeamId(), userId);
        return toTaskDetail(task, viewer);
    }

    /** 내 업무 (api-spec 6.1). 지금 속한 팀의 업무 중 담당자가 나인 것 */
    public MyTaskListResponse getMyTasks(Long userId, boolean includeDone) {
        List<TeamMember> myMemberships = teamMemberRepository.findByUserIdAndLeftAtIsNull(userId);
        Map<Long, Team> myTeams = new HashMap<>();
        for (TeamMember membership : myMemberships) {
            Team team = teamRepository.findById(membership.getTeamId())
                    .orElseThrow(() -> new ApiException(ErrorCode.PROCESS_FAILED));
            myTeams.put(team.getId(), team);
        }
        LocalDate today = today();

        int remaining = 0;
        int overdue = 0;
        int imminent = 0;
        boolean hasAssignedTasks = false;
        List<MyTaskRow> rows = new ArrayList<>();
        // 이미 마감일순으로 정렬되어 옵니다(R-V1)
        for (Task task : taskRepository.findByAssigneeIdOrderByDueDateAscCreatedAtAscIdAsc(userId)) {
            Team team = myTeams.get(task.getTeamId());
            if (team == null) {
                continue; // 떠난 팀의 업무는 넣지 않음
            }
            hasAssignedTasks = true;
            DeadlineBadge badge = calculateBadge(task, today);
            boolean done = task.getStatus() == TaskStatus.DONE;
            if (!done) {
                remaining++;
                if (badge != null && badge.getType() == DeadlineBadge.Type.OVERDUE) {
                    overdue++;
                }
                if (badge != null && badge.getType() == DeadlineBadge.Type.IMMINENT) {
                    imminent++;
                }
            }
            if (done && !includeDone) {
                continue;
            }
            rows.add(new MyTaskRow(
                    task.getId(),
                    task.getTitle(),
                    task.getStatus(),
                    task.getDueDate(),
                    badge,
                    toSection(task, badge),
                    task.getCreatedAt(),
                    true, // 내가 담당자이므로 상태를 바꿀 수 있음(P-4)
                    new TeamBrief(team.getId(), team.getName(), team.getColor())));
        }

        return new MyTaskListResponse(new MyTaskSummary(remaining, overdue, imminent), !myTeams.isEmpty(),
                hasAssignedTasks, rows);
    }

    /** 팀 대시보드 (api-spec 6.2). 팀 업무를 한 번 읽어 모든 숫자를 같은 목록으로 계산합니다(architecture 6.6) */
    public DashboardResponse getDashboard(Long teamId, Long userId) {
        TeamMember viewer = requireCurrentMember(teamId, userId);
        TeamPeople people = loadPeople(teamId);
        LocalDate today = today();
        List<Task> tasks = taskRepository.findByTeamIdOrderByDueDateAscCreatedAtAscIdAsc(teamId);

        int done = 0;
        int overdue = 0;
        int imminent = 0;
        List<TaskRow> unassignedRows = new ArrayList<>();
        List<TaskRow> overdueRows = new ArrayList<>();
        List<TaskRow> imminentRows = new ArrayList<>();
        for (Task task : tasks) {
            if (task.getStatus() == TaskStatus.DONE) {
                done++;
                continue;
            }
            DeadlineBadge badge = calculateBadge(task, today);
            TaskRow row = toTaskRow(task, viewer, today, people);
            if (task.getAssigneeId() == null) {
                unassignedRows.add(row);
            }
            if (badge != null && badge.getType() == DeadlineBadge.Type.OVERDUE) {
                overdue++;
                overdueRows.add(row);
            }
            if (badge != null && badge.getType() == DeadlineBadge.Type.IMMINENT) {
                imminent++;
                imminentRows.add(row);
            }
        }

        // 현재 팀원만(S-16). 담당 = 배정된 모든 업무(완료 포함, U-5)
        List<MemberStat> memberStats = new ArrayList<>();
        for (TeamMember membership : people.memberships) {
            if (!membership.isCurrent()) {
                continue;
            }
            int assigned = 0;
            int memberDone = 0;
            int inProgress = 0;
            int memberOverdue = 0;
            for (Task task : tasks) {
                if (!membership.getUserId().equals(task.getAssigneeId())) {
                    continue;
                }
                assigned++;
                if (task.getStatus() == TaskStatus.DONE) {
                    memberDone++;
                    continue;
                }
                if (task.getStatus() == TaskStatus.DOING) {
                    inProgress++;
                }
                DeadlineBadge badge = calculateBadge(task, today);
                if (badge != null && badge.getType() == DeadlineBadge.Type.OVERDUE) {
                    memberOverdue++;
                }
            }
            memberStats.add(new MemberStat(people.toPerson(membership.getUserId()), assigned, memberDone, inProgress,
                    memberOverdue));
        }

        return new DashboardResponse(
                new DashboardCounts(tasks.size(), done, overdue, imminent),
                new DashboardAttention(unassignedRows, overdueRows, imminentRows),
                memberStats,
                viewer.isLeader());
    }

    // ===================================================================
    // 등록 (api-spec 6.4)
    // ===================================================================

    /**
     * 업무 등록 (api-spec 6.4).
     * 제목 필수·50자, 마감일 필수는 Controller의 @Valid가 이미 검사했습니다.
     * 순서: 현재 팀원(404) → 팀원이 assigneeId를 보내면 403 → 설명·마감일·담당자(400, 칸별로 모아서)
     *   → 팀 업무 500개 한도(409) → status TODO, creator = 요청한 사람으로 저장 → 등록 이력 → TaskRow
     */
    @Transactional
    public TaskRow createTask(Long teamId, Long userId, TaskCreateRequest request) {
        TeamMember creator = requireCurrentMember(teamId, userId);
        lockTeam(teamId); // 500개 한도를 세기 전에 팀 행을 잠금(동시 등록으로 한도를 넘지 않게, erd 4장)

        // 담당자는 팀장만 정할 수 있음 (P-6). null이면 미배정 (API-6)
        if (request.getAssigneeId() != null && !creator.isLeader()) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }

        String title = request.getTitle().trim();
        String description = request.getDescription() == null ? "" : request.getDescription().trim();

        List<FieldErrorItem> fieldErrors = new ArrayList<>();
        if (isDescriptionTooLong(description)) {
            fieldErrors.add(new FieldErrorItem("description", "1,000자 이하로 입력해 주세요"));
        }
        if (request.getDueDate().isBefore(today())) {
            fieldErrors.add(new FieldErrorItem("dueDate", "오늘 이후 날짜를 선택해 주세요"));
        }
        if (request.getAssigneeId() != null && !isCurrentMember(teamId, request.getAssigneeId())) {
            fieldErrors.add(new FieldErrorItem("assigneeId", "현재 팀원이 아닙니다. 다시 선택해 주세요"));
        }
        if (!fieldErrors.isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION, fieldErrors);
        }

        if (taskRepository.countByTeamId(teamId) >= MAX_TASKS_PER_TEAM) {
            Map<String, Object> details = new HashMap<>();
            details.put("limit", "TASKS_PER_TEAM");
            details.put("max", MAX_TASKS_PER_TEAM);
            throw new ApiException(ErrorCode.LIMIT_EXCEEDED, "팀의 업무는 최대 500개까지 등록할 수 있습니다", details);
        }

        Instant now = Instant.now();
        Task task = new Task(teamId, title, description, request.getDueDate(), TaskStatus.TODO,
                request.getAssigneeId(), userId, now);
        taskRepository.save(task);
        taskHistoryRepository.save(TaskHistory.created(task.getId(), userId, task.getDueDate(), task.getAssigneeId(), now));
        return toTaskRow(task, creator);
    }

    // ===================================================================
    // 상태·담당자·삭제 (api-spec 6.9~6.11)
    // ===================================================================

    /**
     * 상태 변경 (api-spec 6.9, architecture 6.1).
     * 같은 값이면 저장하지 않습니다(API-1). 담당자가 떠난 팀원이고 새 상태가 완료가 아니면 미배정으로 바꿉니다(R-M6).
     */
    @Transactional
    public TaskRow changeStatus(Long taskId, Long userId, TaskStatusRequest request) {
        Task task = requireTaskForUpdate(taskId);
        TeamMember viewer = requireCurrentMember(task.getTeamId(), userId);
        if (!canChangeStatus(task, viewer)) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        Instant now = Instant.now();
        requireNotLockedByOther(task, userId, now);

        TaskStatus newStatus = request.getStatus();
        if (task.getStatus() == newStatus) {
            return toTaskRow(task, viewer);
        }

        TaskStatus oldStatus = task.getStatus();
        task.changeStatus(newStatus);
        taskHistoryRepository.save(TaskHistory.statusChanged(task.getId(), userId, oldStatus, newStatus, now));

        Long assigneeId = task.getAssigneeId();
        if (assigneeId != null && newStatus != TaskStatus.DONE && !isCurrentMember(task.getTeamId(), assigneeId)) {
            task.changeAssignee(null);
            taskHistoryRepository.save(TaskHistory.assigneeChanged(task.getId(), userId, true, assigneeId, null, now));
        }
        return toTaskRow(task, viewer);
    }

    /** 담당자 배정·변경·해제 (api-spec 6.10). 팀장만(P-6), 완료된 업무도 됨(R-T11) */
    @Transactional
    public TaskRow changeAssignee(Long taskId, Long userId, TaskAssigneeRequest request) {
        Task task = requireTaskForUpdate(taskId);
        TeamMember viewer = requireCurrentMember(task.getTeamId(), userId);
        if (!viewer.isLeader()) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        Instant now = Instant.now();
        requireNotLockedByOther(task, userId, now);

        // assigneeId 키는 있어야 함(null은 해제). 명세에 칸 문구가 없어 칸별 오류 없이 400
        if (!request.isAssigneeIdPresent()) {
            throw new ApiException(ErrorCode.VALIDATION, new ArrayList<>());
        }
        Long newAssigneeId = request.getAssigneeId();
        if (newAssigneeId != null && !isCurrentMember(task.getTeamId(), newAssigneeId)) {
            throw new ApiException(ErrorCode.VALIDATION, List.of(
                    new FieldErrorItem("assigneeId", "현재 팀원이 아닙니다. 다시 선택해 주세요")));
        }

        Long oldAssigneeId = task.getAssigneeId();
        if (isSameId(oldAssigneeId, newAssigneeId)) {
            return toTaskRow(task, viewer);
        }
        task.changeAssignee(newAssigneeId);
        taskHistoryRepository.save(TaskHistory.assigneeChanged(task.getId(), userId, false, oldAssigneeId,
                newAssigneeId, now));
        return toTaskRow(task, viewer);
    }

    /** 업무 삭제 (api-spec 6.11). 이력·댓글은 DB의 ON DELETE CASCADE가 함께 지웁니다(D-3, erd DB-3) */
    @Transactional
    public void deleteTask(Long taskId, Long userId) {
        Task task = requireTaskForUpdate(taskId);
        TeamMember viewer = requireCurrentMember(task.getTeamId(), userId);
        if (!canDelete(task, viewer)) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        requireNotLockedByOther(task, userId, Instant.now());

        taskRepository.delete(task);
    }

    // ===================================================================
    // 편집 잠금과 내용 수정 (api-spec 6.6~6.8, architecture 6.2)
    // ===================================================================

    /** 편집 시작 (api-spec 6.6). 잠금이 없거나, 만료됐거나, 내 잠금이면 새 토큰으로 내 것이 됩니다 */
    @Transactional
    public LockResponse acquireLock(Long taskId, Long userId) {
        Task task = requireTaskForUpdate(taskId);
        TeamMember viewer = requireCurrentMember(task.getTeamId(), userId);
        if (!canEditContent(task, viewer)) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        Instant now = Instant.now();
        requireNotLockedByOther(task, userId, now);

        String token = UUID.randomUUID().toString();
        Instant expiresAt = now.plus(LOCK_DURATION);
        task.lock(userId, token, expiresAt);
        return new LockResponse(token, expiresAt);
    }

    /**
     * 편집 취소, 수정 중단시키기 (api-spec 6.7).
     * 내 잠금이면 본인이, 다른 사람의 잠금이면 팀장이 풉니다. 잠금이 없거나 만료됐으면 아무것도 하지 않습니다.
     */
    @Transactional
    public void releaseLock(Long taskId, Long userId) {
        Task task = requireTaskForUpdate(taskId);
        TeamMember viewer = requireCurrentMember(task.getTeamId(), userId);
        Instant now = Instant.now();
        if (!task.hasActiveLock(now)) {
            return;
        }
        if (task.isLockedByOther(userId, now) && !viewer.isLeader()) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        task.unlock();
    }

    /**
     * 업무 내용 수정 (api-spec 6.8).
     * 제목 필수·50자, 마감일 필수는 Controller의 @Valid가 이미 검사했습니다.
     * 순서: 현재 팀원(404) → 권한(403) → 잠금(409 TASK_LOCKED / LOCK_LOST) → 설명·바뀐 마감일(400, 잠금은 그대로)
     *   → 저장 → 마감일이 바뀌었으면 이력 → 잠금 해제
     */
    @Transactional
    public TaskDetailResponse updateTask(Long taskId, Long userId, TaskUpdateRequest request) {
        Task task = requireTaskForUpdate(taskId);
        TeamMember viewer = requireCurrentMember(task.getTeamId(), userId);
        if (!canEditContent(task, viewer)) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        Instant now = Instant.now();
        requireNotLockedByOther(task, userId, now);
        boolean myLockIsValid = task.hasActiveLock(now) && task.getLockToken().equals(request.getLockToken());
        if (!myLockIsValid) {
            throw new ApiException(ErrorCode.LOCK_LOST);
        }

        String title = request.getTitle().trim();
        String description = request.getDescription() == null ? "" : request.getDescription().trim();
        LocalDate oldDueDate = task.getDueDate();
        LocalDate newDueDate = request.getDueDate();
        boolean dueDateChanged = !oldDueDate.equals(newDueDate);

        List<FieldErrorItem> fieldErrors = new ArrayList<>();
        if (isDescriptionTooLong(description)) {
            fieldErrors.add(new FieldErrorItem("description", "1,000자 이하로 입력해 주세요"));
        }
        // 마감일은 바뀐 경우에만 오늘 이후인지 봅니다(R-T3). 그대로면 지난 날짜도 허용
        if (dueDateChanged && newDueDate.isBefore(today())) {
            fieldErrors.add(new FieldErrorItem("dueDate", "오늘 이후 날짜를 선택해 주세요"));
        }
        if (!fieldErrors.isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION, fieldErrors);
        }

        task.updateContent(title, description, newDueDate);
        if (dueDateChanged) {
            taskHistoryRepository.save(TaskHistory.dueDateChanged(task.getId(), userId, oldDueDate, newDueDate, now));
        }
        task.unlock();
        return toTaskDetail(task, viewer);
    }

    // ===================================================================
    // 확인 도우미
    // ===================================================================

    /** 현재 팀원의 멤버십. 아니면 팀이 있어도 404 (P-1) */
    private TeamMember requireCurrentMember(Long teamId, Long userId) {
        return teamMemberRepository.findByTeamIdAndUserIdAndLeftAtIsNull(teamId, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
    }

    private Task requireTask(Long taskId) {
        return taskRepository.findById(taskId).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
    }

    /**
     * 바꿀 업무를 읽습니다. 팀 행 → 업무 행 순서로 쓰기 잠금을 잡습니다(T-18).
     * 그 팀의 다른 변경은 커밋될 때까지 기다리므로, 검사와 저장 사이에 값이 바뀌지 않습니다
     */
    private Task requireTaskForUpdate(Long taskId) {
        Long teamId = taskRepository.findTeamIdById(taskId).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        lockTeam(teamId);
        // 기다리는 사이 다른 요청이 지웠을 수 있음
        return taskRepository.findWithLockById(taskId).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
    }

    private void lockTeam(Long teamId) {
        teamRepository.findWithLockById(teamId).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
    }

    private boolean isCurrentMember(Long teamId, Long userId) {
        return teamMemberRepository.findByTeamIdAndUserIdAndLeftAtIsNull(teamId, userId).isPresent();
    }

    /** 다른 사람이 수정 중이면 409 TASK_LOCKED "○○ 님이 수정 중입니다…" (O-8, U-23). 잠근 본인은 통과 */
    private void requireNotLockedByOther(Task task, Long userId, Instant now) {
        if (!task.isLockedByOther(userId, now)) {
            return;
        }
        String name = loadPeople(task.getTeamId()).toPerson(task.getLockHolderId()).getDisplayName();
        Map<String, Object> lockedBy = new HashMap<>();
        lockedBy.put("displayName", name);
        Map<String, Object> details = new HashMap<>();
        details.put("lockedBy", lockedBy);
        throw new ApiException(ErrorCode.TASK_LOCKED, name + " 님이 수정 중입니다. 수정이 끝난 뒤 다시 시도해 주세요",
                details);
    }

    /** 글자 수는 한글·이모지도 한 글자 (api-spec 1.4) */
    private boolean isDescriptionTooLong(String description) {
        return description.codePointCount(0, description.length()) > MAX_DESCRIPTION_LENGTH;
    }

    private boolean isSameId(Long a, Long b) {
        if (a == null) {
            return b == null;
        }
        return a.equals(b);
    }

    private LocalDate today() {
        return LocalDate.now(KST);
    }

    // ===================================================================
    // 권한 (prd 7.1, P-2·P-4). viewer는 이미 현재 팀원입니다(R-P4)
    // ===================================================================

    /** 팀장이거나 담당자 본인. 미배정이면 팀장만 (P-4) */
    private boolean canChangeStatus(Task task, TeamMember viewer) {
        if (viewer.isLeader()) {
            return true;
        }
        return viewer.getUserId().equals(task.getAssigneeId());
    }

    /** 팀장, 담당자, 현재 팀원인 등록자 (P-2) */
    private boolean canEditContent(Task task, TeamMember viewer) {
        if (viewer.isLeader()) {
            return true;
        }
        return viewer.getUserId().equals(task.getAssigneeId()) || viewer.getUserId().equals(task.getCreatorId());
    }

    /** 팀장, 또는 미배정 업무의 등록자 */
    private boolean canDelete(Task task, TeamMember viewer) {
        if (viewer.isLeader()) {
            return true;
        }
        return viewer.getUserId().equals(task.getCreatorId()) && task.getAssigneeId() == null;
    }

    // ===================================================================
    // 응답 만들기
    // ===================================================================

    /** 업무 한 건을 목록 한 줄로 바꿉니다. 한 건만 바꿀 때 씁니다 */
    private TaskRow toTaskRow(Task task, TeamMember viewer) {
        return toTaskRow(task, viewer, today(), loadPeople(task.getTeamId()));
    }

    private TaskRow toTaskRow(Task task, TeamMember viewer, LocalDate today, TeamPeople people) {
        return new TaskRow(
                task.getId(),
                task.getTitle(),
                task.getStatus(),
                task.getDueDate(),
                calculateBadge(task, today),
                people.toPerson(task.getAssigneeId()),
                task.getCreatedAt(),
                canChangeStatus(task, viewer));
    }

    private TaskDetailResponse toTaskDetail(Task task, TeamMember viewer) {
        TeamPeople people = loadPeople(task.getTeamId());
        Team team = teamRepository.findById(task.getTeamId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        Instant now = Instant.now();

        LockInfo lock = null;
        if (task.hasActiveLock(now)) {
            lock = new LockInfo(people.toPerson(task.getLockHolderId()),
                    task.getLockHolderId().equals(viewer.getUserId()), task.getLockExpiresAt());
        }

        boolean canAssign = viewer.isLeader();
        TaskPermissions permissions = new TaskPermissions(
                canEditContent(task, viewer),
                canChangeStatus(task, viewer),
                canAssign,
                canDelete(task, viewer),
                viewer.isLeader() && task.isLockedByOther(viewer.getUserId(), now));

        // 담당자 선택지: 현재 팀원(본인 포함), 가린 이메일을 항상 붙임(U-4). "담당자 없음"은 화면이 더함
        List<MemberOption> assigneeOptions = new ArrayList<>();
        if (canAssign) {
            for (TeamMember membership : people.memberships) {
                User user = people.userById.get(membership.getUserId());
                if (membership.isCurrent() && user != null && !user.isWithdrawn()) {
                    assigneeOptions.add(new MemberOption(user.getId(), user.getName(),
                            emailMasker.mask(user.getEmail())));
                }
            }
        }

        List<HistoryItem> histories = new ArrayList<>();
        for (TaskHistory history : taskHistoryRepository.findByTaskIdOrderByCreatedAtAscIdAsc(task.getId())) {
            histories.add(new HistoryItem(
                    history.getId(),
                    history.getCreatedAt(),
                    people.toPerson(history.getActorId()),
                    history.isAuto(),
                    history.getType(),
                    history.getOldStatus(),
                    history.getNewStatus(),
                    people.toPerson(history.getOldAssigneeId()),
                    people.toPerson(history.getNewAssigneeId()),
                    history.getOldDueDate(),
                    history.getNewDueDate()));
        }

        return new TaskDetailResponse(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                task.getDueDate(),
                calculateBadge(task, today()),
                people.toPerson(task.getAssigneeId()),
                task.getCreatedAt(),
                new TeamRef(team.getId(), team.getName()),
                people.toPerson(task.getCreatorId()),
                lock,
                permissions,
                assigneeOptions,
                new ArrayList<>(),
                histories);
    }

    /** 지연·임박 (C8, api-spec 2.3): 완료면 없음, 지났으면 지연, 2일 이내면 임박 */
    private DeadlineBadge calculateBadge(Task task, LocalDate today) {
        if (task.getStatus() == TaskStatus.DONE) {
            return null;
        }
        long daysLeft = ChronoUnit.DAYS.between(today, task.getDueDate());
        if (daysLeft < 0) {
            return new DeadlineBadge(DeadlineBadge.Type.OVERDUE, (int) -daysLeft);
        }
        if (daysLeft <= IMMINENT_DAYS) {
            return new DeadlineBadge(DeadlineBadge.Type.IMMINENT, (int) daysLeft);
        }
        return null;
    }

    /** 내 업무 구역 (U-30): 완료 / 지연 / 임박 / 그 이후 */
    private MyTaskRow.Section toSection(Task task, DeadlineBadge badge) {
        if (task.getStatus() == TaskStatus.DONE) {
            return MyTaskRow.Section.DONE;
        }
        if (badge != null && badge.getType() == DeadlineBadge.Type.OVERDUE) {
            return MyTaskRow.Section.OVERDUE;
        }
        if (badge != null && badge.getType() == DeadlineBadge.Type.IMMINENT) {
            return MyTaskRow.Section.IMMINENT;
        }
        return MyTaskRow.Section.LATER;
    }

    // ===================================================================
    // 표시 이름 (ui-spec 5.2, U-37)
    // ===================================================================

    /** 팀에 속했던 사람(현재 + 떠난 팀원)과 사용자 정보를 한 번 읽어 여러 줄에 같이 씁니다 */
    private TeamPeople loadPeople(Long teamId) {
        List<TeamMember> memberships = teamMemberRepository.findByTeamIdOrderByRoleAscJoinedAtAscIdAsc(teamId);
        Map<Long, User> userById = new HashMap<>();
        for (User user : userRepository.findAll()) {
            userById.put(user.getId(), user);
        }
        return new TeamPeople(memberships, userById);
    }

    /** 한 팀의 사람 정보. 표시 이름(Person)을 만듭니다 */
    private class TeamPeople {

        private final List<TeamMember> memberships;
        private final Map<Long, User> userById;
        private final Map<Long, TeamMember> membershipByUserId = new HashMap<>();
        /** 팀에 속했던 사람(탈퇴한 사용자 제외) 중 이름별 인원 수 (U-37) */
        private final Map<String, Integer> nameCount = new HashMap<>();

        TeamPeople(List<TeamMember> memberships, Map<Long, User> userById) {
            this.memberships = memberships;
            this.userById = userById;
            for (TeamMember membership : memberships) {
                membershipByUserId.put(membership.getUserId(), membership);
                User user = userById.get(membership.getUserId());
                if (user != null && !user.isWithdrawn()) {
                    nameCount.put(user.getName(), nameCount.getOrDefault(user.getName(), 0) + 1);
                }
            }
        }

        /** 표시 이름 (ui-spec 5.2). userId가 null이면 null(미배정) */
        Person toPerson(Long userId) {
            if (userId == null) {
                return null;
            }
            User user = userById.get(userId);
            if (user == null || user.isWithdrawn()) {
                return new Person(userId, WITHDRAWN_NAME, Person.State.WITHDRAWN);
            }
            String name = user.getName();
            if (nameCount.getOrDefault(name, 0) > 1) {
                name = name + " (" + emailMasker.mask(user.getEmail()) + ")";
            }
            TeamMember membership = membershipByUserId.get(userId);
            if (membership == null || !membership.isCurrent()) {
                return new Person(userId, name + LEFT_SUFFIX, Person.State.LEFT);
            }
            return new Person(userId, name, Person.State.MEMBER);
        }
    }
}
