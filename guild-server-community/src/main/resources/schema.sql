-- ---------------------------------------------------------------------------
-- Guild Server Community - idempotent schema
--
-- Applied by Spring's SQL initializer on every start. Every statement must be
-- safe to run again: CREATE TABLE/INDEX IF NOT EXISTS. There is deliberately
-- no migration history table in the community edition; see docs/operations.md.
--
-- Conventions:
--   * quest ids are globally unique (the hub generates them), so quest_id is
--     the primary key and the event aggregate id;
--   * projections (guild_quest*, guild_workspace, node/group mirrors) can be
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
    reported_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_guild_workspace PRIMARY KEY (node_id, remote_id),
    CONSTRAINT fk_guild_workspace_node FOREIGN KEY (node_id)
        REFERENCES guild_node (id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS ix_guild_workspace_node ON guild_workspace (node_id, title);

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
-- Quest projection. The event store is authoritative; this row is derived and
-- updated in the same transaction as the appended event.
-- ---------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS guild_quest (
    quest_id              VARCHAR(128)  NOT NULL,
    origin_node_id        VARCHAR(64)   NOT NULL,
    target_node_id        VARCHAR(64)   NOT NULL,
    target_workspace_id   VARCHAR(128)  NOT NULL,
    target_workspace_title VARCHAR(200),
    group_id              VARCHAR(64),
    access_mode           VARCHAR(9)    NOT NULL DEFAULT 'rwxr-x---',
    title                 VARCHAR(500),
    quest_text            CLOB          NOT NULL,
    quest_value           BIGINT        NOT NULL DEFAULT 0,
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
    CONSTRAINT pk_guild_quest PRIMARY KEY (quest_id),
    CONSTRAINT fk_guild_quest_origin FOREIGN KEY (origin_node_id)
        REFERENCES guild_node (id),
    CONSTRAINT fk_guild_quest_target FOREIGN KEY (target_node_id)
        REFERENCES guild_node (id),
    CONSTRAINT ck_guild_quest_status CHECK (status IN ('IN_PROGRESS', 'COMPLETED', 'DECLINED')),
    CONSTRAINT ck_guild_quest_round CHECK (round_no > 0)
);

CREATE INDEX IF NOT EXISTS ix_guild_quest_origin_updated ON guild_quest (origin_node_id, updated_at);
CREATE INDEX IF NOT EXISTS ix_guild_quest_target_status ON guild_quest (target_node_id, status);
CREATE INDEX IF NOT EXISTS ix_guild_quest_hash ON guild_quest (origin_node_id, request_hash);

CREATE TABLE IF NOT EXISTS guild_quest_round (
    quest_id       VARCHAR(128) NOT NULL,
    round_no       INTEGER      NOT NULL,
    state          VARCHAR(16)  NOT NULL,
    outcome        VARCHAR(16),
    summary        CLOB,
    artifacts_json CLOB,
    files_json     CLOB,
    opened_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    closed_at      TIMESTAMP WITH TIME ZONE,
    reported_at    TIMESTAMP WITH TIME ZONE,
    CONSTRAINT pk_guild_quest_round PRIMARY KEY (quest_id, round_no),
    CONSTRAINT fk_guild_quest_round_quest FOREIGN KEY (quest_id)
        REFERENCES guild_quest (quest_id) ON DELETE CASCADE,
    CONSTRAINT ck_guild_quest_round_state CHECK (state IN ('OPEN', 'COMPLETED', 'DECLINED')),
    CONSTRAINT ck_guild_quest_round_number CHECK (round_no > 0)
);

-- The publish text and every append/steer message, projected from events so the
-- console and future readers do not parse event JSON.
CREATE TABLE IF NOT EXISTS guild_quest_message (
    quest_id      VARCHAR(128) NOT NULL,
    seq           INTEGER      NOT NULL,
    round_no      INTEGER      NOT NULL,
    kind          VARCHAR(16)  NOT NULL,
    content       CLOB,
    files_json    CLOB,
    event_version INTEGER      NOT NULL,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_guild_quest_message PRIMARY KEY (quest_id, seq),
    CONSTRAINT fk_guild_quest_message_quest FOREIGN KEY (quest_id)
        REFERENCES guild_quest (quest_id) ON DELETE CASCADE,
    CONSTRAINT ck_guild_quest_message_kind CHECK (kind IN ('PUBLISHED', 'APPENDED', 'RESUMED'))
);

-- Attachment access projection. No foreign key to guild_quest: this table is
-- truncated and rebuilt together with the other projections, and a foreign key
-- would either block the rebuild or cascade-delete access rows.
CREATE TABLE IF NOT EXISTS guild_quest_attachment (
    quest_id         VARCHAR(128) NOT NULL,
    round_no         INTEGER      NOT NULL,
    direction        VARCHAR(16)  NOT NULL,
    digest           VARCHAR(71)  NOT NULL,
    file_name        VARCHAR(255) NOT NULL,
    byte_size        BIGINT       NOT NULL,
    uploader_node_id VARCHAR(64)  NOT NULL,
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_guild_quest_attachment PRIMARY KEY (quest_id, round_no, direction, digest),
    CONSTRAINT ck_guild_attachment_direction CHECK (direction IN ('REQUEST', 'REPORT')),
    CONSTRAINT ck_guild_attachment_size CHECK (byte_size >= 0)
);

CREATE INDEX IF NOT EXISTS ix_guild_attachment_digest ON guild_quest_attachment (digest);

-- ---------------------------------------------------------------------------
-- Event store. Append-only except the downlink_* columns, which the delivery
-- pump updates. One event has at most one downlink target.
-- ---------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS guild_quest_event (
    id                      BIGINT GENERATED BY DEFAULT AS IDENTITY,
    aggregate_id            VARCHAR(128) NOT NULL,
    quest_id                VARCHAR(128) NOT NULL,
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
    CONSTRAINT pk_guild_quest_event PRIMARY KEY (id),
    CONSTRAINT ux_guild_quest_event_version UNIQUE (aggregate_id, version),
    CONSTRAINT ux_guild_quest_event_command UNIQUE (command_id),
    CONSTRAINT ck_guild_event_downlink CHECK (downlink_state IN ('NONE', 'PENDING', 'SENT')),
    CONSTRAINT ck_guild_event_version CHECK (version > 0)
);

CREATE INDEX IF NOT EXISTS ix_guild_event_quest ON guild_quest_event (origin_node_id, quest_id, version);
CREATE INDEX IF NOT EXISTS ix_guild_event_downlink
    ON guild_quest_event (downlink_target_node_id, downlink_state, id);

CREATE TABLE IF NOT EXISTS guild_quest_snapshot (
    quest_id       VARCHAR(128) NOT NULL,
    version        INTEGER      NOT NULL,
    schema_version INTEGER      NOT NULL DEFAULT 1,
    state_json     CLOB         NOT NULL,
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_guild_quest_snapshot PRIMARY KEY (quest_id),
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
