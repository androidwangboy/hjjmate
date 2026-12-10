-- 修改人:祝奔；时间：2026-12-09T01:51:30.341Z；修改原因/内容：第2步建立 Dify 兼容工作流独立表（7 张），Kingbase/PostgreSQL 方言；代码来源：AI生成
-- V202: Dify compatible workflow channel. Seven tables, fully isolated from mate_workflow*.
-- This script is also reused by the postgres profile (same SQL dialect).

CREATE TABLE IF NOT EXISTS mate_dify_workflow (
    id                    BIGINT       NOT NULL PRIMARY KEY,
    workspace_id          BIGINT       NOT NULL,
    name                  VARCHAR(128) NOT NULL,
    description           VARCHAR(1024),
    mode                  VARCHAR(32)  NOT NULL,
    draft_json            TEXT,
    imported_dsl_version  VARCHAR(16),
    latest_revision_id    BIGINT,
    created_by            BIGINT,
    create_time           TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time           TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted               INT          NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_dify_workflow_workspace_name
    ON mate_dify_workflow (workspace_id, name, deleted);

CREATE TABLE IF NOT EXISTS mate_dify_workflow_revision (
    id                          BIGINT       NOT NULL PRIMARY KEY,
    workflow_id                 BIGINT       NOT NULL,
    revision                    INT          NOT NULL,
    graph_json                  TEXT         NOT NULL,
    features_json               TEXT,
    environment_variables_json  TEXT,
    conversation_variables_json  TEXT,
    dsl_version                 VARCHAR(16)  NOT NULL,
    imported_dsl_version        VARCHAR(16),
    published_by                BIGINT,
    create_time                 TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_dify_workflow_revision
    ON mate_dify_workflow_revision (workflow_id, revision);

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
    started_at      TIMESTAMP(3),
    completed_at    TIMESTAMP(3),
    create_time     TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted         INT          NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_dify_run_workspace ON mate_dify_workflow_run (workspace_id, id);

CREATE TABLE IF NOT EXISTS mate_dify_node_execution (
    id              BIGINT       NOT NULL PRIMARY KEY,
    run_id          BIGINT       NOT NULL,
    node_id         VARCHAR(64)  NOT NULL,
    node_type       VARCHAR(64),
    iteration_index INT,
    status          VARCHAR(16)  NOT NULL,
    input_json      TEXT,
    output_json     TEXT,
    error_message   VARCHAR(2048),
    elapsed_ms      BIGINT,
    create_time     TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_dify_node_execution_run ON mate_dify_node_execution (run_id, node_id);

CREATE TABLE IF NOT EXISTS mate_dify_conversation_state (
    id              BIGINT       NOT NULL PRIMARY KEY,
    workspace_id    BIGINT       NOT NULL,
    workflow_id     BIGINT       NOT NULL,
    conversation_id VARCHAR(64)  NOT NULL,
    variable_name   VARCHAR(128) NOT NULL,
    value_json      TEXT,
    create_time     TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time     TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_dify_conversation_var
    ON mate_dify_conversation_state (workspace_id, workflow_id, conversation_id, variable_name);

CREATE TABLE IF NOT EXISTS mate_dify_model_mapping (
    id             BIGINT       NOT NULL PRIMARY KEY,
    workspace_id   BIGINT       NOT NULL,
    dify_provider  VARCHAR(128) NOT NULL,
    dify_model     VARCHAR(128) NOT NULL,
    provider_id    VARCHAR(128) NOT NULL,
    model_id       BIGINT       NOT NULL,
    priority       INT          NOT NULL DEFAULT 0,
    create_time    TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time    TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_dify_model_mapping
    ON mate_dify_model_mapping (workspace_id, dify_provider, dify_model);

CREATE TABLE IF NOT EXISTS mate_dify_pause_state (
    id          BIGINT       NOT NULL PRIMARY KEY,
    run_id      BIGINT       NOT NULL,
    node_id     VARCHAR(64)  NOT NULL,
    state_json  TEXT,
    create_time TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_dify_pause_state ON mate_dify_pause_state (run_id, node_id);
