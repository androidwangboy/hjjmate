-- 修改人:祝奔；时间：2026-12-25T01:45:09.264Z；修改原因/内容：新增专家与 Dify 工作流单选绑定关系表，唯一索引强制一专家一工作流；代码来源：AI生成
-- V208: agent -> single Dify workflow binding (Kingbase/PostgreSQL dialect).

CREATE TABLE IF NOT EXISTS mate_agent_dify_workflow (
    id           BIGINT    NOT NULL PRIMARY KEY,
    agent_id     BIGINT    NOT NULL,
    workflow_id  BIGINT    NOT NULL,
    create_time  TIMESTAMP NOT NULL,
    update_time  TIMESTAMP NOT NULL,
    deleted      INT       NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_agent_dify_workflow_agent ON mate_agent_dify_workflow(agent_id, deleted);
