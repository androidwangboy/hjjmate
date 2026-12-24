-- 修改人:祝奔；时间：2026-12-24T09:51:33.311Z；修改原因/内容：Dify 工作流新增图标字段，支持编辑卡片图标；代码来源：AI生成
-- V207: workflow icon for Dify workflows (Kingbase/PostgreSQL dialect).

ALTER TABLE mate_dify_workflow ADD COLUMN IF NOT EXISTS icon VARCHAR(512) NULL;
