-- Campus Event Registration - schema (MySQL syntax; run on H2 in MODE=MySQL for this assignment)
CREATE TABLE IF NOT EXISTS event (
    event_id    INT          PRIMARY KEY,
    title       VARCHAR(60)  NOT NULL,
    event_date  DATE         NOT NULL,
    capacity    INT          NOT NULL CHECK (capacity > 0)
);

CREATE TABLE IF NOT EXISTS registration (
    reg_id         INT          AUTO_INCREMENT PRIMARY KEY,
    student_reg_no CHAR(9)      NOT NULL,
    student_name   VARCHAR(60)  NOT NULL,
    department     VARCHAR(10)  NOT NULL,
    email          VARCHAR(80)  NOT NULL,
    event_id       INT          NOT NULL,
    registered_at  TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_reg_event FOREIGN KEY (event_id) REFERENCES event(event_id),
    CONSTRAINT uq_student_event UNIQUE (student_reg_no, event_id)      -- a student cannot register twice for one event
);

CREATE INDEX IF NOT EXISTS ix_reg_event ON registration(event_id);

INSERT INTO event (event_id, title, event_date, capacity) VALUES
 (1, 'Battle of Bands', '2026-12-10', 300),
 (2, 'Classical Dance',  '2026-12-11', 150),
 (3, 'Coding Marathon',  '2026-12-12', 200),
 (4, 'Quiz Bowl',        '2026-12-12', 120);
