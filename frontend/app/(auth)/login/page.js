import { Suspense } from "react";
import LoginForm from "@/components/auth/LoginForm";

export const metadata = { title: "로그인 · 팀플랜" };

/** SCR-01 로그인 (ui-spec 6.1). next 주소를 읽으므로 Suspense로 감쌉니다 */
export default function LoginPage() {
  return (
    <Suspense fallback={null}>
      <LoginForm />
    </Suspense>
  );
}
