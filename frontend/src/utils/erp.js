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
