-- V209: 父子分段（参照 dify 两表法）——子块表（Kingbase / PostgreSQL 方言）
-- 修改人:祝奔；时间：2026-12-28T03:23:36.751Z；修改原因/内容：新增 Kingbase/PostgreSQL 方言子块表迁移，父块沿用 mate_wiki_chunk；代码来源：AI生成
CREATE TABLE IF NOT EXISTS mate_wiki_child_chunk (
    id                     BIGINT         NOT NULL PRIMARY KEY,
    kb_id                  BIGINT         NOT NULL,
    raw_id                 BIGINT         NOT NULL,
    parent_chunk_id        BIGINT         NOT NULL,
    ordinal                INT            NOT NULL,
    content                TEXT           NOT NULL,
    char_count             INT            NOT NULL,
    start_offset           INT            NOT NULL,
    end_offset             INT            NOT NULL,
    content_hash           VARCHAR(64)    NOT NULL,
    embedding              BYTEA          DEFAULT NULL,
    embedding_model        VARCHAR(64)    DEFAULT NULL,
    embedding_text_version VARCHAR(32)    DEFAULT NULL,
    page_number            INT            DEFAULT NULL,
    token_count            INT            DEFAULT NULL,
    header_breadcrumb      VARCHAR(1024)  DEFAULT NULL,
    source_section         VARCHAR(512)   DEFAULT NULL,
    create_time            TIMESTAMP(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time            TIMESTAMP(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted                INT            NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_wiki_child_chunk_kb ON mate_wiki_child_chunk(kb_id);
CREATE INDEX IF NOT EXISTS idx_wiki_child_chunk_raw ON mate_wiki_child_chunk(raw_id);
CREATE INDEX IF NOT EXISTS idx_wiki_child_chunk_parent ON mate_wiki_child_chunk(parent_chunk_id);
CREATE INDEX IF NOT EXISTS idx_wiki_child_chunk_hash ON mate_wiki_child_chunk(content_hash);
