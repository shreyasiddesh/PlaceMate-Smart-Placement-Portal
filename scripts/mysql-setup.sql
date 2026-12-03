-- Run ONCE as a MySQL admin (e.g. root) to create the PlaceMate database and a dedicated user:
--   "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -u root -p < scripts\mysql-setup.sql
--
-- BEFORE running: replace CHANGE_ME_STRONG_PASSWORD below with a password of your choice.
-- NEVER commit the edited file: keep a private copy (e.g. scripts\mysql-setup.local.sql, which .gitignore excludes)
-- and put the real password only there. Then export the same value as the DB_PASSWORD environment variable.

CREATE DATABASE IF NOT EXISTS placemate_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'placemate_user'@'localhost' IDENTIFIED BY 'CHANGE_ME_STRONG_PASSWORD';
GRANT ALL PRIVILEGES ON placemate_db.* TO 'placemate_user'@'localhost';
FLUSH PRIVILEGES;
