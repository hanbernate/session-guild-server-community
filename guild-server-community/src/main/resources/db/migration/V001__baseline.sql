-- ---------------------------------------------------------------------------
-- Guild Server Community - baseline schema (H2 2.x)
--
-- Applied by the R2DBC schema migrator on first start. The migrator owns the
-- guild_schema_history table; this script must never create or alter it.
--
-- Conventions:
--   * timestamps are TIMESTAMP WITH TIME ZONE and always written from the
--     application clock, never from H2's clock;
--   * every mutable aggregate carries lock_version for optimistic locking;
--   * text that can be large uses VARCHAR(1048576) (1 MiB) so the same DDL is
--     valid on H2 and close to a PostgreSQL TEXT column;
--   * identifiers that arrive on the wire are stored as VARCHAR, not UUID,
--     because quest ids and node ids are opaque protocol values.
-- ---------------------------------------------------------------------------

CREATE TABLE guild_node (
    id                  VARCHAR(64)     NOT NULL,
    display_name        VARCHAR(200)    NOT NULL,
    endpoint_url        VARCHAR(2048),
    public_key          VARCHAR(1024)   NOT NULL,
    key_fingerprint     VARCHAR(64)     NOT NULL,
    role_origin         BOOLEAN         NOT NULL DEFAULT TRUE,
    role_worker         BOOLEAN         NOT NULL DEFAULT TRUE,
    enabled             BOOLEAN         NOT NULL DEFAULT TRUE,
    link_state          VARCHAR(16)     NOT NULL DEFAULT 'UNKNOWN',
    protocol_version    INTEGER         NOT NULL DEFAULT 1,
    description         VARCHAR(2048),
    last_seen_at        TIMESTAMP WITH TIME ZONE,
    last_connected_at   TIMESTAMP WITH TIME ZONE,
    last_error          VARCHAR(2048),
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    lock_version        BIGINT          NOT NULL DEFAULT 0,
    CONSTRAINT pk_guild_node PRIMARY KEY (id),
    CONSTRAINT ux_guild_node_fingerprint UNIQUE (key_fingerprint),
    CONSTRAINT ck_guild_node_link_state CHECK (link_state IN ('UNKNOWN', 'ONLINE', 'OFFLINE', 'DISABLED'))
);

CREATE TABLE guild_workspace (
    node_id         VARCHAR(64)   NOT NULL,
    remote_id       VARCHAR(128)  NOT NULL,
    title           VARCHAR(200)  NOT NULL,
    first_seen_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    last_seen_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_guild_workspace PRIMARY KEY (node_id, remote_id),
    CONSTRAINT fk_guild_workspace_node FOREIGN KEY (node_id)
        REFERENCES guild_node (id) ON DELETE CASCADE
);

CREATE INDEX ix_guild_workspace_node ON guild_workspace (node_id, title);

CREATE TABLE guild_group (
    id              VARCHAR(64)   NOT NULL,
    name            VARCHAR(200)  NOT NULL,
    description     VARCHAR(2048),
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_guild_group PRIMARY KEY (id)
);

CREATE TABLE guild_group_member (
    group_id        VARCHAR(64)   NOT NULL,
    node_id         VARCHAR(64)   NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_guild_group_member PRIMARY KEY (group_id, node_id),
    CONSTRAINT fk_guild_group_member_group FOREIGN KEY (group_id)
        REFERENCES guild_group (id) ON DELETE CASCADE,
    CONSTRAINT fk_guild_group_member_node FOREIGN KEY (node_id)
        REFERENCES guild_node (id) ON DELETE CASCADE
);

CREATE INDEX ix_guild_group_member_node ON guild_group_member (node_id);

CREATE TABLE guild_quest (
    origin_node_id          VARCHAR(64)     NOT NULL,
    id                      VARCHAR(128)    NOT NULL,
    target_node_id          VARCHAR(64)     NOT NULL,
    target_workspace_id     VARCHAR(128)    NOT NULL,
    target_workspace_title  VARCHAR(200),
    group_id                VARCHAR(64)     NOT NULL,
    access_mode             VARCHAR(9)      NOT NULL DEFAULT 'rwxr-x---',
    contractor_session_id   VARCHAR(128),
    title                   VARCHAR(500),
    quest_text              VARCHAR(1048576) NOT NULL,
    requested_permission    VARCHAR(64),
    granted_permission      VARCHAR(64),
    status                  VARCHAR(16)     NOT NULL,
    round_no                INTEGER         NOT NULL DEFAULT 1,
    request_hash            VARCHAR(64)     NOT NULL,
    client_json             VARCHAR(65536),
    guild_json              VARCHAR(65536),
    last_error              VARCHAR(2048),
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at              TIMESTAMP WITH TIME ZONE NOT NULL,
    reported_at             TIMESTAMP WITH TIME ZONE,
    lock_version            BIGINT          NOT NULL DEFAULT 0,
    CONSTRAINT pk_guild_quest PRIMARY KEY (origin_node_id, id),
    CONSTRAINT fk_guild_quest_origin FOREIGN KEY (origin_node_id)
        REFERENCES guild_node (id) ON DELETE CASCADE,
    CONSTRAINT fk_guild_quest_target FOREIGN KEY (target_node_id)
        REFERENCES guild_node (id),
    CONSTRAINT fk_guild_quest_group FOREIGN KEY (group_id)
        REFERENCES guild_group (id),
    CONSTRAINT ck_guild_quest_status CHECK (status IN (
        'ACCEPTED', 'DISPATCHED', 'IN_PROGRESS', 'COMPLETED', 'DECLINED', 'CANCELLED', 'FAILED'
    )),
    CONSTRAINT ck_guild_quest_round CHECK (round_no > 0)
);

