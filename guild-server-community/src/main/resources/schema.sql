-- ---------------------------------------------------------------------------
-- Guild Server Community - idempotent schema
--
-- Applied by Spring's SQL initializer on every start. Every statement must be
-- safe to run again: CREATE TABLE/INDEX IF NOT EXISTS. There is deliberately
-- no migration history table in the community edition; see docs/operations.md.
--
-- Conventions:
--   * commission ids are globally unique (the Guild Server generates them), so commission_id is
--     the primary key and the event aggregate id;
--   * projections (guild_commission*, guild_workspace, node/group mirrors) can be
--     rebuilt; the event store cannot;
--   * attachment access is a projection; blob bytes live on disk;
--   * timestamps come from the application clock.
-- ---------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS guild_node (
    id                 VARCHAR(64)    NOT NULL,
    display_name       VARCHAR(200)   NOT NULL,
    description        VARCHAR(2048),
    public_key         VARCHAR(1024)  NOT NULL,
    key_fingerprint    VARCHAR(64)    NOT NULL,
    role_origin        BOOLEAN        NOT NULL DEFAULT TRUE,
    role_worker        BOOLEAN        NOT NULL DEFAULT TRUE,
    enabled            BOOLEAN        NOT NULL DEFAULT TRUE,
    link_state         VARCHAR(16)    NOT NULL DEFAULT 'UNKNOWN',
    last_seen_at       TIMESTAMP WITH TIME ZONE,
    profile_updated_at TIMESTAMP WITH TIME ZONE,
    created_at         TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at         TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_guild_node PRIMARY KEY (id),
    CONSTRAINT ux_guild_node_fingerprint UNIQUE (key_fingerprint),
    CONSTRAINT ck_guild_node_link_state CHECK (link_state IN ('UNKNOWN', 'ONLINE', 'OFFLINE', 'DISABLED'))
);

