package com.teamplan.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** 로그인 요청 (api-spec 4.2) */
@Getter
@Setter
@NoArgsConstructor
public class LoginRequest {

    private String email;
    private String password;
}
