CREATE TABLE project_invites (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    project_id bigint NOT NULL REFERENCES projects(id),
    email varchar(254) NOT NULL CHECK (email <> '' AND email = lower(btrim(email))),
    role varchar(7) NOT NULL CHECK (role IN ('MANAGER', 'MEMBER')),
    token_hash varchar(64) NOT NULL UNIQUE CHECK (token_hash ~ '^[0-9a-f]{64}$'),
    invited_by bigint NOT NULL REFERENCES users(id),
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at timestamptz NOT NULL CHECK (expires_at > created_at),
    accepted_at timestamptz,
    accepted_by bigint REFERENCES users(id),
    revoked_at timestamptz,
    status varchar(8) NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'ACCEPTED', 'EXPIRED', 'REVOKED')),
    delivery_status varchar(7) NOT NULL DEFAULT 'PENDING'
        CHECK (delivery_status IN ('PENDING', 'SENT', 'FAILED')),
    last_attempt_at timestamptz,
    attempt_count integer NOT NULL DEFAULT 0 CHECK (attempt_count >= 0),
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    CHECK ((status = 'ACCEPTED') = (accepted_at IS NOT NULL)),
    CHECK ((status = 'ACCEPTED') = (accepted_by IS NOT NULL)),
    CHECK ((status = 'REVOKED') = (revoked_at IS NOT NULL)),
    CHECK (accepted_at IS NULL OR (accepted_at >= created_at AND accepted_at < expires_at)),
    CHECK (revoked_at IS NULL OR revoked_at >= created_at),
    CHECK ((attempt_count = 0) = (last_attempt_at IS NULL)),
    CHECK (delivery_status = 'PENDING' OR attempt_count > 0)
);

-- Expire elapsed pending rows in the issuing transaction before reinviting.
CREATE UNIQUE INDEX project_invites_pending_email
    ON project_invites (project_id, email) WHERE status = 'PENDING';
CREATE INDEX project_invites_pending_by_project
    ON project_invites (project_id, expires_at, id) WHERE status = 'PENDING';
CREATE INDEX project_invites_pending_by_inviter
    ON project_invites (project_id, invited_by) WHERE status = 'PENDING';

-- No link, digest, message body or recipient address in the audit trail.
CREATE TABLE project_invite_events (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    invitation_id bigint NOT NULL REFERENCES project_invites(id),
    actor_id bigint NOT NULL REFERENCES users(id),
    action varchar(10) NOT NULL CHECK (action IN ('CREATE','RESEND','REVOKE','ACCEPT')),
    occurred_at timestamptz NOT NULL DEFAULT clock_timestamp()
);
CREATE INDEX project_invite_event_actor ON project_invite_events(actor_id, occurred_at);
CREATE INDEX project_invite_event_link ON project_invite_events(invitation_id, occurred_at);
CREATE INDEX project_invite_recipient ON project_invites(project_id, email);
