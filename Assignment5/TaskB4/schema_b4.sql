-- Production-style table for all 12 campuses (MySQL syntax; H2 MODE=MySQL here)
DROP TABLE IF EXISTS bus_pass_all;
CREATE TABLE bus_pass_all (
    pass_id     INT           PRIMARY KEY,
    reg_no      CHAR(9)       NOT NULL,
    name        VARCHAR(60)   NOT NULL,
    route_no    INT           NOT NULL,
    stop        VARCHAR(40)   NOT NULL,
    valid_until DATE          NOT NULL,
    amount      DECIMAL(10,2) NOT NULL CHECK (amount >= 0),
    campus      INT           NOT NULL DEFAULT 1
);
CREATE INDEX ix_pass_route ON bus_pass_all(route_no);
CREATE INDEX ix_pass_reg   ON bus_pass_all(reg_no);
