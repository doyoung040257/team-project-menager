package com.teamplan.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** 회원가입 요청 (api-spec 4.1). 칸별 오류를 한 번에 모아 보내려고 검사는 AuthService에서 합니다 */
@Getter
@Setter
@NoArgsConstructor
public class SignupRequest {

    private String email;
    private String password;
    private String passwordConfirm;
    private String name;
    private Boolean agreePrivacy;
    private Boolean agreeTerms;
    private Boolean agreeAge;
}
