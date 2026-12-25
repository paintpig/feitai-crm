<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'
import { can } from '../auth'
import TablePagination from '../components/TablePagination.vue'
import {
  displayStatus,
  listFrom,
  materialName,
  money,
  pageFrom,
  quantity,
  rowNumber,
} from '../utils/erp'

const loading = ref(false)
const saving = ref(false)
const activeTab = ref('other-io')

const summary = ref({})
const materials = ref([])
const warehouses = ref([])
const locations = ref([])
const locationKeyword = ref('')
const balanceOptions = ref([])
const balanceOptionsLoading = ref(false)

const balancePage = reactive(defaultPageState())
const otherPage = reactive(defaultPageState())
const transferPage = reactive(defaultPageState())
const checkPage = reactive(defaultPageState())
const freezePage = reactive(defaultPageState())
const adjustmentPage = reactive(defaultPageState())

const otherVisible = ref(false)
const transferVisible = ref(false)
const checkCreateVisible = ref(false)
const checkInputVisible = ref(false)
const freezeVisible = ref(false)
const unfreezeVisible = ref(false)
const dispositionVisible = ref(false)
const adjustVisible = ref(false)
const locationVisible = ref(false)
const editingLocationId = ref(null)

const checkDetail = ref(null)
const unfreezeRecord = ref(null)
const dispositionRecord = ref(null)
const selectedFreezeOption = ref(null)

const otherForm = reactive(defaultOtherForm())
const transferForm = reactive(defaultTransferForm())
const checkForm = reactive(defaultCheckForm())
const freezeForm = reactive(defaultFreezeForm())
const unfreezeForm = reactive({ quantity: 1, remark: '' })
const dispositionForm = reactive({ action: 'RELEASE', remark: '' })
const adjustForm = reactive(defaultAdjustForm())
const locationForm = reactive(defaultLocationForm())

const ioTypes = [
  { value: 'REWORK_IN', label: '返工入库', direction: '入' },
  { value: 'SCRAP_OUT', label: '报废出库', direction: '出' },
  { value: 'SAMPLE_OUT', label: '样品出库', direction: '出' },
  { value: 'OTHER_IN', label: '其他入库', direction: '入' },
  { value: 'OTHER_OUT', label: '其他出库', direction: '出' },
]

const freezeTypes = [
  { value: 'MANUAL_QUALITY', label: '人工质量锁定' },
  { value: 'WORK_ORDER', label: '工单预留' },
  { value: 'OTHER', label: '其他冻结' },
]

const activeDocumentCount = computed(
  () =>
    Number(summary.value.draftOtherIoCount || 0) +
      Number(summary.value.draftTransferCount || 0) +
      Number(summary.value.pendingCheckCount || 0) +
      Number(summary.value.activeFreezeCount || 0) +
      Number(summary.value.draftAdjustmentCount || 0) || 0,
)

const selectedFreezeStock = computed(
  () =>
    balanceOptions.value.find((row) => Number(row.id) === Number(freezeForm.stockId)) ||
    selectedFreezeOption.value,
)

const filteredLocations = computed(() =>
  filterRows(locations.value, ['warehouseName', 'locationCode', 'locationName', 'status']),
)

const tabPages = {
  'other-io': otherPage,
  transfers: transferPage,
  checks: checkPage,
  freezes: freezePage,
  adjustments: adjustmentPage,
  locations: null,
}

const activePageState = computed(() => tabPages[activeTab.value] || null)
const activeKeyword = computed({
  get: () => activePageState.value?.keyword ?? locationKeyword.value,
  set: (value) => {
    if (activePageState.value) {
      activePageState.value.keyword = value
    } else {
      locationKeyword.value = value
    }
  },
})

function today() {
  return new Date().toISOString().slice(0, 10)
}

function defaultOtherLine(warehouseId = null) {
  return {
    materialId: null,
    locationId: null,
    batchNo: '',
    quantity: 1,
    unitCost: 0,
    remark: '',
    warehouseId,
  }
}

function defaultOtherForm() {
  return {
    ioType: 'OTHER_IN',
    businessDate: today(),
    warehouseId: null,
    sourceNo: '',
    remark: '',
    items: [defaultOtherLine()],
  }
}

function defaultTransferLine() {
  return {
    materialId: null,
    fromLocationId: null,
    toLocationId: null,
    batchNo: '',
    quantity: 1,
    remark: '',
  }
}

function defaultTransferForm() {
  return {
    transferDate: today(),
    fromWarehouseId: null,
    toWarehouseId: null,
    remark: '',
    items: [defaultTransferLine()],
  }
}

function defaultCheckForm() {
  return {
    checkDate: today(),
    warehouseId: null,
    locationId: null,
    remark: '',
  }
}

function defaultFreezeForm() {
  return {
    stockId: null,
    quantity: 1,
    freezeType: 'QUALITY',
    sourceNo: '',
    remark: '',
  }
}

function defaultAdjustLine() {
  return {
    materialId: null,
    warehouseId: null,
    locationId: null,
    batchNo: '',
    quantity: 0,
    unitCost: 0,
    remark: '',
  }
}

function defaultAdjustForm() {
  return {
    adjustDate: today(),
    remark: '',
    items: [defaultAdjustLine()],
  }
}

function defaultLocationForm() {
  return {
    warehouseId: null,
    locationCode: '',
    locationName: '',
    zoneCode: '',
    aisleNo: '',
    rackNo: '',
    levelNo: '',
    binNo: '',
    controlLevel: 'NORMAL',
    hazardousFlag: false,
    isolationFlag: false,
    lockRequiredFlag: false,
    temperatureMin: null,
    temperatureMax: null,
    humidityMin: null,
    humidityMax: null,
    capacityQuantity: null,
    inventoryCycle: '',
    status: 1,
  }
}

function defaultPageState() {
  return {
    items: [],
    total: 0,
    page: 1,
    pageSize: 20,
    keyword: '',
  }
}

function filterRows(rows, keys, keyword = locationKeyword.value) {
  const needle = keyword.trim().toLowerCase()
  if (!needle) return rows
  return rows.filter((row) =>
    keys.some((key) => String(row[key] ?? '').toLowerCase().includes(needle)),
  )
}

function pageQuery(state) {
  const params = new URLSearchParams({
    page: String(state.page),
    pageSize: String(state.pageSize),
  })
  if (state.keyword.trim()) params.set('keyword', state.keyword.trim())
  return params.toString()
}

async function loadMaster() {
  const master = await api.get('/erp/master')
  materials.value = listFrom(master, 'materials')
  warehouses.value = listFrom(master, 'warehouses')
}

async function loadSummary() {
  summary.value = (await api.get('/erp/warehouse/summary')) || {}
}

async function loadLocations() {
  const result = await api.get('/erp/warehouse/locations')
  locations.value = listFrom(result, 'locations').map((row) => ({
    ...row,
    warehouseName: warehouseLabel(
      warehouses.value.find((warehouse) => Number(warehouse.id) === Number(row.warehouseId)) ||
        {},
    ),
  }))
}

async function loadPage(state, path) {
  const result = await api.get(`${path}?${pageQuery(state)}`)
  Object.assign(state, pageFrom(result))
}

function loadBalancePage() {
  return loadPage(balancePage, '/erp/warehouse/balances')
}

function loadOtherPage() {
  return loadPage(otherPage, '/erp/warehouse/other-io')
}

function loadTransferPage() {
  return loadPage(transferPage, '/erp/warehouse/transfers')
}

function loadCheckPage() {
  return loadPage(checkPage, '/erp/warehouse/checks')
}

function loadFreezePage() {
  return loadPage(freezePage, '/erp/warehouse/freezes')
}

function loadAdjustmentPage() {
  return loadPage(adjustmentPage, '/erp/warehouse/adjustments')
}

