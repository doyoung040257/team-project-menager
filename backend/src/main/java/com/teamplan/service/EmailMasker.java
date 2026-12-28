package com.teamplan.service;

import org.springframework.stereotype.Component;

/** 이메일 가리기 (P-8). 표시 이름(TaskService)과 팀원 목록(TeamService)이 함께 씁니다 */
@Component
public class EmailMasker {

    /** min***@gmail.com. @ 앞이 3자 이하면 첫 글자만 */
    public String mask(String email) {
        int at = email.indexOf('@');
        String local = email.substring(0, at);
        int visible = local.length() <= 3 ? 1 : 3;
        return local.substring(0, visible) + "***" + email.substring(at);
    }
}
