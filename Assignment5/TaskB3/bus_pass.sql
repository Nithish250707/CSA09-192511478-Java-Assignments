-- Test database for Task B3/B4 (MySQL syntax; run on H2 with MODE=MySQL)
DROP TABLE IF EXISTS bus_pass;
CREATE TABLE bus_pass (
    pass_id   VARCHAR(10)   PRIMARY KEY,
    reg_no    CHAR(9)       NOT NULL,
    name      VARCHAR(60)   NOT NULL,
    route_no  INT           NOT NULL,
    amount    DECIMAL(10,2) NOT NULL CHECK (amount >= 0)
);
