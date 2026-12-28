import localFont from "next/font/local";
import "@/styles/globals.css";

// Pretendard: 글꼴 파일을 서비스와 함께 배포하고 외부 서버에서 불러오지 않습니다(design-guide 3.1)
const pretendard = localFont({
  src: "./fonts/PretendardVariable.woff2",
  variable: "--font-pretendard",
  weight: "45 920",
  display: "swap",
});

export const metadata = {
  title: "팀플랜",
  description: "팀 프로젝트 업무 관리",
};

export default function RootLayout({ children }) {
  return (
    <html lang="ko" className={pretendard.variable}>
      <body>{children}</body>
    </html>
  );
}
