-- 修改人:祝奔；时间：2026-12-14T03:24:20.184Z；修改原因/内容：Dify 工作流发布与草稿隔离：新增状态/脏标记/发布时间与运行类型，调试运行不再强制绑定发布修订；代码来源：AI生成
-- V204: draft/published isolation for Dify workflows (Kingbase/PostgreSQL dialect).

ALTER TABLE mate_dify_workflow ADD COLUMN IF NOT EXISTS status VARCHAR(16) DEFAULT 'DRAFT';
ALTER TABLE mate_dify_workflow ADD COLUMN IF NOT EXISTS dirty INT DEFAULT 0;
ALTER TABLE mate_dify_workflow ADD COLUMN IF NOT EXISTS publish_time TIMESTAMP(3) NULL;

ALTER TABLE mate_dify_workflow_run ADD COLUMN IF NOT EXISTS run_type VARCHAR(16) DEFAULT 'PUBLISHED';
ALTER TABLE mate_dify_workflow_run ALTER COLUMN revision_id DROP NOT NULL;
ALTER TABLE mate_dify_workflow_revision ADD COLUMN IF NOT EXISTS published_note VARCHAR(512);

-- 已有 latest_revision_id 的工作流视为已发布；历史 run 实际都跑草稿，统一标记为 DEBUG。
UPDATE mate_dify_workflow
SET status = 'PUBLISHED',
    dirty = 0,
    publish_time = (SELECT r.create_time FROM mate_dify_workflow_revision r
                    WHERE r.id = mate_dify_workflow.latest_revision_id)
WHERE latest_revision_id IS NOT NULL;

UPDATE mate_dify_workflow SET dirty = 1
WHERE latest_revision_id IS NULL AND draft_json IS NOT NULL;

UPDATE mate_dify_workflow_run SET run_type = 'DEBUG';