CREATE INDEX ix_guild_quest_target_status ON guild_quest (target_node_id, status);
CREATE INDEX ix_guild_quest_origin_updated ON guild_quest (origin_node_id, updated_at);
CREATE INDEX ix_guild_quest_status_updated ON guild_quest (status, updated_at);

-- One target Session belongs to at most one quest. NULL (not yet dispatched) is
-- ignored by H2's unique index, so only accepted sessions participate.
CREATE UNIQUE INDEX ux_guild_quest_target_session
    ON guild_quest (target_node_id, contractor_session_id);

-- The target node's ledger is keyed by questId, not by (origin, questId).
-- Two origins must not forward the same id to the same worker; the hub rejects
-- the second publish instead of letting the target return a confusing 409.
CREATE UNIQUE INDEX ux_guild_quest_target_id
    ON guild_quest (target_node_id, id);

CREATE TABLE guild_quest_round (
    origin_node_id  VARCHAR(64)     NOT NULL,
    quest_id        VARCHAR(128)    NOT NULL,
    round_no        INTEGER         NOT NULL,
    state           VARCHAR(16)     NOT NULL,
    outcome         VARCHAR(16),
    summary         VARCHAR(1048576),
    artifacts_json  VARCHAR(1048576),
    files_json      VARCHAR(1048576),
    opened_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    closed_at       TIMESTAMP WITH TIME ZONE,
    reported_at     TIMESTAMP WITH TIME ZONE,
    CONSTRAINT pk_guild_quest_round PRIMARY KEY (origin_node_id, quest_id, round_no),
    CONSTRAINT fk_guild_quest_round_quest FOREIGN KEY (origin_node_id, quest_id)
        REFERENCES guild_quest (origin_node_id, id) ON DELETE CASCADE,
    CONSTRAINT ck_guild_quest_round_state CHECK (state IN ('OPEN', 'COMPLETED', 'DECLINED', 'CANCELLED')),
    CONSTRAINT ck_guild_quest_round_outcome CHECK (outcome IS NULL OR outcome IN ('completed', 'declined')),
    CONSTRAINT ck_guild_quest_round_number CHECK (round_no > 0)
);

CREATE TABLE guild_event (
    id              BIGINT GENERATED BY DEFAULT AS IDENTITY,
    origin_node_id  VARCHAR(64)     NOT NULL,
    quest_id        VARCHAR(128)    NOT NULL,
    event_type      VARCHAR(64)     NOT NULL,
    round_no        INTEGER         NOT NULL,
    event_key       VARCHAR(255)    NOT NULL,
    payload_json    VARCHAR(1048576) NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_guild_event PRIMARY KEY (id),
    CONSTRAINT ux_guild_event_key UNIQUE (origin_node_id, event_key),
    CONSTRAINT fk_guild_event_quest FOREIGN KEY (origin_node_id, quest_id)
        REFERENCES guild_quest (origin_node_id, id) ON DELETE CASCADE,
    CONSTRAINT ck_guild_event_round CHECK (round_no > 0)
);

CREATE INDEX ix_guild_event_origin_id ON guild_event (origin_node_id, id);
CREATE INDEX ix_guild_event_expires ON guild_event (expires_at);

CREATE TABLE guild_blob (
    owner_node_id   VARCHAR(64)     NOT NULL,
    digest          VARCHAR(71)     NOT NULL,
    file_name       VARCHAR(255)    NOT NULL,
    byte_size       BIGINT          NOT NULL,
    relative_path   VARCHAR(512)    NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_guild_blob PRIMARY KEY (owner_node_id, digest),
    CONSTRAINT fk_guild_blob_owner FOREIGN KEY (owner_node_id)
        REFERENCES guild_node (id) ON DELETE CASCADE,
    CONSTRAINT ck_guild_blob_size CHECK (byte_size >= 0)
);

CREATE INDEX ix_guild_blob_expires ON guild_blob (expires_at);

CREATE TABLE guild_nonce (
    nonce           VARCHAR(64)     NOT NULL,
    node_id         VARCHAR(64)     NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_guild_nonce PRIMARY KEY (nonce),
    CONSTRAINT fk_guild_nonce_node FOREIGN KEY (node_id)
        REFERENCES guild_node (id) ON DELETE CASCADE
);

CREATE INDEX ix_guild_nonce_expires ON guild_nonce (expires_at);
