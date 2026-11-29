CREATE TABLE evidence (
    point_id VARCHAR(40) NOT NULL,
    id VARCHAR(100) NOT NULL,
    captured_at BIGINT NOT NULL,
    author VARCHAR(40) NOT NULL,
    image_bytes MEDIUMBLOB NOT NULL,
    PRIMARY KEY(point_id,id),
    CONSTRAINT fk_evidence_point FOREIGN KEY (point_id) REFERENCES points(id)
);
CREATE INDEX idx_evidence_recent ON evidence(point_id,captured_at);
