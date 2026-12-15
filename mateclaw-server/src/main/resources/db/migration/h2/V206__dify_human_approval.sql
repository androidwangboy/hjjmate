-- 修改人:祝奔；时间：2026-12-15T03:10:25.075Z；修改原因/内容：Dify 人工审批节点扩展暂停表：唯一凭证、审批人、决策、产物引用、暂停与恢复时间、工作区隔离；代码来源：AI生成
-- 修改人:祝奔；时间：2026-12-15T03:40:00.000Z；修改原因/内容：H2 不支持单条 ALTER TABLE 逗号追加多列，改为逐列追加，并把保留字 comment 重命名为 approval_comment；代码来源：AI生成
-- V206: extend Dify pause state for durable human approval (H2 dialect).

ALTER TABLE mate_dify_pause_state ADD COLUMN IF NOT EXISTS workflow_id BIGINT;
ALTER TABLE mate_dify_pause_state ADD COLUMN IF NOT EXISTS workspace_id BIGINT;
ALTER TABLE mate_dify_pause_state ADD COLUMN IF NOT EXISTS pause_token VARCHAR(64);
ALTER TABLE mate_dify_pause_state ADD COLUMN IF NOT EXISTS approver VARCHAR(64);
ALTER TABLE mate_dify_pause_state ADD COLUMN IF NOT EXISTS status VARCHAR(16) DEFAULT 'PENDING';
ALTER TABLE mate_dify_pause_state ADD COLUMN IF NOT EXISTS decision VARCHAR(16);
ALTER TABLE mate_dify_pause_state ADD COLUMN IF NOT EXISTS decided_by VARCHAR(64);
ALTER TABLE mate_dify_pause_state ADD COLUMN IF NOT EXISTS approval_comment VARCHAR(1000);
ALTER TABLE mate_dify_pause_state ADD COLUMN IF NOT EXISTS product_ref VARCHAR(255);
ALTER TABLE mate_dify_pause_state ADD COLUMN IF NOT EXISTS engine_state_ref VARCHAR(255);
ALTER TABLE mate_dify_pause_state ADD COLUMN IF NOT EXISTS paused_at TIMESTAMP(3);
ALTER TABLE mate_dify_pause_state ADD COLUMN IF NOT EXISTS resumed_at TIMESTAMP(3);
ALTER TABLE mate_dify_pause_state ADD COLUMN IF NOT EXISTS resume_deadline TIMESTAMP(3);
ALTER TABLE mate_dify_pause_state ADD COLUMN IF NOT EXISTS node_title VARCHAR(255);

CREATE UNIQUE INDEX IF NOT EXISTS uk_dify_pause_token ON mate_dify_pause_state (pause_token);
CREATE INDEX IF NOT EXISTS idx_dify_pause_inbox ON mate_dify_pause_state (workspace_id, status, paused_at);
CREATE INDEX IF NOT EXISTS idx_dify_pause_run ON mate_dify_pause_state (run_id, node_id);

ALTER TABLE mate_dify_workflow_run ADD COLUMN IF NOT EXISTS pause_ref BIGINT;
