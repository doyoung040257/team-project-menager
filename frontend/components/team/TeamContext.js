"use client";

import { createContext, useContext } from "react";

/**
 * 팀 화면 안에서 함께 쓰는 값 (TeamShell이 채웁니다)
 * - team: 팀 머리 (api-spec 5.3)
 * - openCreateTask(): M-02 업무 등록 창 열기
 * - createdTasks: 이 화면에서 등록한 업무 [{ teamId, row: TaskRow }]. 업무 탭이 목록에 바로 더합니다(M-02 "이후", U-3)
 * - markNotFound(): 팀원이 아니게 됨 → E-01
 * - reloadTeam(): 권한이 바뀌어 거부되면 팀 정보를 다시 불러와 현재 권한대로 그림(E-03)
 */
export const TeamContext = createContext(null);

export function useTeam() {
  return useContext(TeamContext);
}
