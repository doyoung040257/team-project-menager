"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useRef, useState } from "react";
import { PROCESS_FAILED_MESSAGE, signUp } from "@/lib/api";
import { charCount } from "@/lib/format";

const NAME_MAX = 20;
/** 오류가 있을 때 처음 오류 칸으로 이동하는 순서 (ui-spec 5.5) */
const FIELD_ORDER = ["email", "password", "passwordConfirm", "name", "agreements"];
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

function utf8Bytes(text) {
  return new TextEncoder().encode(text).length;
}

/** 서버(api-spec 4.1)와 같은 규칙으로 제출할 때 검사합니다 */
function validate(form) {
  const errors = {};
  const email = form.email.trim();
  if (email === "") {
    errors.email = "이메일을 입력해 주세요";
  } else if (email.length > 255 || !EMAIL_PATTERN.test(email)) {
    errors.email = "이메일 형식이 올바르지 않습니다";
  }
  const length = charCount(form.password);
  if (length < 8 || length > 64 || utf8Bytes(form.password) > 72 || !/[A-Za-z]/.test(form.password)
      || !/[0-9]/.test(form.password)) {
    errors.password = "8~64자, 영문과 숫자를 각각 하나 이상 넣어 주세요";
  }
  if (form.passwordConfirm !== form.password) {
    errors.passwordConfirm = "비밀번호가 일치하지 않습니다";
  }
  const nameLength = charCount(form.name.trim());
  if (nameLength < 2 || nameLength > NAME_MAX) {
    errors.name = "이름은 2~20자로 입력해 주세요";
  } else if (/[()（）]/.test(form.name)) {
    errors.name = "이름에는 괄호를 쓸 수 없습니다";
  }
  if (!form.agreePrivacy || !form.agreeTerms || !form.agreeAge) {
    errors.agreements = "필수 항목에 모두 동의해 주세요";
  }
  return errors;
}

/**
 * SCR-02 회원가입 (ui-spec 6.2). 성공하면 로그인 화면으로 갑니다(U-41, 가입은 로그인 쿠키를 주지 않음).
 * 오류가 나도 입력은 지우지 않습니다(비밀번호 칸 제외, 5.5)
 */
export default function SignupForm() {
  const router = useRouter();
  const [form, setForm] = useState({
    email: "",
    password: "",
    passwordConfirm: "",
    name: "",
    agreePrivacy: false,
    agreeTerms: false,
    agreeAge: false,
  });
  const [errors, setErrors] = useState({});
  const [summary, setSummary] = useState("");
  const [busy, setBusy] = useState(false);
  const formRef = useRef(null);

  function update(field, value) {
    setForm((current) => ({ ...current, [field]: value }));
  }

  function showErrors(nextErrors) {
    setErrors(nextErrors);
    for (const field of FIELD_ORDER) {
      if (nextErrors[field]) {
        const input = formRef.current.querySelector(field === "agreements" ? 'input[type="checkbox"]' : `[name="${field}"]`);
        if (input) {
          input.focus();
        }
        return;
      }
    }
  }

  function clearPasswords() {
    setForm((current) => ({ ...current, password: "", passwordConfirm: "" }));
  }

  async function handleSubmit(event) {
    event.preventDefault();
    if (busy) {
      return;
    }
    setSummary("");
    const clientErrors = validate(form);
    if (Object.keys(clientErrors).length > 0) {
      clearPasswords();
      showErrors(clientErrors);
      return;
    }
    setErrors({});
    setBusy(true);
    try {
      await signUp({ ...form, email: form.email.trim(), name: form.name.trim() });
      router.replace("/login");
    } catch (error) {
      clearPasswords();
      if (error.code === "VALIDATION" && error.fieldErrors.length > 0) {
        const serverErrors = {};
        for (const item of error.fieldErrors) {
          if (!serverErrors[item.field]) {
            serverErrors[item.field] = item.message;
          }
        }
        showErrors(serverErrors);
      } else {
        setSummary(PROCESS_FAILED_MESSAGE);
      }
      setBusy(false);
    }
  }

  return (
    <section className="public" aria-label="회원가입">
      <div className="auth-card">
        <h1 className="auth-card__brand">팀플랜 회원가입</h1>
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
              value={form.email}
              onChange={(event) => update("email", event.target.value)}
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
              autoComplete="new-password"
              value={form.password}
              onChange={(event) => update("password", event.target.value)}
              aria-invalid={errors.password ? true : undefined}
            />
            {errors.password ? (
              <span className="field__error">{errors.password}</span>
            ) : (
              <span className="field__help">8~64자, 영문과 숫자를 각각 하나 이상 넣어 주세요</span>
            )}
            <span className="field__help">비밀번호를 잊으면 계정을 되찾을 수 없습니다</span>
          </label>
          <label className="field">
            <span className="field__label">비밀번호 확인</span>
            <input
              className={`input${errors.passwordConfirm ? " input--error" : ""}`}
              type="password"
              name="passwordConfirm"
              autoComplete="new-password"
              value={form.passwordConfirm}
              onChange={(event) => update("passwordConfirm", event.target.value)}
              aria-invalid={errors.passwordConfirm ? true : undefined}
            />
            {errors.passwordConfirm && <span className="field__error">{errors.passwordConfirm}</span>}
          </label>
          <label className="field">
            <span className="field__label">이름</span>
            <input
              className={`input${errors.name ? " input--error" : ""}`}
              type="text"
              name="name"
              autoComplete="name"
              value={form.name}
              onChange={(event) => update("name", event.target.value)}
              aria-invalid={errors.name ? true : undefined}
            />
            {errors.name && <span className="field__error">{errors.name}</span>}
            <span className="field__count">
              {charCount(form.name)}/{NAME_MAX}
            </span>
          </label>

          <fieldset className="consent">
            <label className="check">
              <input type="checkbox" checked={form.agreePrivacy} onChange={(event) => update("agreePrivacy", event.target.checked)} />
              개인정보 수집·이용 동의 (필수)
            </label>
            <label className="check">
              <input type="checkbox" checked={form.agreeTerms} onChange={(event) => update("agreeTerms", event.target.checked)} />
              이용약관 동의 (필수)
            </label>
            <label className="check">
              <input type="checkbox" checked={form.agreeAge} onChange={(event) => update("agreeAge", event.target.checked)} />
              만 14세 이상입니다 (필수)
            </label>
            {errors.agreements && <span className="field__error">{errors.agreements}</span>}
          </fieldset>

          <button className="btn btn--primary btn--block" type="submit" disabled={busy}>
            {busy ? "가입하는 중…" : "가입하기"}
          </button>
        </form>
        <p className="auth-card__switch">
          이미 계정이 있나요? <Link href="/login">로그인</Link>
        </p>
      </div>
    </section>
  );
}
