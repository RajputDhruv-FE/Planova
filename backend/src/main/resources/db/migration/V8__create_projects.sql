CREATE TABLE projects (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    workspace_id bigint NOT NULL REFERENCES workspaces(id),
    name varchar(100) NOT NULL CHECK (name = btrim(name) AND char_length(name) >= 2),
    description varchar(2000),
    start_date date NOT NULL,
    target_deadline date NOT NULL CHECK (target_deadline >= start_date),
    created_by bigint NOT NULL REFERENCES users(id),
    archived_at timestamptz,
    graph_version bigint NOT NULL DEFAULT 0 CHECK (graph_version >= 0),
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0)
);

CREATE UNIQUE INDEX project_workspace_name ON projects(workspace_id, lower(name));
CREATE INDEX project_directory ON projects(workspace_id, (archived_at IS NULL), id DESC);

CREATE TABLE project_members (
    project_id bigint NOT NULL REFERENCES projects(id),
    user_id bigint NOT NULL REFERENCES users(id),
    role varchar(7) NOT NULL CHECK (role IN ('MANAGER','MEMBER')),
    joined_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY(project_id,user_id)
);
CREATE INDEX project_members_by_user ON project_members(user_id, project_id);
