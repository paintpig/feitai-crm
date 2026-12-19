-- Indexes for employee access joins and organization statistics.
ALTER TABLE hr_employee_assignment
    ADD KEY idx_assignment_employee_scope
        (employee_id, primary_flag, status, deleted),
    ADD KEY idx_assignment_org_scope
        (org_id, primary_flag, status, deleted, employee_id);

-- Inventory lookups by location, FIFO consumption, and material stock.
ALTER TABLE inv_stock
    ADD KEY idx_inv_stock_location (location_id),
    ADD KEY idx_inv_stock_material_wh_received
        (material_id, warehouse_id, received_at);

-- Production report aggregation by work order and process.
ALTER TABLE mo_process_report
    ADD KEY idx_mo_report_work_process (work_order_id, process_name);

-- Equipment list ordering and status summary queries.
ALTER TABLE erp_equipment
    ADD KEY idx_erp_equipment_status_code (status, equipment_code);

ALTER TABLE eq_check_record
    ADD KEY idx_eq_check_month (check_month);

ALTER TABLE eq_check_item
    ADD KEY idx_eq_check_result_date (check_result, check_date);

ALTER TABLE eq_downtime
    ADD KEY idx_eq_downtime_status_started (status, started_at);

ALTER TABLE eq_maintenance
    ADD KEY idx_eq_maintenance_status (status);

-- Sales delivery status is used by pending summaries and return references.
ALTER TABLE sal_delivery
    ADD KEY idx_sal_delivery_status (status);

-- Warehouse summary and check-detail access paths.
ALTER TABLE wh_stock_freeze
    ADD KEY idx_wh_freeze_status (status);

ALTER TABLE wh_check_item
    ADD KEY idx_wh_check_item_line (check_id, line_no);
