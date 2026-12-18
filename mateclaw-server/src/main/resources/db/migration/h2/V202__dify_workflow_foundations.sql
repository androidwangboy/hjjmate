-- 修改人:祝奔；时间：2026-12-09T01:51:30.341Z；修改原因/内容：第2步建立 Dify 兼容工作流独立表（7 张），H2 方言；代码来源：AI生成
-- V202: Dify compatible workflow channel. Seven tables, fully isolated from mate_workflow*.
-- H2 uses CLOB for large JSON columns; secondary unique indexes are emitted separately.

-- 1. Stable workflow identity + inline draft.
CREATE TABLE IF NOT EXISTS mate_dify_workflow (
    id                    BIGINT       NOT NULL PRIMARY KEY,
    workspace_id          BIGINT       NOT NULL,
    name                  VARCHAR(128) NOT NULL,
    description           VARCHAR(1024),
    mode                  VARCHAR(32)  NOT NULL,
    draft_json            CLOB,
    imported_dsl_version  VARCHAR(16),
    latest_revision_id    BIGINT,
    created_by            BIGINT,
    create_time           TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time           TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted               INT          NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_dify_workflow_workspace_name
    ON mate_dify_workflow (workspace_id, name, deleted);

-- 2. Immutable published revisions; DSL snapshot normalized to 0.6.0 on export.
CREATE TABLE IF NOT EXISTS mate_dify_workflow_revision (
    id                          BIGINT       NOT NULL PRIMARY KEY,
    workflow_id                 BIGINT       NOT NULL,
    revision                    INT          NOT NULL,
    graph_json                  CLOB         NOT NULL,
    features_json               CLOB,
    environment_variables_json  CLOB,
    conversation_variables_json  CLOB,
    dsl_version                 VARCHAR(16)  NOT NULL,
    imported_dsl_version        VARCHAR(16),
    published_by                BIGINT,
    create_time                 TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_dify_workflow_revision
    ON mate_dify_workflow_revision (workflow_id, revision);

-- 3. Run instance. Input/output bodies stay behind URIs in the shared PayloadStore.
CREATE TABLE IF NOT EXISTS mate_dify_workflow_run (
    id              BIGINT       NOT NULL PRIMARY KEY,
    workflow_id     BIGINT       NOT NULL,
    revision_id     BIGINT       NOT NULL,
    workspace_id    BIGINT       NOT NULL,
    conversation_id VARCHAR(64),
    state           VARCHAR(16)  NOT NULL,
    mode            VARCHAR(32),
    input_ref       VARCHAR(256),
    output_ref      VARCHAR(256),
    error_message   VARCHAR(2048),
    started_at      TIMESTAMP,
    completed_at    TIMESTAMP,
    create_time     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted         INT          NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_dify_run_workspace ON mate_dify_workflow_run (workspace_id, id);

-- 4. Per-node execution trace. iteration_index links subgraph rows to their item.
CREATE TABLE IF NOT EXISTS mate_dify_node_execution (
    id              BIGINT       NOT NULL PRIMARY KEY,
    run_id          BIGINT       NOT NULL,
    node_id         VARCHAR(64)  NOT NULL,
    node_type       VARCHAR(64),
    iteration_index INT,
    status          VARCHAR(16)  NOT NULL,
    input_json      CLOB,
    output_json     CLOB,
    error_message   VARCHAR(2048),
    elapsed_ms      BIGINT,
    create_time     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_dify_node_execution_run ON mate_dify_node_execution (run_id, node_id);

-- 5. advanced-chat conversation variables, persisted across runs.
CREATE TABLE IF NOT EXISTS mate_dify_conversation_state (
    id              BIGINT       NOT NULL PRIMARY KEY,
    workspace_id    BIGINT       NOT NULL,
    workflow_id     BIGINT       NOT NULL,
    conversation_id VARCHAR(64)  NOT NULL,
    variable_name   VARCHAR(128) NOT NULL,
    value_json      CLOB,
    create_time     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_dify_conversation_var
    ON mate_dify_conversation_state (workspace_id, workflow_id, conversation_id, variable_name);

-- 6. Dify provider/model -> workspace model mapping, workspace scoped.
CREATE TABLE IF NOT EXISTS mate_dify_model_mapping (
    id             BIGINT       NOT NULL PRIMARY KEY,
    workspace_id   BIGINT       NOT NULL,
    dify_provider  VARCHAR(128) NOT NULL,
    dify_model     VARCHAR(128) NOT NULL,
    provider_id    VARCHAR(128) NOT NULL,
    model_id       BIGINT       NOT NULL,
    priority       INT          NOT NULL DEFAULT 0,
    create_time    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_dify_model_mapping
    ON mate_dify_model_mapping (workspace_id, dify_provider, dify_model);

-- 7. Durable pause/resume state, reserved for the second phase.
CREATE TABLE IF NOT EXISTS mate_dify_pause_state (
    id          BIGINT       NOT NULL PRIMARY KEY,
    run_id      BIGINT       NOT NULL,
    node_id     VARCHAR(64)  NOT NULL,
    state_json  CLOB,
    create_time TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_dify_pause_state ON mate_dify_pause_state (run_id, node_id);