async function loadAll() {
  loading.value = true
  try {
    await loadMaster()
    await Promise.all([
      loadSummary(),
      loadLocations(),
      loadBalancePage(),
      loadOtherPage(),
      loadTransferPage(),
      loadCheckPage(),
      loadFreezePage(),
      loadAdjustmentPage(),
    ])
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

function loaderForActiveTab() {
  return (
    {
      'other-io': loadOtherPage,
      transfers: loadTransferPage,
      checks: loadCheckPage,
      freezes: loadFreezePage,
      adjustments: loadAdjustmentPage,
    }[activeTab.value] || null
  )
}

async function refreshActivePage() {
  const loader = loaderForActiveTab()
  await Promise.all([loader ? loader() : loadLocations(), loadSummary()])
}

async function load() {
  await refreshActivePage()
}

async function searchActive() {
  const loader = loaderForActiveTab()
  if (!loader) {
    locationKeyword.value = locationKeyword.value.trim()
    return
  }
  activePageState.value.page = 1
  activePageState.value.keyword = activePageState.value.keyword.trim()
  loading.value = true
  try {
    await loader()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

async function changePage(state, loader, change) {
  state.page = change.page
  state.pageSize = change.pageSize
  loading.value = true
  try {
    await loader()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

async function onTabChange() {
  const loader = loaderForActiveTab()
  if (!loader) return
  try {
    await loader()
  } catch (error) {
    ElMessage.error(error.message)
  }
}

function locationsFor(warehouseId) {
  if (!warehouseId) return []
  return locations.value.filter(
    (row) =>
      Number(row.warehouseId) === Number(warehouseId) &&
      Number(row.status ?? 1) === 1,
  )
}

function materialLabel(row) {
  return `${row.materialCode || row.code || ''} · ${row.materialName || row.name || ''}`
}

function warehouseLabel(row) {
  return row.warehouseName || row.name || row.warehouseCode || '未命名仓库'
}

function warehouseNameById(warehouseId) {
  return warehouseLabel(warehouses.value.find((row) => Number(row.id) === Number(warehouseId)) || {})
}

function ioLabel(type) {
  return ioTypes.find((item) => item.value === type)?.label || type || '—'
}

function ioDirection(type) {
  return ioTypes.find((item) => item.value === type)?.direction || '—'
}

function freezeTypeLabel(type) {
  if (type === 'QC_IQC') return 'IQC 待检冻结'
  if (type === 'QC_FQC') return 'FQC 待检冻结'
  if (type === 'QC_IQC_QUARANTINE') return 'IQC 隔离'
  if (type === 'QC_FQC_QUARANTINE') return 'FQC 隔离'
  return freezeTypes.find((item) => item.value === type)?.label || type || '—'
}

function isQuarantineFreeze(type) {
  return ['QC_IQC_QUARANTINE', 'QC_FQC_QUARANTINE'].includes(type)
}

function freezeStatusLabel(status) {
  return (
    {
      ACTIVE: '冻结中',
      RELEASED: '已解冻',
      PARTIAL_RELEASED: '部分解冻',
    }[status] || status || '—'
  )
}

function checkResultLabel(result) {
  return (
    {
      SURPLUS: '盘盈',
      SHORTAGE: '盘亏',
      MATCH: '一致',
    }[result] || '待核对'
  )
}

function checkResultType(result) {
  return (
    {
      SURPLUS: 'success',
      SHORTAGE: 'danger',
      MATCH: 'info',
    }[result] || 'warning'
  )
}

function signedQuantity(value) {
  const number = Number(value || 0)
  return `${number > 0 ? '+' : ''}${quantity(number)}`
}

function checkUnitTotalText(total) {
  return `${total.unitCode || '单位'}：实盘 ${quantity(total.actualQuantity)} / 差异 ${signedQuantity(
    total.differenceQuantity,
  )}`
}

function recalculateCheckUnitTotals() {
  if (!checkDetail.value) return
  const totals = new Map()
  for (const item of checkDetail.value.items || []) {
    const unitCode = item.unitCode || '未设置单位'
    const current = totals.get(unitCode) || {
      unitCode,
      actualQuantity: 0,
      differenceQuantity: 0,
    }
    current.actualQuantity += Number(item.actualQuantity || 0)
    current.differenceQuantity += Number(item.differenceQuantity || 0)
    totals.set(unitCode, current)
  }
  checkDetail.value.unitTotals = Array.from(totals.values()).sort((left, right) =>
    left.unitCode.localeCompare(right.unitCode, 'zh-CN'),
  )
}

function openOtherCreate() {
  Object.assign(otherForm, defaultOtherForm())
  otherForm.warehouseId = warehouses.value[0]?.id || null
  otherVisible.value = true
}

function addOtherLine() {
  otherForm.items.push(defaultOtherLine(otherForm.warehouseId))
}

function removeOtherLine(index) {
  if (otherForm.items.length === 1) {
    ElMessage.warning('至少保留一条明细')
    return
  }
  otherForm.items.splice(index, 1)
}

function onOtherWarehouseChanged() {
  otherForm.items.forEach((item) => {
    item.locationId = null
  })
}

function validateOtherForm() {
  if (!otherForm.ioType) return '请选择出入库类型'
  if (!otherForm.warehouseId) return '请选择仓库'
  if (!otherForm.items.length) return '请添加物料明细'
  for (let index = 0; index < otherForm.items.length; index += 1) {
    const item = otherForm.items[index]
    if (!item.materialId) return `第 ${index + 1} 行请选择物料`
    if (Number(item.quantity) <= 0) return `第 ${index + 1} 行数量必须大于 0`
  }
  return ''
}

async function submitOtherIo() {
  const validation = validateOtherForm()
  if (validation) {
    ElMessage.warning(validation)
    return
  }
  saving.value = true
  try {
    await api.post('/erp/warehouse/other-io', {
      ioType: otherForm.ioType,
      businessDate: otherForm.businessDate,
      sourceNo: otherForm.sourceNo,
      remark: otherForm.remark,
      items: otherForm.items.map((item) => ({
        materialId: item.materialId,
        warehouseId: otherForm.warehouseId,
        locationId: item.locationId,
        batchNo: item.batchNo,
        quantity: item.quantity,
        unitCost: item.unitCost,
        remark: item.remark,
      })),
    })
    ElMessage.success('其他出入库草稿已创建')
    otherVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

async function postOtherIo(row) {
  try {
    await ElMessageBox.confirm(
      `审核后将立即${ioDirection(row.ioType)}记账并更新库存与流水，是否继续？`,
      `审核${ioLabel(row.ioType)}`,
      { type: 'warning' },
    )
    await api.post(`/erp/warehouse/other-io/${row.id}/post`, {})
    ElMessage.success('单据已审核记账')
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message)
  }
}

async function cancelOtherIo(row) {
  try {
    await ElMessageBox.confirm(`确定作废草稿“${rowNumber(row)}”吗？`, '作废单据', {
      type: 'warning',
    })
    await api.post(`/erp/warehouse/other-io/${row.id}/cancel`, {})
    ElMessage.success('草稿已作废')
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message)
  }
}

function openTransferCreate() {
  Object.assign(transferForm, defaultTransferForm())
  transferForm.fromWarehouseId = warehouses.value[0]?.id || null
  transferForm.toWarehouseId = warehouses.value[1]?.id || warehouses.value[0]?.id || null
  transferVisible.value = true
}

function addTransferLine() {
  transferForm.items.push(defaultTransferLine())
}

function removeTransferLine(index) {
  if (transferForm.items.length === 1) {
    ElMessage.warning('至少保留一条明细')
    return
  }
  transferForm.items.splice(index, 1)
}

function onTransferWarehouseChanged() {
  transferForm.items.forEach((item) => {
    item.fromLocationId = null
    item.toLocationId = null
  })
}

function validateTransferForm() {
  if (!transferForm.fromWarehouseId) return '请选择调出仓库'
  if (!transferForm.toWarehouseId) return '请选择调入仓库'
  if (!transferForm.items.length) return '请添加调拨明细'
  for (let index = 0; index < transferForm.items.length; index += 1) {
    const item = transferForm.items[index]
    if (!item.materialId) return `第 ${index + 1} 行请选择物料`
    if (Number(item.quantity) <= 0) return `第 ${index + 1} 行调拨数量必须大于 0`
    if (
      Number(transferForm.fromWarehouseId) === Number(transferForm.toWarehouseId) &&
      Number(item.fromLocationId || 0) === Number(item.toLocationId || 0)
    ) {
      return `第 ${index + 1} 行调出与调入库位不能完全相同`
    }
  }
  return ''
}

async function submitTransfer() {
  const validation = validateTransferForm()
  if (validation) {
    ElMessage.warning(validation)
    return
  }
  saving.value = true
  try {
    await api.post('/erp/warehouse/transfers', {
      transferDate: transferForm.transferDate,
      fromWarehouseId: transferForm.fromWarehouseId,
      toWarehouseId: transferForm.toWarehouseId,
      remark: transferForm.remark,
      items: transferForm.items.map((item) => ({
        materialId: item.materialId,
        fromLocationId: item.fromLocationId,
        toLocationId: item.toLocationId,
        batchNo: item.batchNo,
        quantity: item.quantity,
        remark: item.remark,
      })),
    })
    ElMessage.success('调拨草稿已创建')
    transferVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

async function postTransfer(row) {
  try {
    await ElMessageBox.confirm(
      `审核后将同时扣减调出仓并增加调入仓库存，是否继续？`,
      `审核调拨单 ${rowNumber(row)}`,
      { type: 'warning' },
    )
    await api.post(`/erp/warehouse/transfers/${row.id}/post`, {})
    ElMessage.success('调拨单已审核记账')
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message)
  }
}

async function reverseTransfer(row) {
  try {
    const { value } = await ElMessageBox.prompt(
      `冲销将反向扣回调入仓并归还调出仓。请输入冲销原因。`,
      `冲销调拨单 ${rowNumber(row)}`,
      {
        inputPlaceholder: '例如：调拨方向选择错误',
        inputValidator: (value) => Boolean(value?.trim()) || '请输入冲销原因',
        type: 'warning',
      },
    )
    await api.post(`/erp/warehouse/transfers/${row.id}/reverse`, { reason: value })
    ElMessage.success('调拨单已冲销')
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message)
  }
}

function openCheckCreate() {
  Object.assign(checkForm, defaultCheckForm())
  checkForm.warehouseId = warehouses.value[0]?.id || null
  checkCreateVisible.value = true
}

async function submitCheckCreate() {
  if (!checkForm.warehouseId) {
    ElMessage.warning('请选择盘点仓库')
    return
  }
  saving.value = true
  try {
    const result = await api.post('/erp/warehouse/checks', {
      checkDate: checkForm.checkDate,
      warehouseId: checkForm.warehouseId,
      locationId: checkForm.locationId,
      remark: checkForm.remark,
    })
    ElMessage.success('盘点单已生成，请录入实盘数量')
    checkCreateVisible.value = false
    await load()
    openCheckInput(result)
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

async function openCheckInput(row) {
  try {
    const detail = await api.get(`/erp/warehouse/checks/${row.id}`)
    checkDetail.value = {
      ...detail,
      items: listFrom(detail, 'items').map((item) => ({
        ...item,
        actualQuantity:
          item.actualQuantity == null ? Number(item.bookQuantity || 0) : Number(item.actualQuantity),
        differenceQuantity: Number(item.differenceQuantity || 0),
      })),
    }
    checkInputVisible.value = true
  } catch (error) {
    ElMessage.error(error.message)
  }
}

function onCheckActualChanged(row, value) {
  row.actualQuantity = value
  row.differenceQuantity = Number(value || 0) - Number(row.bookQuantity || 0)
  row.resultType =
    row.differenceQuantity > 0 ? 'SURPLUS' : row.differenceQuantity < 0 ? 'SHORTAGE' : 'MATCH'
  recalculateCheckUnitTotals()
}

async function saveCheckInput(submit = false) {
  if (!checkDetail.value) return
  saving.value = true
  try {
    const result = await api.put(`/erp/warehouse/checks/${checkDetail.value.id}`, {
      submit,
      items: checkDetail.value.items.map((item) => ({
        id: item.id,
        actualQuantity: item.actualQuantity,
        remark: item.remark,
      })),
    })
    checkDetail.value = {
      ...result,
      items: listFrom(result, 'items'),
    }
    ElMessage.success(submit ? '盘点单已提交审核' : '盘点数量已保存')
    await load()
    if (submit) checkInputVisible.value = false
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

async function postCheck(row) {
  try {
    await ElMessageBox.confirm(
      '审核后将按账实差异生成盘盈盘亏流水并同步调整库存，是否继续？',
      `审核盘点单 ${rowNumber(row)}`,
      { type: 'warning' },
    )
    await api.post(`/erp/warehouse/checks/${row.id}/post`, {})
    ElMessage.success('盘点单已审核记账')
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message)
  }
}

async function cancelCheck(row) {
  try {
    await ElMessageBox.confirm(`确定作废盘点单“${rowNumber(row)}”吗？`, '作废盘点单', {
      type: 'warning',
    })
    await api.post(`/erp/warehouse/checks/${row.id}/cancel`, {})
    ElMessage.success('盘点单已作废')
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message)
  }
}

function balanceLabel(row) {
  const locationName = row.locationName || '默认库位'
  const batch = row.batchNo ? ` · 批次 ${row.batchNo}` : ' · 无批次'
  return `${row.materialCode} · ${row.warehouseName} / ${locationName}${batch} · 可用 ${quantity(
    row.availableQuantity,
  )}`
}

let balanceSearchTimer = null

async function loadBalanceOptions(keyword = '') {
  balanceOptionsLoading.value = true
  try {
    const query = keyword.trim() ? `?keyword=${encodeURIComponent(keyword.trim())}` : ''
    balanceOptions.value = listFrom(
      await api.get(`/erp/warehouse/balances/options${query}`),
      'balances',
    )
    const selected = balanceOptions.value.find(
      (row) => Number(row.id) === Number(freezeForm.stockId),
    )
    if (selected) selectedFreezeOption.value = selected
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    balanceOptionsLoading.value = false
  }
}

function searchBalanceOptions(keyword) {
  window.clearTimeout(balanceSearchTimer)
  balanceSearchTimer = window.setTimeout(() => loadBalanceOptions(keyword), 250)
}

async function openFreezeCreate() {
  Object.assign(freezeForm, defaultFreezeForm())
  selectedFreezeOption.value = null
  balanceOptions.value = []
  freezeVisible.value = true
  await loadBalanceOptions()
  const first = balanceOptions.value[0]
  if (first) {
    selectedFreezeOption.value = first
    freezeForm.stockId = first.id
    freezeForm.quantity = Math.min(1, Number(first.availableQuantity || 1))
  }
}

function onFreezeStockChanged() {
  const stock = selectedFreezeStock.value
  selectedFreezeOption.value = stock
  freezeForm.quantity = Math.min(1, Number(stock?.availableQuantity || 1))
}

async function submitFreeze() {
  if (!freezeForm.stockId) {
    ElMessage.warning('请选择库存余额')
    return
  }
  if (Number(freezeForm.quantity) <= 0) {
    ElMessage.warning('冻结数量必须大于 0')
    return
  }
  saving.value = true
  try {
    await api.post('/erp/warehouse/freezes', {
      stockId: freezeForm.stockId,
      quantity: freezeForm.quantity,
      freezeType: freezeForm.freezeType,
      sourceNo: freezeForm.sourceNo,
      remark: freezeForm.remark,
    })
    ElMessage.success('库存已冻结，账面库存不变但可用库存已减少')
    freezeVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

function openUnfreeze(row) {
  unfreezeRecord.value = row
  unfreezeForm.quantity = Number(row.quantity || 0)
  unfreezeForm.remark = ''
  unfreezeVisible.value = true
}

async function submitUnfreeze() {
  if (Number(unfreezeForm.quantity) <= 0) {
    ElMessage.warning('解冻数量必须大于 0')
    return
  }
  saving.value = true
  try {
    await api.post(`/erp/warehouse/freezes/${unfreezeRecord.value.id}/unfreeze`, {
      quantity: unfreezeForm.quantity,
      remark: unfreezeForm.remark,
    })
    ElMessage.success('库存已解冻，可用库存已恢复')
    unfreezeVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

function openDisposition(row) {
  dispositionRecord.value = row
  dispositionForm.action = 'RELEASE'
  dispositionForm.remark = ''
  dispositionVisible.value = true
}

async function submitDisposition() {
  if (!dispositionRecord.value) return
  saving.value = true
  try {
    await api.post(
      `/erp/warehouse/freezes/${dispositionRecord.value.id}/quality-disposition`,
      dispositionForm,
    )
    ElMessage.success('隔离品已完成处置，库存冻结已同步解除')
    dispositionVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message || '隔离品处置失败')
  } finally {
    saving.value = false
  }
}

function openAdjustCreate() {
  Object.assign(adjustForm, defaultAdjustForm())
  adjustForm.items[0].warehouseId = warehouses.value[0]?.id || null
  adjustVisible.value = true
}

function addAdjustLine() {
  adjustForm.items.push(defaultAdjustLine())
}

function removeAdjustLine(index) {
  if (adjustForm.items.length === 1) {
    ElMessage.warning('至少保留一条明细')
    return
  }
  adjustForm.items.splice(index, 1)
}

async function submitAdjustment() {
  for (let index = 0; index < adjustForm.items.length; index += 1) {
    const item = adjustForm.items[index]
    if (!item.materialId) {
      ElMessage.warning(`第 ${index + 1} 行请选择物料`)
      return
    }
    if (!item.warehouseId) {
      ElMessage.warning(`第 ${index + 1} 行请选择仓库`)
      return
    }
    if (Number(item.quantity) === 0) {
      ElMessage.warning(`第 ${index + 1} 行调整数量不能为 0`)
      return
    }
  }
  saving.value = true
  try {
    await api.post('/erp/warehouse/adjustments', {
      adjustDate: adjustForm.adjustDate,
      remark: adjustForm.remark,
      items: adjustForm.items.map((item) => ({
        materialId: item.materialId,
        warehouseId: item.warehouseId,
        locationId: item.locationId,
        batchNo: item.batchNo,
        quantity: item.quantity,
        unitCost: item.unitCost,
        remark: item.remark,
      })),
    })
    ElMessage.success('库存调整草稿已创建')
    adjustVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

async function postAdjustment(row) {
  try {
    await ElMessageBox.confirm(
      '确认后将立即按明细增减库存并形成库存流水，是否继续？',
      `确认调整单 ${rowNumber(row)}`,
      { type: 'warning' },
    )
    await api.post(`/erp/warehouse/adjustments/${row.id}/post`, {})
    ElMessage.success('库存调整已记账')
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message)
  }
}

async function cancelAdjustment(row) {
  try {
    await ElMessageBox.confirm(`确定作废调整单“${rowNumber(row)}”吗？`, '作废调整单', {
      type: 'warning',
    })
    await api.post(`/erp/warehouse/adjustments/${row.id}/cancel`, {})
    ElMessage.success('调整单已作废')
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message)
  }
}

function openLocationCreate() {
  editingLocationId.value = null
  Object.assign(locationForm, defaultLocationForm())
  locationForm.warehouseId = warehouses.value[0]?.id || null
  locationVisible.value = true
}

function openLocationEdit(row) {
  editingLocationId.value = row.id
  Object.assign(locationForm, {
    warehouseId: row.warehouseId,
    locationCode: row.locationCode,
    locationName: row.locationName,
    zoneCode: row.zoneCode || '',
    aisleNo: row.aisleNo || '',
    rackNo: row.rackNo || '',
    levelNo: row.levelNo || '',
    binNo: row.binNo || '',
    controlLevel: row.controlLevel || 'NORMAL',
    hazardousFlag: Number(row.hazardousFlag) === 1 || row.hazardousFlag === true,
    isolationFlag: Number(row.isolationFlag) === 1 || row.isolationFlag === true,
    lockRequiredFlag: Number(row.lockRequiredFlag) === 1 || row.lockRequiredFlag === true,
    temperatureMin: row.temperatureMin == null ? null : Number(row.temperatureMin),
    temperatureMax: row.temperatureMax == null ? null : Number(row.temperatureMax),
    humidityMin: row.humidityMin == null ? null : Number(row.humidityMin),
    humidityMax: row.humidityMax == null ? null : Number(row.humidityMax),
    capacityQuantity:
      row.capacityQuantity == null ? null : Number(row.capacityQuantity),
    inventoryCycle: row.inventoryCycle || '',
    status: Number(row.status ?? 1),
  })
  locationVisible.value = true
}

async function submitLocation() {
  if (!locationForm.warehouseId) {
    ElMessage.warning('请选择所属仓库')
    return
  }
  if (!locationForm.locationCode.trim() || !locationForm.locationName.trim()) {
    ElMessage.warning('请填写库位编码和库位名称')
    return
  }
  saving.value = true
  try {
    const body = {
      warehouseId: locationForm.warehouseId,
      locationCode: locationForm.locationCode.trim(),
      locationName: locationForm.locationName.trim(),
      zoneCode: locationForm.zoneCode.trim(),
      aisleNo: locationForm.aisleNo.trim(),
      rackNo: locationForm.rackNo.trim(),
      levelNo: locationForm.levelNo.trim(),
      binNo: locationForm.binNo.trim(),
      controlLevel: locationForm.controlLevel,
      hazardousFlag: locationForm.hazardousFlag,
      isolationFlag: locationForm.isolationFlag,
      lockRequiredFlag: locationForm.lockRequiredFlag,
      temperatureMin: locationForm.temperatureMin,
      temperatureMax: locationForm.temperatureMax,
      humidityMin: locationForm.humidityMin,
      humidityMax: locationForm.humidityMax,
      capacityQuantity: locationForm.capacityQuantity,
      inventoryCycle: locationForm.inventoryCycle,
      status: locationForm.status,
    }
    if (editingLocationId.value) {
      await api.put(`/erp/warehouse/locations/${editingLocationId.value}`, body)
      ElMessage.success('库位资料已更新')
    } else {
      await api.post('/erp/warehouse/locations', body)
      ElMessage.success('库位已创建')
    }
    locationVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

onMounted(loadAll)
</script>

<template>
  <div v-loading="loading">
    <section class="erp-hero">
      <div>
        <p class="page-kicker">WAREHOUSE OPERATIONS · FOUR-DIMENSION INVENTORY</p>
        <h2>统一管理仓库作业、库存冻结与账实差异</h2>
        <p>
          按物料、仓库、库位和批次维护库存。采购、生产、销售继续使用专属业务入口，仓库管理补齐调拨、盘点、其他出入库、冻结和手工调整，并统一形成不可篡改的库存流水。
        </p>
      </div>
      <div class="erp-hero-mark">仓</div>
    </section>

    <section class="erp-summary-grid">
      <article class="erp-summary-card">
        <span>库存金额</span>
        <strong>¥ {{ money(summary.stockValue) }}</strong>
        <small>{{ summary.stockLineCount || 0 }} 条四维库存余额</small>
      </article>
      <article class="erp-summary-card">
        <span>库存品种</span>
        <strong>{{ summary.materialCount || 0 }}</strong>
        <small>按物料档案去重统计</small>
      </article>
      <article class="erp-summary-card">
        <span>有效冻结</span>
        <strong>{{ summary.activeFreezeCount || 0 }}</strong>
        <small>{{ summary.frozenMaterialCount || 0 }} 种物料存在锁定量</small>
      </article>
      <article class="erp-summary-card">
        <span>待处理单据</span>
        <strong>{{ activeDocumentCount }}</strong>
        <small>草稿、待审核与冻结记录</small>
      </article>
    </section>

    <div v-if="summary.unitTotals?.length" class="unit-total-strip">
      <strong>当前库存数量（按单位）</strong>
      <span
        v-for="item in summary.unitTotals"
        :key="item.unitCode"
        class="unit-total-chip"
      >
        <b>{{ item.unitCode || '—' }}</b>
        {{ quantity(item.quantity) }}
      </span>
    </div>

    <section class="panel erp-panel">
      <el-tabs
        v-model="activeTab"
        class="erp-tabs warehouse-tabs"
        @tab-change="onTabChange"
      >
        <el-tab-pane label="其他出入库" name="other-io" />
        <el-tab-pane label="库存调拨" name="transfers" />
        <el-tab-pane label="库存盘点" name="checks" />
        <el-tab-pane label="冻结管理" name="freezes" />
        <el-tab-pane label="库存调整" name="adjustments" />
        <el-tab-pane label="库位档案" name="locations" />
      </el-tabs>

      <div class="erp-panel-body">
        <div class="erp-filter-bar">
          <div class="toolbar">
            <el-input
              v-model="activeKeyword"
              clearable
              placeholder="搜索单号、物料、仓库、库位、批次或状态"
              class="warehouse-search"
              @keyup.enter="searchActive"
              @clear="searchActive"
            />
            <el-button @click="searchActive">查询</el-button>
          </div>
          <div class="warehouse-section-actions">
            <router-link v-if="can('inventory:view')" to="/inventory" class="text-link">
              查看库存余额与流水
            </router-link>
            <el-button @click="load">刷新</el-button>
            <el-button
              v-if="can('warehouse:other-io') && activeTab === 'other-io'"
              type="primary"
              @click="openOtherCreate"
            >
              新建其他出入库
            </el-button>
            <el-button
              v-if="can('warehouse:transfer') && activeTab === 'transfers'"
              type="primary"
              @click="openTransferCreate"
            >
              新建调拨单
            </el-button>
            <el-button
              v-if="can('warehouse:check') && activeTab === 'checks'"
              type="primary"
              @click="openCheckCreate"
            >
              新建盘点单
            </el-button>
            <el-button
              v-if="can('warehouse:freeze') && activeTab === 'freezes'"
              type="primary"
              @click="openFreezeCreate"
            >
              新建冻结
            </el-button>
            <el-button
              v-if="can('warehouse:adjustment') && activeTab === 'adjustments'"
              type="primary"
              @click="openAdjustCreate"
            >
              新建库存调整
            </el-button>
            <el-button
              v-if="can('warehouse:location') && activeTab === 'locations'"
              type="primary"
              @click="openLocationCreate"
            >
              新增库位
            </el-button>
          </div>
        </div>

        <template v-if="activeTab === 'other-io'">
          <div class="warehouse-table-meta">
            <div>
              <h3>其他出入库单</h3>
              <span>用于返工入库、报废、样品及其他非采购、生产、销售专属业务。</span>
            </div>
            <span>共 {{ otherPage.total }} 条</span>
          </div>
          <el-table :data="otherPage.items">
            <el-table-column label="单据号" min-width="165">
              <template #default="{ row }">
                <span class="document-no">{{ row.ioNo }}</span>
              </template>
            </el-table-column>
            <el-table-column label="类型" width="105">
              <template #default="{ row }">
                <el-tag size="small" effect="plain" :type="ioDirection(row.ioType) === '入' ? 'success' : 'warning'">
                  {{ ioLabel(row.ioType) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="businessDate" label="业务日期" width="115" />
            <el-table-column prop="sourceNo" label="来源单号" min-width="130" />
            <el-table-column label="总数量" width="105" align="right">
              <template #default="{ row }">{{ quantity(row.totalQuantity) }}</template>
            </el-table-column>
            <el-table-column prop="itemCount" label="明细" width="70" align="center" />
            <el-table-column label="状态" width="95" align="center">
              <template #default="{ row }">
                <el-tag :type="displayStatus(row.status)[1]" size="small">
                  {{ row.statusName || displayStatus(row.status)[0] }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="remark" label="备注" min-width="150" show-overflow-tooltip />
            <el-table-column
              v-if="
                can('warehouse:other-io') || can('warehouse:other-io-post')
              "
              label="操作"
              width="150"
              fixed="right"
            >
              <template #default="{ row }">
                <div class="erp-action-stack">
                  <el-button
                    v-if="
                      row.status === 'DRAFT' && can('warehouse:other-io-post')
                    "
                    link
                    type="primary"
                    @click="postOtherIo(row)"
                  >
                    审核记账
                  </el-button>
                  <el-button
                    v-if="row.status === 'DRAFT' && can('warehouse:other-io')"
                    link
                    type="danger"
                    @click="cancelOtherIo(row)"
                  >
                    作废
                  </el-button>
                </div>
              </template>
            </el-table-column>
          </el-table>
          <TablePagination
            :page="otherPage.page"
            :page-size="otherPage.pageSize"
            :total="otherPage.total"
            @change="changePage(otherPage, loadOtherPage, $event)"
          />
        </template>

        <template v-else-if="activeTab === 'transfers'">
          <div class="warehouse-table-meta">
            <div>
              <h3>仓库与库位调拨</h3>
              <span>审核时一次事务完成调出扣减和调入增加，库存不足则整单回滚。</span>
            </div>
            <span>共 {{ transferPage.total }} 条</span>
          </div>
          <el-table :data="transferPage.items">
            <el-table-column label="调拨单号" min-width="165">
              <template #default="{ row }">
                <span class="document-no">{{ row.transferNo }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="transferDate" label="调拨日期" width="115" />
            <el-table-column prop="fromWarehouseName" label="调出仓库" min-width="125" />
            <el-table-column prop="toWarehouseName" label="调入仓库" min-width="125" />
            <el-table-column label="总数量" width="105" align="right">
              <template #default="{ row }">{{ quantity(row.totalQuantity) }}</template>
            </el-table-column>
            <el-table-column prop="itemCount" label="明细" width="70" align="center" />
            <el-table-column label="状态" width="95" align="center">
              <template #default="{ row }">
                <el-tag :type="displayStatus(row.status)[1]" size="small">
                  {{ row.statusName || displayStatus(row.status)[0] }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip />
            <el-table-column
              v-if="can('warehouse:transfer-post')"
              label="操作"
              width="170"
              fixed="right"
            >
              <template #default="{ row }">
                <div class="erp-action-stack">
                  <el-button
                    v-if="row.status === 'DRAFT'"
                    link
                    type="primary"
                    @click="postTransfer(row)"
                  >
                    审核记账
                  </el-button>
                  <el-button
                    v-if="row.status === 'POSTED'"
                    link
                    type="danger"
                    @click="reverseTransfer(row)"
                  >
                    冲销
                  </el-button>
                </div>
              </template>
            </el-table-column>
          </el-table>
          <TablePagination
            :page="transferPage.page"
            :page-size="transferPage.pageSize"
            :total="transferPage.total"
            @change="changePage(transferPage, loadTransferPage, $event)"
          />
        </template>

        <template v-else-if="activeTab === 'checks'">
          <div class="warehouse-table-meta">
            <div>
              <h3>库存盘点</h3>
              <span>创建时冻结账面底稿快照；录入实盘并提交后，审核差异才允许调整库存。</span>
            </div>
            <span>共 {{ checkPage.total }} 条</span>
          </div>
          <el-table :data="checkPage.items">
            <el-table-column label="盘点单号" min-width="165">
              <template #default="{ row }">
                <span class="document-no">{{ row.checkNo }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="checkDate" label="盘点日期" width="115" />
            <el-table-column label="盘点范围" min-width="180">
              <template #default="{ row }">
                <strong>{{ row.warehouseName }}</strong>
                <small class="muted block">{{ row.locationName || '全部库位' }}</small>
              </template>
            </el-table-column>
            <el-table-column prop="itemCount" label="明细" width="70" align="center" />
            <el-table-column label="按单位汇总" min-width="250">
              <template #default="{ row }">
                <div v-if="row.unitTotals?.length" class="warehouse-unit-totals">
                  <el-tag
                    v-for="total in row.unitTotals"
                    :key="`${row.id}-${total.unitCode}`"
                    size="small"
                    effect="plain"
                  >
                    {{ checkUnitTotalText(total) }}
                  </el-tag>
                </div>
                <span v-else class="muted">待录入</span>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="95" align="center">
              <template #default="{ row }">
                <el-tag :type="displayStatus(row.status)[1]" size="small">
                  {{ row.statusName || displayStatus(row.status)[0] }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column
              v-if="can('warehouse:check') || can('warehouse:check-post')"
              label="操作"
              width="205"
              fixed="right"
            >
              <template #default="{ row }">
                <div class="erp-action-stack">
                  <el-button
                    v-if="row.status === 'DRAFT' && can('warehouse:check')"
                    link
                    @click="openCheckInput(row)"
                  >
                    录入实盘
                  </el-button>
                  <el-button v-else link @click="openCheckInput(row)">查看明细</el-button>
                  <el-button
                    v-if="row.status === 'SUBMITTED' && can('warehouse:check-post')"
                    link
                    type="primary"
                    @click="postCheck(row)"
                  >
                    审核记账
                  </el-button>
                  <el-button
                    v-if="
                      ['DRAFT', 'SUBMITTED'].includes(row.status) &&
                        can('warehouse:check')
                    "
                    link
                    type="danger"
                    @click="cancelCheck(row)"
                  >
                    作废
                  </el-button>
                </div>
              </template>
            </el-table-column>
          </el-table>
          <TablePagination
            :page="checkPage.page"
            :page-size="checkPage.pageSize"
            :total="checkPage.total"
            @change="changePage(checkPage, loadCheckPage, $event)"
          />
        </template>

        <template v-else-if="activeTab === 'freezes'">
          <div class="warehouse-table-meta">
            <div>
              <h3>库存冻结</h3>
              <span>冻结只占用可用库存，不改变账面数量；解冻后恢复可用量。</span>
            </div>
            <span>共 {{ freezePage.total }} 条</span>
          </div>
          <el-table :data="freezePage.items">
            <el-table-column label="冻结单号" min-width="155">
              <template #default="{ row }">
                <span class="document-no">{{ row.freezeNo }}</span>
              </template>
            </el-table-column>
            <el-table-column label="物料" min-width="170">
              <template #default="{ row }">
                <strong>{{ materialName(row) }}</strong>
                <small class="muted block">{{ row.materialCode }}</small>
              </template>
            </el-table-column>
            <el-table-column label="仓库 / 库位" min-width="155">
              <template #default="{ row }">
                {{ row.warehouseName }}
                <small class="muted block">{{ row.locationName || '默认库位' }}</small>
              </template>
            </el-table-column>
            <el-table-column prop="batchNo" label="批次" width="115" />
            <el-table-column label="冻结类型" width="105">
              <template #default="{ row }">{{ freezeTypeLabel(row.freezeType) }}</template>
            </el-table-column>
            <el-table-column label="冻结数量" width="105" align="right">
              <template #default="{ row }">{{ quantity(row.quantity) }}</template>
            </el-table-column>
            <el-table-column prop="sourceNo" label="来源单号" min-width="120" />
            <el-table-column label="状态" width="95" align="center">
              <template #default="{ row }">
                <el-tag :type="row.status === 'ACTIVE' ? 'warning' : 'success'" size="small">
                  {{ freezeStatusLabel(row.status) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column
              v-if="can('warehouse:freeze') || can('quality:approve')"
              label="操作"
              width="125"
              fixed="right"
            >
              <template #default="{ row }">
                <el-button
                  v-if="
                    can('quality:approve')
                      && row.status === 'ACTIVE'
                      && Number(row.quantity) > 0
                      && isQuarantineFreeze(row.freezeType)
                  "
                  link
                  type="danger"
                  @click="openDisposition(row)"
                >
                  处置
                </el-button>
                <el-button
                  v-else-if="
                    can('warehouse:freeze')
                      && row.status === 'ACTIVE'
                      && Number(row.quantity) > 0
                      && !row.freezeType?.startsWith('QC_')
                  "
                  link
                  type="primary"
                  @click="openUnfreeze(row)"
                >
                  解冻
                </el-button>
              </template>
            </el-table-column>
          </el-table>
          <TablePagination
            :page="freezePage.page"
            :page-size="freezePage.pageSize"
            :total="freezePage.total"
            @change="changePage(freezePage, loadFreezePage, $event)"
          />
        </template>

        <template v-else-if="activeTab === 'adjustments'">
          <div class="warehouse-table-meta">
            <div>
              <h3>库存调整</h3>
              <span>用于经授权的通用库存增减；盘点差异由盘点审核自动生成调整单。</span>
            </div>
            <span>共 {{ adjustmentPage.total }} 条</span>
          </div>
          <el-table :data="adjustmentPage.items">
            <el-table-column label="调整单号" min-width="165">
              <template #default="{ row }">
                <span class="document-no">{{ row.adjustNo }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="adjustDate" label="调整日期" width="115" />
            <el-table-column prop="sourceCheckNo" label="来源盘点单" min-width="155" />
            <el-table-column prop="itemCount" label="明细" width="70" align="center" />
            <el-table-column label="净调整量" width="110" align="right">
              <template #default="{ row }">{{ signedQuantity(row.totalQuantity) }}</template>
            </el-table-column>
            <el-table-column label="状态" width="95" align="center">
              <template #default="{ row }">
                <el-tag :type="displayStatus(row.status)[1]" size="small">
                  {{ row.statusName || displayStatus(row.status)[0] }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="remark" label="备注" min-width="170" show-overflow-tooltip />
            <el-table-column
              v-if="
                can('warehouse:adjustment') || can('warehouse:adjustment-post')
              "
              label="操作"
              width="150"
              fixed="right"
            >
              <template #default="{ row }">
                <div class="erp-action-stack">
                  <el-button
                    v-if="
                      row.status === 'DRAFT' && can('warehouse:adjustment-post')
                    "
                    link
                    type="primary"
                    @click="postAdjustment(row)"
                  >
                    确认记账
                  </el-button>
                  <el-button
                    v-if="row.status === 'DRAFT' && can('warehouse:adjustment')"
                    link
                    type="danger"
                    @click="cancelAdjustment(row)"
                  >
                    作废
                  </el-button>
                </div>
              </template>
            </el-table-column>
          </el-table>
          <TablePagination
            :page="adjustmentPage.page"
            :page-size="adjustmentPage.pageSize"
            :total="adjustmentPage.total"
            @change="changePage(adjustmentPage, loadAdjustmentPage, $event)"
          />
        </template>

        <template v-else>
          <div class="warehouse-table-meta">
            <div>
              <h3>库位档案</h3>
              <span>按仓库维护库位编码和名称；停用前请确认没有后续业务继续使用该库位。</span>
            </div>
            <span>{{ filteredLocations.length }} 条</span>
          </div>
          <el-table :data="filteredLocations">
            <el-table-column label="所属仓库" min-width="180">
              <template #default="{ row }">{{ warehouseNameById(row.warehouseId) }}</template>
            </el-table-column>
            <el-table-column label="库位编码" min-width="150">
              <template #default="{ row }">
                <code class="code-chip">{{ row.locationCode }}</code>
              </template>
            </el-table-column>
            <el-table-column prop="locationName" label="库位名称" min-width="220" />
            <el-table-column label="库区/巷道" width="150">
              <template #default="{ row }">
                {{ [row.zoneCode, row.aisleNo].filter(Boolean).join('-') || '—' }}
              </template>
            </el-table-column>
            <el-table-column label="温湿度控制" min-width="180">
              <template #default="{ row }">
                {{
                  [row.temperatureMin, row.temperatureMax].every((value) => value != null)
                    ? `${row.temperatureMin}~${row.temperatureMax}℃`
                    : '—'
                }}
                /
                {{
                  [row.humidityMin, row.humidityMax].every((value) => value != null)
                    ? `${row.humidityMin}~${row.humidityMax}%`
                    : '—'
                }}
              </template>
            </el-table-column>
            <el-table-column label="管控" width="170">
              <template #default="{ row }">
                <el-tag v-if="Number(row.hazardousFlag) === 1" type="danger" size="small">危化</el-tag>
                <el-tag v-if="Number(row.isolationFlag) === 1" type="warning" size="small">隔离</el-tag>
                <el-tag v-if="Number(row.lockRequiredFlag) === 1" type="info" size="small">上锁</el-tag>
                <span
                  v-if="
                    Number(row.hazardousFlag) !== 1 &&
                    Number(row.isolationFlag) !== 1 &&
                    Number(row.lockRequiredFlag) !== 1
                  "
                >
                  {{ row.controlLevel || 'NORMAL' }}
                </span>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="100" align="center">
              <template #default="{ row }">
                <el-tag :type="Number(row.status) === 1 ? 'success' : 'info'" size="small">
                  {{ Number(row.status) === 1 ? '启用' : '停用' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column
              v-if="can('warehouse:location')"
              label="操作"
              width="90"
              fixed="right"
            >
              <template #default="{ row }">
                <el-button link type="primary" @click="openLocationEdit(row)">编辑</el-button>
              </template>
            </el-table-column>
          </el-table>
        </template>
      </div>
    </section>
  </div>

  <el-dialog
    v-model="otherVisible"
    title="新建其他出入库单"
    width="min(1040px, 94vw)"
    destroy-on-close
    append-to-body
  >
    <p class="erp-quick-note warehouse-dialog-note">
      其他入库审核后增加库存；报废、样品及其他出库审核时校验可用库存。提交后先生成草稿，审核才记账。
    </p>
    <div class="form-grid form-grid-3">
      <el-form-item label="出入库类型" required>
        <el-select v-model="otherForm.ioType" style="width: 100%">
          <el-option
            v-for="type in ioTypes"
            :key="type.value"
            :label="type.label"
            :value="type.value"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="业务日期">
        <el-date-picker
          v-model="otherForm.businessDate"
          value-format="YYYY-MM-DD"
          style="width: 100%"
        />
      </el-form-item>
      <el-form-item label="仓库" required>
        <el-select
          v-model="otherForm.warehouseId"
          filterable
          style="width: 100%"
          @change="onOtherWarehouseChanged"
        >
          <el-option
            v-for="warehouse in warehouses"
            :key="warehouse.id"
            :label="warehouseLabel(warehouse)"
            :value="warehouse.id"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="来源单号">
        <el-input v-model="otherForm.sourceNo" placeholder="可选，例如返工单、样品申请单" />
      </el-form-item>
      <el-form-item label="备注" class="warehouse-span-2">
        <el-input v-model="otherForm.remark" placeholder="说明本次出入库原因" />
      </el-form-item>
    </div>

    <div class="warehouse-lines-head">
      <div>
        <strong>物料明细</strong>
        <span>同一单据可以录入多个物料、库位和批次。</span>
      </div>
      <el-button size="small" @click="addOtherLine">添加一行</el-button>
    </div>
    <el-table :data="otherForm.items" size="small" class="warehouse-line-table">
      <el-table-column label="物料" min-width="210">
        <template #default="{ row }">
          <el-select v-model="row.materialId" filterable placeholder="选择物料" style="width: 100%">
            <el-option
              v-for="material in materials"
              :key="material.id"
              :label="materialLabel(material)"
              :value="material.id"
            />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="库位" width="155">
        <template #default="{ row }">
          <el-select
            v-model="row.locationId"
            clearable
            placeholder="默认库位"
            style="width: 100%"
          >
            <el-option
              v-for="location in locationsFor(otherForm.warehouseId)"
              :key="location.id"
              :label="location.locationName"
              :value="location.id"
            />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="批次" width="125">
        <template #default="{ row }">
          <el-input v-model="row.batchNo" placeholder="可选" />
        </template>
      </el-table-column>
      <el-table-column label="数量" width="125">
        <template #default="{ row }">
          <el-input-number
            v-model="row.quantity"
            :min="0.001"
            :precision="4"
            controls-position="right"
            style="width: 100%"
          />
        </template>
      </el-table-column>
      <el-table-column label="单位成本" width="125">
        <template #default="{ row }">
          <el-input-number
            v-model="row.unitCost"
            :min="0"
            :precision="4"
            controls-position="right"
            style="width: 100%"
          />
        </template>
      </el-table-column>
      <el-table-column label="备注" min-width="120">
        <template #default="{ row }">
          <el-input v-model="row.remark" placeholder="可选" />
        </template>
      </el-table-column>
      <el-table-column width="58" fixed="right">
        <template #default="{ $index }">
          <el-button link type="danger" @click="removeOtherLine($index)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <template #footer>
      <el-button @click="otherVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitOtherIo">保存草稿</el-button>
    </template>
  </el-dialog>

  <el-dialog
    v-model="dispositionVisible"
    title="隔离品处置"
    width="min(620px, 94vw)"
    append-to-body
  >
    <p v-if="dispositionRecord" class="erp-quick-note warehouse-dialog-note">
      {{ materialName(dispositionRecord) }} · {{ dispositionRecord.batchNo || '无批次' }}
      · 隔离数量 {{ quantity(dispositionRecord.quantity) }}。
      处置后系统会原子解除冻结并同步库存质量状态。
    </p>
    <div class="form-grid">
      <el-form-item label="处置方式" required>
        <el-select v-model="dispositionForm.action" style="width: 100%">
          <el-option label="重新放行，转为可用库存" value="RELEASE" />
          <el-option label="转入返工状态" value="REWORK" />
          <el-option label="报废并扣减库存" value="SCRAP" />
        </el-select>
      </el-form-item>
      <el-form-item label="处置意见">
        <el-input v-model="dispositionForm.remark" type="textarea" :rows="3" />
      </el-form-item>
    </div>
    <template #footer>
      <el-button @click="dispositionVisible = false">取消</el-button>
      <el-button type="danger" :loading="saving" @click="submitDisposition">
        确认处置
      </el-button>
    </template>
  </el-dialog>

  <el-dialog
    v-model="transferVisible"
    title="新建库存调拨单"
    width="min(1060px, 94vw)"
    destroy-on-close
    append-to-body
  >
    <p class="erp-quick-note warehouse-dialog-note">
      保存后为草稿；审核时从调出仓库位扣减并在调入仓库位增加，库存不足时整单拒绝。
    </p>
    <div class="form-grid form-grid-3">
      <el-form-item label="调拨日期">
        <el-date-picker
          v-model="transferForm.transferDate"
          value-format="YYYY-MM-DD"
          style="width: 100%"
        />
      </el-form-item>
      <el-form-item label="调出仓库" required>
        <el-select
          v-model="transferForm.fromWarehouseId"
          filterable
          style="width: 100%"
          @change="onTransferWarehouseChanged"
        >
          <el-option
            v-for="warehouse in warehouses"
            :key="warehouse.id"
            :label="warehouseLabel(warehouse)"
            :value="warehouse.id"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="调入仓库" required>
        <el-select
          v-model="transferForm.toWarehouseId"
          filterable
          style="width: 100%"
          @change="onTransferWarehouseChanged"
        >
          <el-option
            v-for="warehouse in warehouses"
            :key="warehouse.id"
            :label="warehouseLabel(warehouse)"
            :value="warehouse.id"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="备注" class="warehouse-span-2">
        <el-input v-model="transferForm.remark" placeholder="例如：原料仓转生产备料仓" />
      </el-form-item>
    </div>

    <div class="warehouse-lines-head">
      <div>
        <strong>调拨明细</strong>
        <span>同一物料可按批次拆分为多行。</span>
      </div>
      <el-button size="small" @click="addTransferLine">添加一行</el-button>
    </div>
    <el-table :data="transferForm.items" size="small" class="warehouse-line-table">
      <el-table-column label="物料" min-width="200">
        <template #default="{ row }">
          <el-select v-model="row.materialId" filterable placeholder="选择物料" style="width: 100%">
            <el-option
              v-for="material in materials"
              :key="material.id"
              :label="materialLabel(material)"
              :value="material.id"
            />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="调出库位" width="145">
        <template #default="{ row }">
          <el-select
            v-model="row.fromLocationId"
            clearable
            placeholder="默认库位"
            style="width: 100%"
          >
            <el-option
              v-for="location in locationsFor(transferForm.fromWarehouseId)"
              :key="location.id"
              :label="location.locationName"
              :value="location.id"
            />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="调入库位" width="145">
        <template #default="{ row }">
          <el-select
            v-model="row.toLocationId"
            clearable
            placeholder="默认库位"
            style="width: 100%"
          >
            <el-option
              v-for="location in locationsFor(transferForm.toWarehouseId)"
              :key="location.id"
              :label="location.locationName"
              :value="location.id"
            />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="批次" width="125">
        <template #default="{ row }">
          <el-input v-model="row.batchNo" placeholder="可选" />
        </template>
      </el-table-column>
      <el-table-column label="调拨数量" width="125">
        <template #default="{ row }">
          <el-input-number
            v-model="row.quantity"
            :min="0.001"
            :precision="4"
            controls-position="right"
            style="width: 100%"
          />
        </template>
      </el-table-column>
      <el-table-column label="备注" min-width="110">
        <template #default="{ row }">
          <el-input v-model="row.remark" placeholder="可选" />
        </template>
      </el-table-column>
      <el-table-column width="58" fixed="right">
        <template #default="{ $index }">
          <el-button link type="danger" @click="removeTransferLine($index)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <template #footer>
      <el-button @click="transferVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitTransfer">保存草稿</el-button>
    </template>
  </el-dialog>

  <el-dialog
    v-model="checkCreateVisible"
    title="新建库存盘点单"
    width="min(680px, 94vw)"
    destroy-on-close
    append-to-body
  >
    <p class="erp-quick-note warehouse-dialog-note">
      系统将按所选仓库和库位范围带出当前库存作为账面底稿。盘点期间库存发生变化时，审核会拒绝并要求重新盘点。
    </p>
    <div class="form-grid form-grid-3">
      <el-form-item label="盘点日期">
        <el-date-picker
          v-model="checkForm.checkDate"
          value-format="YYYY-MM-DD"
          style="width: 100%"
        />
      </el-form-item>
      <el-form-item label="盘点仓库" required>
        <el-select
          v-model="checkForm.warehouseId"
          filterable
          style="width: 100%"
          @change="checkForm.locationId = null"
        >
          <el-option
            v-for="warehouse in warehouses"
            :key="warehouse.id"
            :label="warehouseLabel(warehouse)"
            :value="warehouse.id"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="盘点库位">
        <el-select
          v-model="checkForm.locationId"
          clearable
          placeholder="全部库位"
          style="width: 100%"
        >
          <el-option
            v-for="location in locationsFor(checkForm.warehouseId)"
            :key="location.id"
            :label="location.locationName"
            :value="location.id"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="备注" class="warehouse-span-3">
        <el-input v-model="checkForm.remark" type="textarea" :rows="2" />
      </el-form-item>
    </div>
    <template #footer>
      <el-button @click="checkCreateVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitCheckCreate">
        生成盘点底稿
      </el-button>
    </template>
  </el-dialog>

  <el-dialog
    v-model="checkInputVisible"
    :title="checkDetail?.status === 'DRAFT' ? '录入盘点实盘数量' : '盘点明细'"
    width="min(1080px, 96vw)"
    append-to-body
  >
    <div v-if="checkDetail" class="warehouse-check-summary">
      <span>盘点单 <strong class="document-no">{{ checkDetail.checkNo }}</strong></span>
      <span>{{ checkDetail.warehouseName }} / {{ checkDetail.locationName || '全部库位' }}</span>
      <el-tag :type="displayStatus(checkDetail.status)[1]">
        {{ displayStatus(checkDetail.status)[0] }}
      </el-tag>
    </div>
    <div v-if="checkDetail?.unitTotals?.length" class="warehouse-dialog-unit-totals">
      <el-tag
        v-for="total in checkDetail.unitTotals"
        :key="total.unitCode"
        type="info"
        effect="plain"
      >
        {{ checkUnitTotalText(total) }}
      </el-tag>
    </div>
    <el-table v-if="checkDetail" :data="checkDetail.items" size="small">
      <el-table-column label="物料" min-width="190">
        <template #default="{ row }">
          <strong>{{ materialName(row) }}</strong>
          <small class="muted block">{{ row.materialCode }}</small>
        </template>
      </el-table-column>
      <el-table-column label="库位 / 批次" min-width="145">
        <template #default="{ row }">
          {{ row.locationName || '默认库位' }}
          <small class="muted block">{{ row.batchNo || '无批次' }}</small>
        </template>
      </el-table-column>
      <el-table-column label="账面数量" width="105" align="right">
        <template #default="{ row }">{{ quantity(row.bookQuantity) }}</template>
      </el-table-column>
      <el-table-column label="实盘数量" width="145">
        <template #default="{ row }">
          <el-input-number
            v-if="checkDetail.status === 'DRAFT'"
            :model-value="row.actualQuantity"
            :min="0"
            :precision="4"
            controls-position="right"
            style="width: 100%"
            @update:model-value="onCheckActualChanged(row, $event)"
          />
          <span v-else>{{ quantity(row.actualQuantity) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="差异" width="105" align="right">
        <template #default="{ row }">
          <strong
            :class="{
              'warehouse-positive': Number(row.differenceQuantity || 0) > 0,
              'warehouse-negative': Number(row.differenceQuantity || 0) < 0,
            }"
          >
            {{ signedQuantity(row.differenceQuantity) }}
          </strong>
        </template>
      </el-table-column>
      <el-table-column label="盘点结论" width="95" align="center">
        <template #default="{ row }">
          <el-tag :type="checkResultType(row.resultType)" size="small">
            {{ checkResultLabel(row.resultType) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="备注" min-width="130">
        <template #default="{ row }">
          <el-input
            v-if="checkDetail.status === 'DRAFT'"
            v-model="row.remark"
            placeholder="可选"
          />
          <span v-else>{{ row.remark || '—' }}</span>
        </template>
      </el-table-column>
    </el-table>
    <template #footer>
      <el-button @click="checkInputVisible = false">关闭</el-button>
      <template v-if="checkDetail?.status === 'DRAFT' && can('warehouse:check')">
        <el-button :loading="saving" @click="saveCheckInput(false)">仅保存</el-button>
        <el-button type="primary" :loading="saving" @click="saveCheckInput(true)">
          提交审核
        </el-button>
      </template>
    </template>
  </el-dialog>

  <el-dialog
    v-model="locationVisible"
    :title="editingLocationId ? '编辑库位' : '新增库位'"
    width="min(820px, 96vw)"
    destroy-on-close
    append-to-body
  >
    <p class="erp-quick-note warehouse-dialog-note">
      同一仓库内库位编码不可重复。已存在库存记录的库位不能直接变更所属仓库。
    </p>
    <div class="form-grid">
      <el-form-item label="所属仓库" required>
        <el-select v-model="locationForm.warehouseId" filterable style="width: 100%">
          <el-option
            v-for="warehouse in warehouses"
            :key="warehouse.id"
            :label="warehouseLabel(warehouse)"
            :value="warehouse.id"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="locationForm.status" style="width: 100%">
          <el-option label="启用" :value="1" />
          <el-option label="停用" :value="0" />
        </el-select>
      </el-form-item>
      <el-form-item label="库位编码" required>
        <el-input v-model="locationForm.locationCode" placeholder="例如 A-01-01" />
      </el-form-item>
      <el-form-item label="库位名称" required>
        <el-input v-model="locationForm.locationName" placeholder="例如 阳极箔库位" />
      </el-form-item>
    </div>
    <div class="form-grid form-grid-3">
      <el-form-item label="库区">
        <el-input v-model="locationForm.zoneCode" maxlength="16" placeholder="A" />
      </el-form-item>
      <el-form-item label="巷道">
        <el-input v-model="locationForm.aisleNo" maxlength="16" placeholder="03" />
      </el-form-item>
      <el-form-item label="货架">
        <el-input v-model="locationForm.rackNo" maxlength="16" placeholder="05" />
      </el-form-item>
      <el-form-item label="层">
        <el-input v-model="locationForm.levelNo" maxlength="16" placeholder="03" />
      </el-form-item>
      <el-form-item label="位">
        <el-input v-model="locationForm.binNo" maxlength="16" placeholder="09" />
      </el-form-item>
      <el-form-item label="管控等级">
        <el-select v-model="locationForm.controlLevel" style="width: 100%">
          <el-option label="普通" value="NORMAL" />
          <el-option label="受控" value="CONTROLLED" />
          <el-option label="严格" value="STRICT" />
        </el-select>
      </el-form-item>
      <el-form-item label="温度下限（℃）">
        <el-input-number v-model="locationForm.temperatureMin" :precision="2" style="width: 100%" />
      </el-form-item>
      <el-form-item label="温度上限（℃）">
        <el-input-number v-model="locationForm.temperatureMax" :precision="2" style="width: 100%" />
      </el-form-item>
      <el-form-item label="湿度下限（%）">
        <el-input-number v-model="locationForm.humidityMin" :min="0" :max="100" :precision="2" style="width: 100%" />
      </el-form-item>
      <el-form-item label="湿度上限（%）">
        <el-input-number v-model="locationForm.humidityMax" :min="0" :max="100" :precision="2" style="width: 100%" />
      </el-form-item>
      <el-form-item label="容量上限">
        <el-input-number v-model="locationForm.capacityQuantity" :min="0" :precision="4" style="width: 100%" />
      </el-form-item>
      <el-form-item label="盘点周期">
        <el-select v-model="locationForm.inventoryCycle" clearable style="width: 100%">
          <el-option label="继承仓库" value="" />
          <el-option label="每日" value="DAILY" />
          <el-option label="每周" value="WEEKLY" />
          <el-option label="每月" value="MONTHLY" />
          <el-option label="每季度" value="QUARTERLY" />
        </el-select>
      </el-form-item>
    </div>
    <div class="form-grid form-grid-3">
      <el-form-item label="危化品">
        <el-switch v-model="locationForm.hazardousFlag" />
      </el-form-item>
      <el-form-item label="隔离库位">
        <el-switch v-model="locationForm.isolationFlag" />
      </el-form-item>
      <el-form-item label="需要上锁">
        <el-switch v-model="locationForm.lockRequiredFlag" />
      </el-form-item>
    </div>
    <template #footer>
      <el-button @click="locationVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitLocation">保存</el-button>
    </template>
  </el-dialog>

  <el-dialog
    v-model="freezeVisible"
    title="新建库存冻结"
    width="min(700px, 94vw)"
    destroy-on-close
    append-to-body
  >
    <p class="erp-quick-note warehouse-dialog-note">
      冻结会占用可用库存，不改变账面库存数量。冻结数量不得超过所选库存余额的可用量。
    </p>
    <div class="form-grid form-grid-3">
      <el-form-item label="库存余额" required class="warehouse-span-3">
        <el-select
          v-model="freezeForm.stockId"
          filterable
          remote
          reserve-keyword
          :remote-method="searchBalanceOptions"
          :loading="balanceOptionsLoading"
          placeholder="输入物料、仓库、库位或批次搜索"
          style="width: 100%"
          @change="onFreezeStockChanged"
        >
          <el-option
            v-for="stock in balanceOptions"
            :key="stock.id"
            :label="balanceLabel(stock)"
            :value="stock.id"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="冻结类型" required>
        <el-select v-model="freezeForm.freezeType" style="width: 100%">
          <el-option
            v-for="type in freezeTypes"
            :key="type.value"
            :label="type.label"
            :value="type.value"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="冻结数量" required>
        <el-input-number
          v-model="freezeForm.quantity"
          :min="0.0001"
          :max="Number(selectedFreezeStock?.availableQuantity || 0) || 0.0001"
          :precision="4"
          controls-position="right"
          style="width: 100%"
        />
      </el-form-item>
      <el-form-item label="来源单号">
        <el-input v-model="freezeForm.sourceNo" placeholder="IQC、质检或工单单号" />
      </el-form-item>
      <el-form-item label="当前可用量">
        <strong>{{ quantity(selectedFreezeStock?.availableQuantity) }}</strong>
      </el-form-item>
      <el-form-item label="备注" class="warehouse-span-2">
        <el-input v-model="freezeForm.remark" />
      </el-form-item>
    </div>
    <template #footer>
      <el-button @click="freezeVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitFreeze">确认冻结</el-button>
    </template>
  </el-dialog>

  <el-dialog
    v-model="unfreezeVisible"
    title="库存解冻"
    width="min(560px, 94vw)"
    append-to-body
  >
    <p v-if="unfreezeRecord" class="erp-quick-note warehouse-dialog-note">
      {{ materialName(unfreezeRecord) }} · {{ unfreezeRecord.warehouseName }} /
      {{ unfreezeRecord.locationName || '默认库位' }} · 当前冻结
      {{ quantity(unfreezeRecord.quantity) }}
    </p>
    <div class="form-grid">
      <el-form-item label="本次解冻数量" required>
        <el-input-number
          v-model="unfreezeForm.quantity"
          :min="0.0001"
          :max="Number(unfreezeRecord?.quantity || 0.0001)"
          :precision="4"
          controls-position="right"
          style="width: 100%"
        />
      </el-form-item>
      <el-form-item label="备注">
        <el-input v-model="unfreezeForm.remark" />
      </el-form-item>
    </div>
    <template #footer>
      <el-button @click="unfreezeVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitUnfreeze">确认解冻</el-button>
    </template>
  </el-dialog>

  <el-dialog
    v-model="adjustVisible"
    title="新建库存调整单"
    width="min(1060px, 94vw)"
    destroy-on-close
    append-to-body
  >
    <p class="erp-quick-note warehouse-dialog-note">
      调整数量可正可负：正数增加库存，负数扣减库存。保存后为草稿，确认记账时才更新库存。
    </p>
    <div class="form-grid form-grid-3">
      <el-form-item label="调整日期">
        <el-date-picker
          v-model="adjustForm.adjustDate"
          value-format="YYYY-MM-DD"
          style="width: 100%"
        />
      </el-form-item>
      <el-form-item label="备注" class="warehouse-span-2">
        <el-input v-model="adjustForm.remark" placeholder="说明调整原因" />
      </el-form-item>
    </div>
    <div class="warehouse-lines-head">
      <div>
        <strong>调整明细</strong>
        <span>盘点差异由盘点审核自动生成，本入口用于其他经批准的人工调整。</span>
      </div>
      <el-button size="small" @click="addAdjustLine">添加一行</el-button>
    </div>
    <el-table :data="adjustForm.items" size="small" class="warehouse-line-table">
      <el-table-column label="物料" min-width="190">
        <template #default="{ row }">
          <el-select v-model="row.materialId" filterable placeholder="选择物料" style="width: 100%">
            <el-option
              v-for="material in materials"
              :key="material.id"
              :label="materialLabel(material)"
              :value="material.id"
            />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="仓库" width="135">
        <template #default="{ row }">
          <el-select
            v-model="row.warehouseId"
            filterable
            placeholder="选择仓库"
            style="width: 100%"
            @change="row.locationId = null"
          >
            <el-option
              v-for="warehouse in warehouses"
              :key="warehouse.id"
              :label="warehouseLabel(warehouse)"
              :value="warehouse.id"
            />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="库位" width="130">
        <template #default="{ row }">
          <el-select
            v-model="row.locationId"
            clearable
            placeholder="默认库位"
            style="width: 100%"
          >
            <el-option
              v-for="location in locationsFor(row.warehouseId)"
              :key="location.id"
              :label="location.locationName"
              :value="location.id"
            />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="批次" width="115">
        <template #default="{ row }">
          <el-input v-model="row.batchNo" placeholder="可选" />
        </template>
      </el-table-column>
      <el-table-column label="调整数量" width="135">
        <template #default="{ row }">
          <el-input-number
            v-model="row.quantity"
            :precision="4"
            controls-position="right"
            style="width: 100%"
          />
        </template>
      </el-table-column>
      <el-table-column label="单位成本" width="120">
        <template #default="{ row }">
          <el-input-number
            v-model="row.unitCost"
            :min="0"
            :precision="4"
            controls-position="right"
            style="width: 100%"
          />
        </template>
      </el-table-column>
      <el-table-column label="备注" min-width="110">
        <template #default="{ row }">
          <el-input v-model="row.remark" />
        </template>
      </el-table-column>
      <el-table-column width="58" fixed="right">
        <template #default="{ $index }">
          <el-button link type="danger" @click="removeAdjustLine($index)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <template #footer>
      <el-button @click="adjustVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitAdjustment">
        保存草稿
      </el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.warehouse-tabs > .el-tabs__header {
  overflow-x: auto;
}

.warehouse-search {
  max-width: 340px;
}

.warehouse-section-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
}

.warehouse-table-meta {
  margin-bottom: 12px;
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 18px;
}

.warehouse-table-meta h3 {
  margin: 0 0 4px;
  color: #173d61;
  font-family: Georgia, "Songti SC", serif;
  font-size: 20px;
  font-weight: 500;
}

.warehouse-table-meta span {
  color: #7b90a3;
  font-size: 11px;
}

.warehouse-table-meta > span {
  flex: 0 0 auto;
}

.warehouse-dialog-note {
  margin: 0 0 16px;
}

.warehouse-lines-head {
  margin: 18px 0 10px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.warehouse-lines-head strong,
.warehouse-lines-head span {
  display: block;
}

.warehouse-lines-head strong {
  color: #214d73;
  font-size: 13px;
}

.warehouse-lines-head span {
  margin-top: 3px;
  color: #7b90a3;
  font-size: 11px;
}

.warehouse-line-table {
  border: 1px solid #e3ecf5;
}

.warehouse-check-summary {
  margin-bottom: 14px;
  padding: 12px 14px;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 18px;
  border: 1px solid #dfeaf4;
  border-radius: 12px;
  background: #f7fbfe;
  color: #60788d;
  font-size: 12px;
}

.warehouse-unit-totals,
.warehouse-dialog-unit-totals {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.warehouse-dialog-unit-totals {
  margin: -4px 0 14px;
}

.warehouse-positive {
  color: #18835b;
}

.warehouse-negative {
  color: #c24747;
}

.warehouse-span-2 {
  grid-column: span 2;
}

.warehouse-span-3 {
  grid-column: span 3;
}

.muted.block {
  display: block;
}

@media (max-width: 860px) {
  .warehouse-search {
    max-width: none;
    width: 100%;
  }

  .warehouse-section-actions {
    width: 100%;
    justify-content: flex-start;
  }

  .warehouse-table-meta {
    align-items: flex-start;
    flex-direction: column;
  }

  .warehouse-span-2,
  .warehouse-span-3 {
    grid-column: auto;
  }
}
</style>
