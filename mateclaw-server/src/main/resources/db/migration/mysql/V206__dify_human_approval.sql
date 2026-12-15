-- 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：Dify 人工审批节点扩展暂停表：唯一凭证、审批人、决策、产物引用、暂停与恢复时间、工作区隔离；代码来源：AI生成
-- 修改人:祝奔；时间：2026-12-15T03:40:00.000Z；修改原因/内容：comment 在部分数据库为保留字，统一重命名为 approval_comment；代码来源：AI生成
-- V206: extend Dify pause state for durable human approval (MySQL dialect).

ALTER TABLE mate_dify_pause_state
    ADD COLUMN workflow_id BIGINT,
    ADD COLUMN workspace_id BIGINT,
    ADD COLUMN pause_token VARCHAR(64),
    ADD COLUMN approver VARCHAR(64),
    ADD COLUMN status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    ADD COLUMN decision VARCHAR(16),
    ADD COLUMN decided_by VARCHAR(64),
    ADD COLUMN approval_comment VARCHAR(1000),
    ADD COLUMN product_ref VARCHAR(255),
    ADD COLUMN engine_state_ref VARCHAR(255),
    ADD COLUMN paused_at DATETIME(3),
    ADD COLUMN resumed_at DATETIME(3),
    ADD COLUMN resume_deadline DATETIME(3);

ALTER TABLE mate_dify_pause_state ADD COLUMN node_title VARCHAR(255);

-- 保留 build 自带的 (run_id, node_id) 唯一键，额外为凭证与运行态建立索引。
CREATE UNIQUE INDEX uk_dify_pause_token ON mate_dify_pause_state (pause_token);
CREATE INDEX idx_dify_pause_inbox ON mate_dify_pause_state (workspace_id, status, paused_at);
CREATE INDEX idx_dify_pause_run ON mate_dify_pause_state (run_id, node_id);

ALTER TABLE mate_dify_workflow_run ADD COLUMN pause_ref BIGINT;
