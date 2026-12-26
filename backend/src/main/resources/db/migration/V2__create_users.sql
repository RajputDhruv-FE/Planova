CREATE TABLE users (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name varchar(100) NOT NULL CHECK (char_length(name) >= 2),
    email varchar(254) NOT NULL UNIQUE CHECK (email = lower(email)),
    password_hash varchar(60) NOT NULL CHECK (char_length(password_hash) = 60),
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0
);
