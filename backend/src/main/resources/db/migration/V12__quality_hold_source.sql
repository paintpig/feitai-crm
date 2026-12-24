ALTER TABLE wh_stock_freeze
    ADD COLUMN source_line_id BIGINT UNSIGNED NULL AFTER source_no,
    ADD KEY idx_wh_freeze_quality_source
        (freeze_type, source_no, source_line_id, status);
