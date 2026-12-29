"use client";

import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { useRef, useState } from "react";
import { login, PROCESS_FAILED_MESSAGE } from "@/lib/api";
import { safeNextPath, setCurrentUser } from "@/lib/auth";

/**
 * SCR-01 로그인 (ui-spec 6.1). 성공하면 서버가 로그인 쿠키를 주고(U-40) 원래 화면(next) 또는 내 업무로 갑니다.
 * 실패하면 원인과 관계없이 폼 위쪽에 같은 문구(S-1), 비밀번호 칸은 비웁니다
 */
export default function LoginForm() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [errors, setErrors] = useState({});
  const [summary, setSummary] = useState("");
  const [busy, setBusy] = useState(false);
  const formRef = useRef(null);

  function focusField(field) {
    const input = formRef.current.querySelector(`[name="${field}"]`);
    if (input) {
      input.focus();
    }
  }

  async function handleSubmit(event) {
    event.preventDefault();
    if (busy) {
      return;
    }
    const nextErrors = {};
    if (email.trim() === "") {
      nextErrors.email = "이메일을 입력해 주세요";
    }
    if (password === "") {
      nextErrors.password = "비밀번호를 입력해 주세요";
    }
    setSummary("");
    setErrors(nextErrors);
    if (nextErrors.email || nextErrors.password) {
      focusField(nextErrors.email ? "email" : "password");
      return;
    }

    setBusy(true);
    try {
      const user = await login(email.trim(), password);
      setCurrentUser(user);
      router.replace(safeNextPath(searchParams.get("next")));
    } catch (error) {
      setPassword("");
      if (error.code === "VALIDATION" && error.fieldErrors.length > 0) {
        const serverErrors = {};
        for (const item of error.fieldErrors) {
          serverErrors[item.field] = item.message;
        }
        setErrors(serverErrors);
      } else if (error.code === "LOGIN_FAILED" || error.code === "LOGIN_RATE_LIMITED") {
        setSummary(error.message);
      } else {
        setSummary(PROCESS_FAILED_MESSAGE);
      }
      setBusy(false);
    }
  }

  return (
    <section className="public" aria-label="로그인">
      <div className="auth-card">
        <h1 className="auth-card__brand">팀플랜</h1>
        <form className="form" ref={formRef} onSubmit={handleSubmit} noValidate>
          {summary && (
            <p className="form__error-summary" role="alert">
              {summary}
            </p>
          )}
          <label className="field">
            <span className="field__label">이메일</span>
            <input
              className={`input${errors.email ? " input--error" : ""}`}
              type="email"
              name="email"
              autoComplete="email"
              value={email}
              onChange={(event) => setEmail(event.target.value)}
              aria-invalid={errors.email ? true : undefined}
            />
            {errors.email && <span className="field__error">{errors.email}</span>}
          </label>
          <label className="field">
            <span className="field__label">비밀번호</span>
            <input
              className={`input${errors.password ? " input--error" : ""}`}
              type="password"
              name="password"
              autoComplete="current-password"
              placeholder="비밀번호"
              value={password}
              onChange={(event) => setPassword(event.target.value)}
              aria-invalid={errors.password ? true : undefined}
            />
            {errors.password && <span className="field__error">{errors.password}</span>}
          </label>
          <button className="btn btn--primary btn--block" type="submit" disabled={busy}>
            {busy ? "로그인하는 중…" : "로그인"}
          </button>
        </form>
        <p className="auth-card__switch">
          계정이 없나요? <Link href="/signup">회원가입</Link>
        </p>
      </div>
    </section>
  );
}
