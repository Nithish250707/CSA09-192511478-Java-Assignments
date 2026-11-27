-- Local test database created only for this assignment (no real credentials).
DROP TABLE IF EXISTS users;
CREATE TABLE users (id VARCHAR(30) PRIMARY KEY, pwd VARCHAR(60) NOT NULL, role VARCHAR(10) NOT NULL);
INSERT INTO users VALUES ('admin', 'S3cure!Pass', 'ADMIN');
INSERT INTO users VALUES ('192511478', 'nithish@123', 'STUDENT');
INSERT INTO users VALUES ('o''brien', 'irish#1', 'STUDENT');
