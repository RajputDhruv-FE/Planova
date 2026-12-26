CREATE TABLE workspaces (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name varchar(100) NOT NULL CHECK (char_length(name) >= 2),
    created_by bigint NOT NULL REFERENCES users(id),
    archived_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0
);

-- Archived rows continue to reserve their names.
CREATE UNIQUE INDEX workspace_creator_name ON workspaces (created_by, lower(name));

CREATE TABLE workspace_members (
    workspace_id bigint NOT NULL REFERENCES workspaces(id),
    user_id bigint NOT NULL REFERENCES users(id),
    role varchar(6) NOT NULL CHECK (role IN ('ADMIN', 'MEMBER')),
    joined_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (workspace_id, user_id)
);

CREATE INDEX workspace_members_by_user ON workspace_members (user_id, workspace_id);
