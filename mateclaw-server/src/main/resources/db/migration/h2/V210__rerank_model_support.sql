-- V210: Rerank model support — KB-level rerank model binding (H2 方言)
-- 修改人:祝奔；时间：2026-12-29T03:22:59.000Z；修改原因/内容：新增知识库绑定 Rerank 模型的 rerank_model_id 字段迁移（H2 方言）；代码来源：AI生成
ALTER TABLE mate_wiki_knowledge_base ADD COLUMN IF NOT EXISTS rerank_model_id BIGINT DEFAULT NULL;
