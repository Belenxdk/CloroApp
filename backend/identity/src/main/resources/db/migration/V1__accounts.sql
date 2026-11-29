CREATE TABLE accounts (
    id VARCHAR(40) PRIMARY KEY,
    email VARCHAR(150) NOT NULL UNIQUE,
    display_name VARCHAR(120) NOT NULL,
    role_name VARCHAR(30) NOT NULL CHECK (role_name IN ('Operario', 'Supervisor', 'Jefatura')),
    farms VARCHAR(240) NOT NULL,
    password_hash VARCHAR(100) NOT NULL
);
