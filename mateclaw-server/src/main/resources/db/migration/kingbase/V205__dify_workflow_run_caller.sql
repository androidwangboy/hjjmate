-- 修改人:祝奔；时间：2026-12-14T08:28:58.210Z；修改原因/内容：Dify 工作流运行记录增加调用人字段与按工作流查询索引；代码来源：AI生成
-- V205: record caller on Dify workflow runs (Kingbase dialect).

ALTER TABLE mate_dify_workflow_run ADD COLUMN IF NOT EXISTS created_by VARCHAR(64);
CREATE INDEX IF NOT EXISTS idx_dify_run_workflow ON mate_dify_workflow_run (workspace_id, workflow_id, id);
