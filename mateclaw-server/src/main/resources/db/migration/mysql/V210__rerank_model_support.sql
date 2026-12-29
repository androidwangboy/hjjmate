-- V210: Rerank model support — KB-level rerank model binding
-- 修改人:祝奔；时间：2026-12-29T03:22:59.000Z；修改原因/内容：新增知识库绑定 Rerank 模型的 rerank_model_id 字段迁移（MySQL 方言）；代码来源：AI生成
SET @c := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mate_wiki_knowledge_base' AND COLUMN_NAME = 'rerank_model_id');
SET @s := IF(@c = 0, 'ALTER TABLE mate_wiki_knowledge_base ADD COLUMN rerank_model_id BIGINT DEFAULT NULL', 'SELECT 1');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;