CREATE TABLE IF NOT EXISTS guild_workspace (
    node_id        VARCHAR(64)   NOT NULL,
    remote_id      VARCHAR(128)  NOT NULL,
    title          VARCHAR(200)  NOT NULL,
    description    VARCHAR(2048),
    description_updated_at TIMESTAMP WITH TIME ZONE,
    reported_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_guild_workspace PRIMARY KEY (node_id, remote_id),
    CONSTRAINT fk_guild_workspace_node FOREIGN KEY (node_id)
        REFERENCES guild_node (id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS ix_guild_workspace_node ON guild_workspace (node_id, title);

ALTER TABLE guild_node ADD COLUMN IF NOT EXISTS profile_updated_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE guild_workspace ADD COLUMN IF NOT EXISTS description VARCHAR(2048);
ALTER TABLE guild_workspace ADD COLUMN IF NOT EXISTS description_updated_at TIMESTAMP WITH TIME ZONE;

CREATE TABLE IF NOT EXISTS guild_group (
    id          VARCHAR(64)   NOT NULL,
    name        VARCHAR(200)  NOT NULL,
    description VARCHAR(2048),
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_guild_group PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS guild_group_member (
    group_id   VARCHAR(64) NOT NULL,
    node_id    VARCHAR(64) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_guild_group_member PRIMARY KEY (group_id, node_id),
    CONSTRAINT fk_guild_group_member_group FOREIGN KEY (group_id)
        REFERENCES guild_group (id) ON DELETE CASCADE,
    CONSTRAINT fk_guild_group_member_node FOREIGN KEY (node_id)
        REFERENCES guild_node (id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS ix_guild_group_member_node ON guild_group_member (node_id);

-- ---------------------------------------------------------------------------
-- Commission projection. The event store is authoritative; this row is derived and
-- updated in the same transaction as the appended event.
-- ---------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS guild_commission (
    commission_id              VARCHAR(128)  NOT NULL,
    origin_node_id        VARCHAR(64)   NOT NULL,
    target_node_id        VARCHAR(64)   NOT NULL,
    target_workspace_id   VARCHAR(128)  NOT NULL,
    target_workspace_title VARCHAR(200),
    group_id              VARCHAR(64),
    access_mode           VARCHAR(3)    NOT NULL DEFAULT '750',
    title                 VARCHAR(500),
    commission_text            CLOB          NOT NULL,
    commission_value           BIGINT        NOT NULL DEFAULT 0,
    requested_sandbox_permission  VARCHAR(64),
    status                VARCHAR(16)   NOT NULL,
    round_no              INTEGER       NOT NULL DEFAULT 1,
    request_hash          VARCHAR(64)   NOT NULL,
    client_json           CLOB,
    guild_json            CLOB,
    last_error            VARCHAR(2048),
    created_at            TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at            TIMESTAMP WITH TIME ZONE NOT NULL,
    reported_at           TIMESTAMP WITH TIME ZONE,
    last_resumed_at       TIMESTAMP WITH TIME ZONE,
    last_event_version    INTEGER       NOT NULL DEFAULT 0,
    CONSTRAINT pk_guild_commission PRIMARY KEY (commission_id),
    CONSTRAINT fk_guild_commission_origin FOREIGN KEY (origin_node_id)
        REFERENCES guild_node (id),
    CONSTRAINT fk_guild_commission_target FOREIGN KEY (target_node_id)
        REFERENCES guild_node (id),
    CONSTRAINT ck_guild_commission_status CHECK (status IN ('IN_PROGRESS', 'COMPLETED', 'DECLINED')),
    CONSTRAINT ck_guild_commission_round CHECK (round_no > 0)
);

-- ACLs are three octal digits on the wire and in the domain. Convert rows written
-- by the old symbolic representation before narrowing the column.
UPDATE guild_commission
SET access_mode =
        CASE WHEN SUBSTRING(access_mode, 1, 1) = 'r' THEN '4' ELSE '0' END ||
        CASE WHEN SUBSTRING(access_mode, 2, 1) = 'w' THEN '2' ELSE '0' END ||
        CASE WHEN SUBSTRING(access_mode, 3, 1) = 'x' THEN '1' ELSE '0' END ||
        CASE WHEN SUBSTRING(access_mode, 4, 1) = 'r' THEN '4' ELSE '0' END ||
        CASE WHEN SUBSTRING(access_mode, 5, 1) = 'w' THEN '2' ELSE '0' END ||
        CASE WHEN SUBSTRING(access_mode, 6, 1) = 'x' THEN '1' ELSE '0' END ||
        CASE WHEN SUBSTRING(access_mode, 7, 1) = 'r' THEN '4' ELSE '0' END ||
        CASE WHEN SUBSTRING(access_mode, 8, 1) = 'w' THEN '2' ELSE '0' END ||
        CASE WHEN SUBSTRING(access_mode, 9, 1) = 'x' THEN '1' ELSE '0' END
WHERE LENGTH(access_mode) = 9;

ALTER TABLE guild_commission ALTER COLUMN access_mode SET DATA TYPE VARCHAR(3);
ALTER TABLE guild_commission ALTER COLUMN access_mode SET DEFAULT '750';

CREATE INDEX IF NOT EXISTS ix_guild_commission_origin_updated ON guild_commission (origin_node_id, updated_at);
CREATE INDEX IF NOT EXISTS ix_guild_commission_target_status ON guild_commission (target_node_id, status);
CREATE INDEX IF NOT EXISTS ix_guild_commission_hash ON guild_commission (origin_node_id, request_hash);

CREATE TABLE IF NOT EXISTS guild_commission_round (
    commission_id       VARCHAR(128) NOT NULL,
    round_no       INTEGER      NOT NULL,
    state          VARCHAR(16)  NOT NULL,
    outcome        VARCHAR(16),
    summary        CLOB,
    artifacts_json CLOB,
    files_json     CLOB,
    opened_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    closed_at      TIMESTAMP WITH TIME ZONE,
    reported_at    TIMESTAMP WITH TIME ZONE,
    CONSTRAINT pk_guild_commission_round PRIMARY KEY (commission_id, round_no),
    CONSTRAINT fk_guild_commission_round_commission FOREIGN KEY (commission_id)
        REFERENCES guild_commission (commission_id) ON DELETE CASCADE,
    CONSTRAINT ck_guild_commission_round_state CHECK (state IN ('OPEN', 'COMPLETED', 'DECLINED')),
    CONSTRAINT ck_guild_commission_round_number CHECK (round_no > 0)
);

-- The publish text and every append/steer message, projected from events so the
-- console and future readers do not parse event JSON.
CREATE TABLE IF NOT EXISTS guild_commission_message (
    commission_id      VARCHAR(128) NOT NULL,
    seq           INTEGER      NOT NULL,
    round_no      INTEGER      NOT NULL,
    kind          VARCHAR(16)  NOT NULL,
    content       CLOB,
    files_json    CLOB,
    event_version INTEGER      NOT NULL,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_guild_commission_message PRIMARY KEY (commission_id, seq),
    CONSTRAINT fk_guild_commission_message_commission FOREIGN KEY (commission_id)
        REFERENCES guild_commission (commission_id) ON DELETE CASCADE,
    CONSTRAINT ck_guild_commission_message_kind CHECK (kind IN ('PUBLISHED', 'APPENDED', 'RESUMED'))
);

-- Attachment access projection. No foreign key to guild_commission: this table is
-- truncated and rebuilt together with the other projections, and a foreign key
-- would either block the rebuild or cascade-delete access rows.
CREATE TABLE IF NOT EXISTS guild_commission_attachment (
    commission_id         VARCHAR(128) NOT NULL,
    round_no         INTEGER      NOT NULL,
    direction        VARCHAR(16)  NOT NULL,
    digest           VARCHAR(71)  NOT NULL,
    file_name        VARCHAR(255) NOT NULL,
    byte_size        BIGINT       NOT NULL,
    uploader_node_id VARCHAR(64)  NOT NULL,
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_guild_commission_attachment PRIMARY KEY (commission_id, round_no, direction, digest),
    CONSTRAINT ck_guild_attachment_direction CHECK (direction IN ('REQUEST', 'REPORT')),
    CONSTRAINT ck_guild_attachment_size CHECK (byte_size >= 0)
);

CREATE INDEX IF NOT EXISTS ix_guild_attachment_digest ON guild_commission_attachment (digest);

-- ---------------------------------------------------------------------------
-- Event store. Append-only except the downlink_* columns, which the delivery
-- pump updates. One event has at most one downlink target.
-- ---------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS guild_commission_event (
    id                      BIGINT GENERATED BY DEFAULT AS IDENTITY,
    aggregate_id            VARCHAR(128) NOT NULL,
    commission_id                VARCHAR(128) NOT NULL,
    origin_node_id          VARCHAR(64)  NOT NULL,
    version                 INTEGER      NOT NULL,
    event_type              VARCHAR(48)  NOT NULL,
    command_id              VARCHAR(160),
    actor_node_id           VARCHAR(64),
    payload_json            CLOB         NOT NULL,
    metadata_json           CLOB,
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL,
    downlink_target_node_id VARCHAR(64),
    downlink_state          VARCHAR(12)  NOT NULL DEFAULT 'NONE',
    downlink_attempts       INTEGER      NOT NULL DEFAULT 0,
    downlink_sent_at        TIMESTAMP WITH TIME ZONE,
    CONSTRAINT pk_guild_commission_event PRIMARY KEY (id),
    CONSTRAINT ux_guild_commission_event_version UNIQUE (aggregate_id, version),
    CONSTRAINT ux_guild_commission_event_command UNIQUE (command_id),
    CONSTRAINT ck_guild_event_downlink CHECK (downlink_state IN ('NONE', 'PENDING', 'SENT')),
    CONSTRAINT ck_guild_event_version CHECK (version > 0)
);

CREATE INDEX IF NOT EXISTS ix_guild_event_commission ON guild_commission_event (origin_node_id, commission_id, version);
CREATE INDEX IF NOT EXISTS ix_guild_event_downlink
    ON guild_commission_event (downlink_target_node_id, downlink_state, id);

CREATE TABLE IF NOT EXISTS guild_commission_snapshot (
    commission_id       VARCHAR(128) NOT NULL,
    version        INTEGER      NOT NULL,
    schema_version INTEGER      NOT NULL DEFAULT 1,
    state_json     CLOB         NOT NULL,
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_guild_commission_snapshot PRIMARY KEY (commission_id),
    CONSTRAINT ck_guild_snapshot_version CHECK (version > 0)
);

-- ---------------------------------------------------------------------------
-- Staged attachment bytes (metadata only; the file lives in the data dir).
-- ---------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS guild_blob (
    digest           VARCHAR(71)  NOT NULL,
    byte_size        BIGINT       NOT NULL,
    relative_path    VARCHAR(512) NOT NULL,
    uploader_node_id VARCHAR(64)  NOT NULL,
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_guild_blob PRIMARY KEY (digest),
    CONSTRAINT ck_guild_blob_size CHECK (byte_size >= 0)
);

CREATE INDEX IF NOT EXISTS ix_guild_blob_expires ON guild_blob (expires_at);
