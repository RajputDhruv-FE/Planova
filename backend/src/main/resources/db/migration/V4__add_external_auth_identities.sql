CREATE TABLE user_identities (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id bigint NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    provider varchar(32) NOT NULL CHECK (provider IN ('GOOGLE')),
    provider_subject varchar(255) COLLATE "C" NOT NULL CHECK (btrim(provider_subject) <> ''),
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (provider, provider_subject),
    UNIQUE (user_id, provider)
);

ALTER TABLE users ALTER COLUMN password_hash DROP NOT NULL;
ALTER TABLE users ADD CONSTRAINT users_password_bcrypt
    CHECK (password_hash IS NULL OR password_hash ~ '^\$2[aby]\$(0[4-9]|[12][0-9]|3[01])\$[./A-Za-z0-9]{53}$');

-- A passwordless user may exist transiently while the same transaction inserts its identity.
CREATE FUNCTION check_user_auth_method() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF EXISTS (SELECT 1 FROM users WHERE id = NEW.id AND password_hash IS NULL)
       AND NOT EXISTS (SELECT 1 FROM user_identities WHERE user_id = NEW.id) THEN
        RAISE EXCEPTION 'Authentication method required' USING ERRCODE = '23514';
    END IF;
    RETURN NULL;
END;
$$;

CREATE CONSTRAINT TRIGGER users_require_auth_method
    AFTER INSERT OR UPDATE OF password_hash ON users
    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW
    WHEN (NEW.password_hash IS NULL)
    EXECUTE FUNCTION check_user_auth_method();

-- Serialize removal with password changes by writing the same parent row. The deferred
-- trigger checks the final state, including deletion of both rows during account cleanup.
CREATE FUNCTION guard_identity_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        UPDATE users SET password_hash = password_hash, version = version + 1,
            updated_at = clock_timestamp() WHERE id = OLD.user_id;
        RETURN OLD;
    END IF;
    RAISE EXCEPTION 'Identity replacement or truncation is not supported' USING ERRCODE = '23514';
END;
$$;

CREATE TRIGGER identity_change_guard BEFORE UPDATE OR DELETE ON user_identities
    FOR EACH ROW EXECUTE FUNCTION guard_identity_change();
CREATE TRIGGER identity_truncate_guard BEFORE TRUNCATE ON user_identities
    FOR EACH STATEMENT EXECUTE FUNCTION guard_identity_change();
