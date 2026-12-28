package com.teamplan.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** 화면에 보여 줄 사람 (api-spec 2.1). 표시 이름은 서버가 만듭니다 */
@Getter
@AllArgsConstructor
public class Person {

    private Long userId;
    private String displayName;
    private State state;

    public enum State {
        MEMBER,
        LEFT,
        WITHDRAWN
    }
}
