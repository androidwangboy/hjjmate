-- 修改人:祝奔；时间：2026-12-09T06:10:54.243Z；修改原因/内容：为 Dify 工作流增加最后修改人审计列，支持列表卡片展示；代码来源：AI生成
-- V203: audit column for the Dify workflow card list. Also reused by the postgres profile.

ALTER TABLE mate_dify_workflow ADD COLUMN IF NOT EXISTS updated_by VARCHAR(64);
