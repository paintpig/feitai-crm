export function listFrom(value, key) {
  if (Array.isArray(value)) return value
  if (Array.isArray(value?.[key])) return value[key]
  if (Array.isArray(value?.records)) return value.records
  if (Array.isArray(value?.items)) return value.items
  return []
}

export function pageFrom(value, key) {
  return {
    items: listFrom(value, key),
    total: Number(value?.total ?? listFrom(value, key).length),
    page: Number(value?.page ?? 1),
    pageSize: Number(value?.pageSize ?? 20),
  }
}

export function money(value) {
  const number = Number(value || 0)
  return number.toLocaleString('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  })
}

export function quantity(value) {
  return Number(value || 0).toLocaleString('zh-CN', { maximumFractionDigits: 3 })
}

export function formatDateTime(value) {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return String(value)
  return new Intl.DateTimeFormat('zh-CN', {
    timeZone: 'Asia/Shanghai',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: false,
  })
    .format(date)
    .replace(/\//g, '-')
}

export function passRateText(passRate, concludedCount) {
  if (!Number(concludedCount || 0)) return '—'
  return `${Number(passRate || 0).toFixed(2)}%`
}

const inventoryActionLabels = {
  OPENING: '系统期初',
  SPARE_OPENING: '备件期初',
  PURCHASE_IN: '采购入库',
  MO_ISSUE: '生产领料',
  MO_FINISH: '生产完工',
  SALES_OUT: '销售出库',
  SALES_RETURN: '销售退货',
  OTHER_IN: '其他入库',
  OTHER_OUT: '其他出库',
  REWORK_IN: '返工入库',
  SCRAP_OUT: '报废出库',
  SAMPLE_OUT: '样品出库',
  TRANSFER_OUT: '调拨出库',
  TRANSFER_IN: '调拨入库',
  TRANSFER_REVERSE_OUT: '调拨冲销出库',
  TRANSFER_REVERSE_IN: '调拨冲销入库',
  CHECK_SURPLUS: '盘盈',
  CHECK_SHORTAGE: '盘亏',
  ADJUSTMENT_IN: '库存调增',
  ADJUSTMENT_OUT: '库存调减',
  FREEZE: '库存冻结',
  UNFREEZE: '库存解冻',
  QC_QUARANTINE: '质检隔离',
  QC_RELEASE: '质检放行',
  QUALITY_RELEASE: '隔离放行',
  QUALITY_REWORK: '隔离返工',
  QUALITY_SCRAP: '隔离报废',
}

export function inventoryActionLabel(row) {
  const code = row?.bizType || row?.changeType
  return row?.bizTypeName || inventoryActionLabels[code] || '库存变动'
}

export const statusMeta = {
  DRAFT: ['草稿', 'info'],
  SUBMITTED: ['已提交', 'warning'],
  APPROVED: ['已审批', 'primary'],
  RELEASED: ['已下达', 'primary'],
  IN_PROGRESS: ['生产中', 'warning'],
  COMPLETED: ['已完工', 'success'],
  POSTED: ['已过账', 'success'],
  ACTIVE: ['有效', 'warning'],
  FROZEN: ['已冻结', 'warning'],
  PARTIAL_RELEASED: ['部分解冻', 'warning'],
  REVERSED: ['已冲销', 'danger'],
  CLOSED: ['已关闭', 'info'],
  CANCELLED: ['已取消', 'danger'],
}

export function displayStatus(status) {
  return statusMeta[status] || [status || '—', 'info']
}

export function materialName(item) {
  return item.materialName || item.name || item.productName || item.materialCode || '—'
}

export function rowNumber(row) {
  return (
    row.bizNo ||
    row.reqNo ||
    row.orderNo ||
    row.receiptNo ||
    row.workOrderNo ||
    row.deliveryNo ||
    row.returnNo ||
    row.ioNo ||
    row.otherIoNo ||
    row.transferNo ||
    row.checkNo ||
    row.freezeNo ||
    row.documentNo ||
    row.bomCode ||
    row.code ||
    '—'
  )
}
