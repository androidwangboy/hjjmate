-- 修改人:祝奔；时间：2026-12-09T01:51:30.341Z；修改原因/内容：第2步建立 Dify 兼容工作流独立表（7 张），MySQL 方言；代码来源：AI生成
-- V202: Dify compatible workflow channel. Seven tables, fully isolated from mate_workflow*.
-- MySQL uses MEDIUMTEXT for large JSON columns and inline UNIQUE KEY declarations.

CREATE TABLE IF NOT EXISTS mate_dify_workflow (
    id                    BIGINT       NOT NULL PRIMARY KEY,
    workspace_id          BIGINT       NOT NULL,
    name                  VARCHAR(128) NOT NULL,
    description           VARCHAR(1024),
    mode                  VARCHAR(32)  NOT NULL,
    draft_json            MEDIUMTEXT,
    imported_dsl_version  VARCHAR(16),
    latest_revision_id    BIGINT,
    created_by            BIGINT,
    create_time           DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    update_time           DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    deleted               INT          NOT NULL DEFAULT 0,
    UNIQUE KEY uk_dify_workflow_workspace_name (workspace_id, name, deleted)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Dify compatible workflow definition with inline draft.';

CREATE TABLE IF NOT EXISTS mate_dify_workflow_revision (
    id                          BIGINT       NOT NULL PRIMARY KEY,
    workflow_id                 BIGINT       NOT NULL,
    revision                    INT          NOT NULL,
    graph_json                  MEDIUMTEXT   NOT NULL,
    features_json               MEDIUMTEXT,
    environment_variables_json  MEDIUMTEXT,
    conversation_variables_json  MEDIUMTEXT,
    dsl_version                 VARCHAR(16)  NOT NULL,
    imported_dsl_version        VARCHAR(16),
    published_by                BIGINT,
    create_time                 DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    UNIQUE KEY uk_dify_workflow_revision (workflow_id, revision)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Immutable published Dify workflow revisions.';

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
    started_at      DATETIME(3),
    completed_at    DATETIME(3),
    create_time     DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    deleted         INT          NOT NULL DEFAULT 0,
    KEY idx_dify_run_workspace (workspace_id, id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Dify workflow run instance.';

CREATE TABLE IF NOT EXISTS mate_dify_node_execution (
    id              BIGINT       NOT NULL PRIMARY KEY,
    run_id          BIGINT       NOT NULL,
    node_id         VARCHAR(64)  NOT NULL,
    node_type       VARCHAR(64),
    iteration_index INT,
    status          VARCHAR(16)  NOT NULL,
    input_json      MEDIUMTEXT,
    output_json     MEDIUMTEXT,
    error_message   VARCHAR(2048),
    elapsed_ms      BIGINT,
    create_time     DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    KEY idx_dify_node_execution_run (run_id, node_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Per-node execution trace for Dify workflow runs.';

CREATE TABLE IF NOT EXISTS mate_dify_conversation_state (
    id              BIGINT       NOT NULL PRIMARY KEY,
    workspace_id    BIGINT       NOT NULL,
    workflow_id     BIGINT       NOT NULL,
    conversation_id VARCHAR(64)  NOT NULL,
    variable_name   VARCHAR(128) NOT NULL,
    value_json      MEDIUMTEXT,
    create_time     DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    update_time     DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    UNIQUE KEY uk_dify_conversation_var (workspace_id, workflow_id, conversation_id, variable_name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci
  COMMENT = 'advanced-chat conversation variables persisted across runs.';

CREATE TABLE IF NOT EXISTS mate_dify_model_mapping (
    id             BIGINT       NOT NULL PRIMARY KEY,
    workspace_id   BIGINT       NOT NULL,
    dify_provider  VARCHAR(128) NOT NULL,
    dify_model     VARCHAR(128) NOT NULL,
    provider_id    VARCHAR(128) NOT NULL,
    model_id       BIGINT       NOT NULL,
    priority       INT          NOT NULL DEFAULT 0,
    create_time    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    update_time    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    UNIQUE KEY uk_dify_model_mapping (workspace_id, dify_provider, dify_model)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Dify provider/model to workspace model mapping.';

CREATE TABLE IF NOT EXISTS mate_dify_pause_state (
    id          BIGINT       NOT NULL PRIMARY KEY,
    run_id      BIGINT       NOT NULL,
    node_id     VARCHAR(64)  NOT NULL,
    state_json  MEDIUMTEXT,
    create_time DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    update_time DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    UNIQUE KEY uk_dify_pause_state (run_id, node_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Durable pause/resume state for Dify workflow runs.';
