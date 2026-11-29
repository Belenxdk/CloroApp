CREATE TABLE farms (id VARCHAR(40) PRIMARY KEY, name VARCHAR(120) NOT NULL);
CREATE TABLE barns (
    id VARCHAR(40) PRIMARY KEY,
    farm VARCHAR(40) NOT NULL,
    name VARCHAR(120) NOT NULL,
    CONSTRAINT fk_barn_farm FOREIGN KEY (farm) REFERENCES farms(id)
);
CREATE TABLE points (
    id VARCHAR(40) PRIMARY KEY,
    barn_id VARCHAR(40) NOT NULL,
    name VARCHAR(120) NOT NULL,
    location VARCHAR(180) NOT NULL,
    point_type VARCHAR(80) NOT NULL,
    active BOOLEAN NOT NULL,
    CONSTRAINT fk_point_barn FOREIGN KEY (barn_id) REFERENCES barns(id)
);
CREATE TABLE records (
    id VARCHAR(120) PRIMARY KEY,
    kind VARCHAR(20) NOT NULL,
    point_id VARCHAR(40) NOT NULL,
    parent_id VARCHAR(120),
    occurred BIGINT NOT NULL,
    body TEXT NOT NULL,
    CONSTRAINT fk_record_point FOREIGN KEY (point_id) REFERENCES points(id),
    CONSTRAINT fk_record_parent FOREIGN KEY (parent_id) REFERENCES records(id)
);
CREATE INDEX idx_record_point_time ON records(point_id,kind,occurred);
CREATE INDEX idx_record_parent ON records(parent_id);
CREATE TABLE events (
    id VARCHAR(120) PRIMARY KEY,
    owner VARCHAR(40) NOT NULL,
    body_hash VARCHAR(64) NOT NULL
);
