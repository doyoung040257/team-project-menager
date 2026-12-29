import SignupForm from "@/components/auth/SignupForm";

export const metadata = { title: "회원가입 · 팀플랜" };

/** SCR-02 회원가입 (ui-spec 6.2) */
export default function SignupPage() {
  return <SignupForm />;
}
