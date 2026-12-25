-- 修改人:祝奔；时间：2026-12-25T01:45:09.264Z；修改原因/内容：新增专家与 Dify 工作流单选绑定关系表，唯一索引强制一专家一工作流；代码来源：AI生成
-- V208: agent -> single Dify workflow binding (MySQL dialect).

CREATE TABLE IF NOT EXISTS mate_agent_dify_workflow (
    id           BIGINT    NOT NULL PRIMARY KEY,
    agent_id     BIGINT    NOT NULL,
    workflow_id  BIGINT    NOT NULL,
    create_time  DATETIME  NOT NULL,
    update_time  DATETIME  NOT NULL,
    deleted      INT       NOT NULL DEFAULT 0,
    UNIQUE KEY uk_agent_dify_workflow_agent (agent_id, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
