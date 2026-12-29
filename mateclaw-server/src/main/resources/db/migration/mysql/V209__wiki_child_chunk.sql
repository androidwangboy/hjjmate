-- V209: 父子分段（参照 dify 两表法）——子块表
-- 修改人:祝奔；时间：2026-12-28T03:23:36.751Z；修改原因/内容：新增子块表 mate_wiki_child_chunk，父块沿用 mate_wiki_chunk，实现「子块检索、父块上下文」；代码来源：AI生成
CREATE TABLE IF NOT EXISTS mate_wiki_child_chunk (
    id                    BIGINT        NOT NULL PRIMARY KEY,
    kb_id                 BIGINT        NOT NULL,
    raw_id                BIGINT        NOT NULL,
    parent_chunk_id       BIGINT        NOT NULL,
    ordinal               INT           NOT NULL,
    content               MEDIUMTEXT    NOT NULL,
    char_count            INT           NOT NULL,
    start_offset          INT           NOT NULL,
    end_offset            INT           NOT NULL,
    content_hash          VARCHAR(64)   NOT NULL,
    embedding             BLOB          DEFAULT NULL,
    embedding_model       VARCHAR(64)   DEFAULT NULL,
    embedding_text_version VARCHAR(32)  DEFAULT NULL,
    page_number           INT           DEFAULT NULL,
    token_count           INT           DEFAULT NULL,
    header_breadcrumb     VARCHAR(1024) DEFAULT NULL,
    source_section        VARCHAR(512)  DEFAULT NULL,
    create_time           DATETIME      NOT NULL,
    update_time           DATETIME      NOT NULL,
    deleted               INT           NOT NULL DEFAULT 0
);

-- MySQL lacks `CREATE INDEX IF NOT EXISTS`; use INFORMATION_SCHEMA.STATISTICS guard instead.
SET @c := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mate_wiki_child_chunk' AND INDEX_NAME = 'idx_wiki_child_chunk_kb');
SET @s := IF(@c = 0, 'CREATE INDEX idx_wiki_child_chunk_kb ON mate_wiki_child_chunk(kb_id)', 'SELECT 1');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @c := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mate_wiki_child_chunk' AND INDEX_NAME = 'idx_wiki_child_chunk_raw');
SET @s := IF(@c = 0, 'CREATE INDEX idx_wiki_child_chunk_raw ON mate_wiki_child_chunk(raw_id)', 'SELECT 1');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @c := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mate_wiki_child_chunk' AND INDEX_NAME = 'idx_wiki_child_chunk_parent');
SET @s := IF(@c = 0, 'CREATE INDEX idx_wiki_child_chunk_parent ON mate_wiki_child_chunk(parent_chunk_id)', 'SELECT 1');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @c := (SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mate_wiki_child_chunk' AND INDEX_NAME = 'idx_wiki_child_chunk_hash');
SET @s := IF(@c = 0, 'CREATE INDEX idx_wiki_child_chunk_hash ON mate_wiki_child_chunk(content_hash)', 'SELECT 1');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;
