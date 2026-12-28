-- 팀플랜 개발용 데이터베이스 (docs/erd.md 2장: utf8mb4, InnoDB)
-- 실행: mysql -u root -p --default-character-set=utf8mb4 < 01_create_database.sql
CREATE DATABASE IF NOT EXISTS teamplan_dev
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_0900_ai_ci;
