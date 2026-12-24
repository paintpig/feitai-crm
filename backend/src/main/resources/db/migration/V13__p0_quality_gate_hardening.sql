ALTER TABLE qc_fqc_main
    ADD COLUMN source_item_id BIGINT UNSIGNED NULL
        COMMENT '生产完工记录ID' AFTER work_order_id,
    ADD COLUMN material_batch VARCHAR(64) NULL
        COMMENT '本次完工成品批次' AFTER work_main_no,
    ADD KEY idx_fqc_source (work_order_id, source_item_id);

UPDATE wh_stock_freeze f
JOIN mo_work_order w ON w.work_order_no = f.source_no
JOIN mo_finish mf ON mf.work_order_id = w.id
SET f.source_line_id = mf.id
WHERE f.freeze_type = 'QC_FQC'
  AND f.source_line_id IS NULL
  AND (
      SELECT COUNT(*)
      FROM mo_finish all_finish
      WHERE all_finish.work_order_id = w.id
  ) = 1;
