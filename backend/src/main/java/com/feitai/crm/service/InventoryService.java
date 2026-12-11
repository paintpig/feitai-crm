package com.feitai.crm.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import com.feitai.crm.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {

    private final JdbcTemplate jdbc;

    public InventoryService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> list() {
        return jdbc.queryForList(
                "SELECT s.id, s.material_id AS materialId, m.material_code AS materialCode, " +
                        "m.material_name AS materialName, m.specification, m.unit_code AS unitCode, " +
                        "s.warehouse_id AS warehouseId, w.warehouse_name AS warehouseName, " +
                        "s.location_id AS locationId, COALESCE(l.location_name, '默认库位') AS locationName, " +
                        "s.batch_no AS batchNo, s.quantity, s.locked_quantity AS lockedQuantity, " +
                        "(s.quantity - s.locked_quantity) AS availableQuantity, s.unit_cost AS unitCost, " +
                        "(s.quantity * s.unit_cost) AS stockAmount, m.safety_stock AS safetyStock, " +
                        "CASE WHEN s.quantity <= m.safety_stock THEN 1 ELSE 0 END AS belowSafety, " +
                        "s.updated_at AS updatedAt " +
                        "FROM inv_stock s JOIN erp_material m ON m.id = s.material_id AND m.deleted = 0 " +
                        "JOIN erp_warehouse w ON w.id = s.warehouse_id AND w.deleted = 0 " +
                        "LEFT JOIN erp_location l ON l.id = s.location_id " +
                        "WHERE s.quantity <> 0 ORDER BY m.material_code, w.warehouse_code, s.batch_no");
    }

    public List<Map<String, Object>> logs() {
        return jdbc.queryForList(
                "SELECT l.id, l.biz_type AS bizType, l.biz_no AS bizNo, l.biz_id AS bizId, " +
                        "l.material_id AS materialId, m.material_code AS materialCode, " +
                        "m.material_name AS materialName, l.warehouse_id AS warehouseId, " +
                        "w.warehouse_name AS warehouseName, l.location_id AS locationId, " +
                        "l.batch_no AS batchNo, l.quantity_change AS quantityChange, " +
                        "l.balance_after AS balanceAfter, l.unit_cost AS unitCost, l.remark, " +
                        "u.username AS operatorName, l.created_at AS createdAt " +
                        "FROM inv_stock_log l JOIN erp_material m ON m.id = l.material_id " +
                        "JOIN erp_warehouse w ON w.id = l.warehouse_id " +
                        "LEFT JOIN sys_user u ON u.id = l.created_by " +
                        "ORDER BY l.id DESC LIMIT 300");
    }

    @Transactional
    public BigDecimal changeStock(
            Long materialId,
            Long warehouseId,
            Long locationId,
            String batchNo,
            BigDecimal delta,
            BigDecimal unitCost,
            String bizType,
            String bizNo,
            Long bizId,
            Long userId,
            String remark) {
        Long safeLocationId = locationId == null ? 0L : locationId;
        String safeBatchNo = batchNo == null ? "" : batchNo.trim();
        BigDecimal safeDelta = delta == null ? BigDecimal.ZERO : delta;
        if (safeDelta.compareTo(BigDecimal.ZERO) == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "库存变动数量不能为 0");
        }

        List<StockRow> rows = jdbc.query(
                "SELECT id, quantity, locked_quantity, unit_cost FROM inv_stock " +
                        "WHERE material_id = ? AND warehouse_id = ? AND location_id = ? AND batch_no = ? " +
                        "FOR UPDATE",
                (rs, rowNum) -> new StockRow(
                        rs.getLong("id"),
                        rs.getBigDecimal("quantity"),
                        rs.getBigDecimal("locked_quantity"),
                        rs.getBigDecimal("unit_cost")),
                materialId,
                warehouseId,
                safeLocationId,
                safeBatchNo);

        BigDecimal oldQuantity = rows.isEmpty() ? BigDecimal.ZERO : rows.get(0).quantity;
        BigDecimal newQuantity = oldQuantity.add(safeDelta);
        if (newQuantity.compareTo(BigDecimal.ZERO) < 0) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "库存不足：物料 ID " + materialId + " 当前余额 " + oldQuantity.stripTrailingZeros().toPlainString());
        }

        BigDecimal oldCost = rows.isEmpty() ? BigDecimal.ZERO : rows.get(0).unitCost;
        BigDecimal newCost = oldCost;
        BigDecimal incomingCost = unitCost == null ? BigDecimal.ZERO : unitCost;
        if (safeDelta.compareTo(BigDecimal.ZERO) > 0 && incomingCost.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal oldValue = oldQuantity.max(BigDecimal.ZERO).multiply(oldCost);
            BigDecimal incomingValue = safeDelta.multiply(incomingCost);
            newCost = oldValue.add(incomingValue).divide(newQuantity, 4, RoundingMode.HALF_UP);
        }

        if (rows.isEmpty()) {
            jdbc.update(
                    "INSERT INTO inv_stock " +
                            "(material_id, warehouse_id, location_id, batch_no, quantity, locked_quantity, unit_cost) " +
                            "VALUES (?, ?, ?, ?, ?, 0, ?)",
                    materialId,
                    warehouseId,
                    safeLocationId,
                    safeBatchNo,
                    newQuantity,
                    newCost);
        } else {
            StockRow row = rows.get(0);
            if (newQuantity.compareTo(row.lockedQuantity) < 0) {
                throw new ApiException(HttpStatus.CONFLICT, "可用库存不足，存在已锁定库存");
            }
            jdbc.update(
                    "UPDATE inv_stock SET quantity = ?, unit_cost = ? WHERE id = ?",
                    newQuantity,
                    newCost,
                    row.id);
        }

        jdbc.update(
                "INSERT INTO inv_stock_log " +
                        "(biz_type, biz_no, biz_id, material_id, warehouse_id, location_id, batch_no, " +
                        "quantity_change, balance_after, unit_cost, remark, created_by) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                bizType,
                bizNo,
                bizId,
                materialId,
                warehouseId,
                safeLocationId,
                safeBatchNo,
                safeDelta,
                newQuantity,
                safeDelta.compareTo(BigDecimal.ZERO) > 0 && incomingCost.compareTo(BigDecimal.ZERO) > 0
                        ? incomingCost
                        : oldCost,
                remark,
                userId == null ? 0L : userId);
        return newQuantity;
    }

    public List<Map<String, Object>> materialStock(Long materialId) {
        if (materialId == null) {
            return Collections.emptyList();
        }
        return jdbc.queryForList(
                "SELECT s.warehouse_id AS warehouseId, w.warehouse_name AS warehouseName, " +
                        "s.quantity, s.location_id AS locationId, s.batch_no AS batchNo " +
                        "FROM inv_stock s JOIN erp_warehouse w ON w.id = s.warehouse_id " +
                        "WHERE s.material_id = ? AND s.quantity > 0",
                materialId);
    }

    private static class StockRow {
        private final long id;
        private final BigDecimal quantity;
        private final BigDecimal lockedQuantity;
        private final BigDecimal unitCost;

        private StockRow(
                long id,
                BigDecimal quantity,
                BigDecimal lockedQuantity,
                BigDecimal unitCost) {
            this.id = id;
            this.quantity = quantity;
            this.lockedQuantity = lockedQuantity;
            this.unitCost = unitCost;
        }
    }
}
