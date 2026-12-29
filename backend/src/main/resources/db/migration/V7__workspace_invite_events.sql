-- No link, digest, message body or recipient address in the audit trail.
CREATE TABLE workspace_invite_events (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    invitation_id bigint NOT NULL REFERENCES workspace_invites(id),
    actor_id bigint NOT NULL REFERENCES users(id),
    action varchar(10) NOT NULL CHECK (action IN ('CREATE','RESEND','REVOKE','ACCEPT')),
    occurred_at timestamptz NOT NULL DEFAULT clock_timestamp()
);
CREATE INDEX workspace_invite_event_actor ON workspace_invite_events(actor_id, occurred_at);
CREATE INDEX workspace_invite_event_link ON workspace_invite_events(invitation_id, occurred_at);
CREATE INDEX workspace_invite_recipient ON workspace_invites(workspace_id, email);
