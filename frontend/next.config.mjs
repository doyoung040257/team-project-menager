// 브라우저는 Next.js 주소에만 요청하고, /api 아래는 Spring Boot로 넘깁니다(architecture T-6, 8.1).
const backendUrl = process.env.BACKEND_URL || "http://localhost:8080";

/** @type {import('next').NextConfig} */
const nextConfig = {
  async rewrites() {
    return [{ source: "/api/:path*", destination: `${backendUrl}/api/:path*` }];
  },
};

export default nextConfig;
