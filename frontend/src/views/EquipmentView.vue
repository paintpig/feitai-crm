<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'
import { can } from '../auth'
import TablePagination from '../components/TablePagination.vue'
import { money, pageFrom, quantity } from '../utils/erp'

const loading = ref(false)
const saving = ref(false)
const activeTab = ref('overview')
const spareTab = ref('parts')

const summary = ref({})
const references = ref({
  workshops: [],
  lines: [],
  shifts: [],
  warehouses: [],
  locations: [],
  departments: [],
  suppliers: [],
  equipmentOptions: [],
  sparePartOptions: [],
  attentionDevices: [],
  openDowntimeOptions: [],
  maintenanceOptions: [],
})
const checkTemplates = ref([])

function pageState() {
  return {
    page: 1,
    pageSize: 20,
    total: 0,
    keyword: '',
    items: [],
  }
}

const pages = reactive({
  devices: pageState(),
  checks: pageState(),
  downtimes: pageState(),
  maintenances: pageState(),
  spareParts: pageState(),
  spareInventory: pageState(),
  spareInbounds: pageState(),
  spareIssues: pageState(),
})

const devices = computed(() => pages.devices.items)
const checks = computed(() => pages.checks.items)
const downtimes = computed(() => pages.downtimes.items)
const maintenances = computed(() => pages.maintenances.items)
const spareParts = computed(() => pages.spareParts.items)
const spareInventory = computed(() => pages.spareInventory.items)
const spareInbounds = computed(() => pages.spareInbounds.items)
const spareIssues = computed(() => pages.spareIssues.items)

const activeListKey = computed(() => {
  if (activeTab.value === 'devices') return 'devices'
  if (activeTab.value === 'inspections') return 'checks'
  if (activeTab.value === 'downtime') return 'downtimes'
  if (activeTab.value === 'maintenance') return 'maintenances'
  if (activeTab.value === 'spares') {
    return {
      parts: 'spareParts',
      inventory: 'spareInventory',
      inbounds: 'spareInbounds',
      issues: 'spareIssues',
    }[spareTab.value]
  }
  return null
})

const activePage = computed(() => (
  activeListKey.value ? pages[activeListKey.value] : null
))

const activeKeyword = computed({
  get: () => activePage.value?.keyword || '',
  set: (value) => {
    if (!activePage.value) return
    activePage.value.keyword = value
    activePage.value.page = 1
  },
})

const deviceVisible = ref(false)
const editingDeviceId = ref(null)
const downtimeVisible = ref(false)
const maintenanceVisible = ref(false)
const completeVisible = ref(false)
const completingMaintenanceId = ref(null)
const sparePartVisible = ref(false)
const editingSparePartId = ref(null)
const inboundVisible = ref(false)
const issueVisible = ref(false)

const deviceForm = reactive(defaultDeviceForm())
const checkForm = reactive(defaultCheckForm())
const downtimeForm = reactive(defaultDowntimeForm())
const maintenanceForm = reactive(defaultMaintenanceForm())
const completeForm = reactive(defaultCompleteForm())
const sparePartForm = reactive(defaultSparePartForm())
const inboundForm = reactive(defaultInboundForm())
const issueForm = reactive(defaultIssueForm())

const selectedCheckDevice = computed(
  () => references.value.equipmentOptions.find(
    (row) => Number(row.id) === Number(checkForm.equipmentId),
  ) || null,
)

const normalRate = computed(() => {
  const total = Number(summary.value.totalDevices || 0)
  if (!total) return 0
  return Math.round((Number(summary.value.normalDevices || 0) / total) * 100)
})

const statusText = {
  DRAFT: '草稿',
  POSTED: '已过账',
  SOLD: '已领用',
  CANCELLED: '已作废',
  REVERSED: '已退回',
  PENDING: '待执行',
  IN_PROGRESS: '执行中',
  COMPLETED: '已完成',
  OPEN: '停机中',
  CLOSED: '已恢复',
  CONFIRMED: '已确认',
}

const downtimeTypeText = {
  FAULT: '故障停机',
  MAINTENANCE: '计划保养',
  CHANGEOVER: '换型',
  WAITING_MATERIAL: '待料',
  OTHER: '其他',
}

const maintenanceTypeText = {
  PERIODIC: '定期保养',
  FAULT: '故障维修',
  INSPECTION: '点检异常维修',
  OVERHAUL: '大修',
}

const spareTypeText = {
  MECHANICAL: '机械件',
  ELECTRICAL: '电气件',
  WEAR: '易损件',
  CONSUMABLE: '油品耗材',
  TOOLING: '工装夹具',
}

function today() {
  const date = new Date()
  date.setMinutes(date.getMinutes() - date.getTimezoneOffset())
  return date.toISOString().slice(0, 10)
}

function nowText() {
  const date = new Date()
  date.setMinutes(date.getMinutes() - date.getTimezoneOffset())
  return date.toISOString().slice(0, 19).replace('T', ' ')
}

function defaultDeviceForm() {
  return {
    equipmentCode: '',
    equipmentName: '',
    equipmentType: '',
    specification: '',
    manufacturer: '',
    purchaseDate: today(),
    maintenanceCycleDays: 30,
    managerName: '',
    workshopId: null,
    lineId: null,
    status: 1,
    remark: '',
  }
}

function defaultCheckForm() {
  return {
    equipmentId: null,
    checkDate: today(),
    checker: '',
    autoCreateOrder: true,
    remark: '',
    items: [],
  }
}

function defaultDowntimeForm() {
  return {
    equipmentId: null,
    lineId: null,
    shiftId: null,
    downtimeType: 'FAULT',
    startedAt: nowText(),
    reason: '',
    handler: '',
  }
}

function defaultMaintenanceForm() {
  return {
    equipmentId: null,
    downtimeId: null,
    maintenanceType: 'PERIODIC',
    planStartTime: nowText(),
    planEndTime: '',
    content: '',
    maintainer: '',
    remark: '',
  }
}

function defaultCompleteForm() {
  return {
    checker: '',
    result: 'PASS',
    costAmount: 0,
    content: '',
    remark: '',
  }
}

function defaultSparePartForm() {
  return {
    partCode: '',
    partName: '',
    spareType: 'MECHANICAL',
    equipmentType: '',
    specification: '',
    unitCode: 'PCS',
    brand: '',
    supplierId: null,
    safetyStock: 0,
    referencePrice: 0,
    status: 1,
    remark: '',
  }
}

function defaultInboundLine() {
  return {
    sparePartId: null,
    warehouseId: references.value.warehouses?.[0]?.id || null,
    locationId: null,
    quantity: 1,
    unitCost: 0,
    remark: '',
  }
}

function defaultInboundForm() {
  return {
    inboundDate: today(),
    sourceType: 'PURCHASE',
    supplierId: null,
    sourceNo: '',
    remark: '',
    items: [defaultInboundLine()],
  }
}

function defaultIssueLine() {
  return {
    sparePartId: null,
    warehouseId: references.value.warehouses?.[0]?.id || null,
    quantity: 1,
    remark: '',
  }
}

function defaultIssueForm() {
  return {
    equipmentId: null,
    maintenanceId: null,
    departmentId: null,
    issueDate: today(),
    requester: '',
    remark: '',
    items: [defaultIssueLine()],
  }
}

function resetReactive(target, source) {
  Object.keys(target).forEach((key) => delete target[key])
  Object.assign(target, source)
}

function statusLabel(status) {
  return statusText[status] || status || '—'
}

function statusType(status) {
  return {
    DRAFT: 'info',
    POSTED: 'success',
    CONFIRMED: 'success',
    COMPLETED: 'success',
    CLOSED: 'success',
    PENDING: 'warning',
    IN_PROGRESS: 'warning',
    OPEN: 'danger',
    CANCELLED: 'danger',
    REVERSED: 'warning',
  }[status] || 'info'
}

function deviceStatusType(status) {
  return { 1: 'success', 2: 'warning', 3: 'danger', 4: 'info' }[Number(status)] || 'info'
}

function formatDateTime(value) {
  if (!value) return '—'
  return String(value).replace('T', ' ').slice(0, 16)
}

function lineWorkshopId(lineId) {
  return references.value.lines.find((line) => Number(line.id) === Number(lineId))?.workshopId
}

function locationsFor(warehouseId) {
  return references.value.locations.filter(
    (location) => Number(location.warehouseId) === Number(warehouseId),
  )
}

function partById(id) {
  return references.value.sparePartOptions.find(
    (part) => Number(part.id) === Number(id),
  )
}

function deviceById(id) {
  return references.value.equipmentOptions.find(
    (device) => Number(device.id) === Number(id),
  )
}

const tableConfigs = {
  devices: { path: 'devices' },
  checks: { path: 'checks' },
  downtimes: { path: 'downtimes' },
  maintenances: { path: 'maintenances' },
  spareParts: { path: 'spare-parts' },
  spareInventory: { path: 'spare-inventory' },
  spareInbounds: { path: 'spare-inbounds' },
  spareIssues: { path: 'spare-issues' },
}

function tableQuery(state) {
  const params = new URLSearchParams({
    page: String(state.page),
    pageSize: String(state.pageSize),
  })
  if (state.keyword.trim()) params.set('keyword', state.keyword.trim())
  return params.toString()
}

async function loadBaseData() {
  const [summaryResult, referenceResult] = await Promise.all([
    api.get('/erp/equipment/summary'),
    api.get('/erp/equipment/references'),
  ])
  summary.value = summaryResult || {}
  references.value = {
    ...references.value,
    ...(referenceResult || {}),
  }
}

async function fetchTable(key) {
  const state = pages[key]
  const config = tableConfigs[key]
  const result = pageFrom(
    await api.get(`/erp/equipment/${config.path}?${tableQuery(state)}`),
  )
  state.items = result.items
  state.total = result.total
  state.page = result.page
  state.pageSize = result.pageSize
}

async function load() {
  loading.value = true
  try {
    const tableKey = activeListKey.value
    await Promise.all([
      loadBaseData(),
      tableKey ? fetchTable(tableKey) : Promise.resolve(),
    ])
  } catch (error) {
    ElMessage.error(error.message || '设备数据加载失败')
  } finally {
    loading.value = false
  }
}

async function loadTable(key) {
  loading.value = true
  try {
    await fetchTable(key)
  } catch (error) {
    ElMessage.error(error.message || '设备数据加载失败')
  } finally {
    loading.value = false
  }
}

async function searchCurrent() {
  const tableKey = activeListKey.value
  if (tableKey) await loadTable(tableKey)
}

async function changePage(key, value) {
  pages[key].page = value.page
  pages[key].pageSize = value.pageSize
  await loadTable(key)
}

function openDevice(row = null) {
  editingDeviceId.value = row?.id || null
  resetReactive(
    deviceForm,
    row
      ? {
          equipmentCode: row.equipmentCode,
          equipmentName: row.equipmentName,
          equipmentType: row.equipmentType || '',
          specification: row.specification || '',
          manufacturer: row.manufacturer || '',
          purchaseDate: row.purchaseDate || '',
          maintenanceCycleDays: row.maintenanceCycleDays || 30,
          managerName: row.managerName || '',
          workshopId: row.workshopId || null,
          lineId: row.lineId || null,
          status: row.status,
          remark: row.remark || '',
        }
      : defaultDeviceForm(),
  )
  deviceVisible.value = true
}

async function submitDevice() {
  saving.value = true
  try {
    if (editingDeviceId.value) {
      await api.put(`/erp/equipment/devices/${editingDeviceId.value}`, deviceForm)
    } else {
      await api.post('/erp/equipment/devices', deviceForm)
      pages.devices.page = 1
    }
    ElMessage.success('设备档案已保存')
    deviceVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message || '设备保存失败')
  } finally {
    saving.value = false
  }
}

async function changeCheckDevice() {
  const device = selectedCheckDevice.value
  checkForm.checker = device?.managerName || ''
  checkForm.items = []
  if (!checkForm.equipmentId) return
  try {
    const rows = await api.get(`/erp/equipment/check-templates?equipmentId=${checkForm.equipmentId}`)
    checkTemplates.value = rows || []
    checkForm.items = (rows || []).map((item) => ({
      templateId: item.id,
      itemName: item.itemName,
      checkMethod: item.checkMethod,
      result: 'OK',
      abnormalDescription: '',
    }))
  } catch (error) {
    ElMessage.error(error.message || '点检模板加载失败')
  }
}

async function submitCheck() {
  saving.value = true
  try {
    await api.post('/erp/equipment/checks', checkForm)
    pages.checks.page = 1
    ElMessage.success('点检结果已保存，NG 项目已按配置生成停机与维修任务')
    resetReactive(checkForm, defaultCheckForm())
    await load()
  } catch (error) {
    ElMessage.error(error.message || '点检提交失败')
  } finally {
    saving.value = false
  }
}

function openDowntime() {
  resetReactive(downtimeForm, defaultDowntimeForm())
  downtimeVisible.value = true
}

function syncDowntimeLine() {
  downtimeForm.lineId = deviceById(downtimeForm.equipmentId)?.lineId || null
}

async function submitDowntime() {
  saving.value = true
  try {
    await api.post('/erp/equipment/downtimes', downtimeForm)
    pages.downtimes.page = 1
    ElMessage.success('停机记录已创建')
    downtimeVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message || '停机记录创建失败')
  } finally {
    saving.value = false
  }
}

async function closeDowntime(row) {
  try {
    await ElMessageBox.confirm(`确认设备 ${row.equipmentCode} 已恢复运行？`, '结束停机')
    await api.post(`/erp/equipment/downtimes/${row.id}/close`)
    ElMessage.success('停机已结束')
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error(error.message || '操作失败')
    }
  }
}

async function cancelDowntime(row) {
  try {
    await ElMessageBox.confirm('作废后不会计入停机统计，是否继续？', '作废停机记录')
    await api.post(`/erp/equipment/downtimes/${row.id}/cancel`)
    ElMessage.success('停机记录已作废')
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error(error.message || '操作失败')
    }
  }
}

function openMaintenance() {
  resetReactive(maintenanceForm, defaultMaintenanceForm())
  maintenanceVisible.value = true
}

function syncMaintenanceDowntime() {
  const open = references.value.openDowntimeOptions.find(
    (row) => Number(row.equipmentId) === Number(maintenanceForm.equipmentId),
  )
  maintenanceForm.downtimeId = open?.id || null
}

async function submitMaintenance() {
  saving.value = true
  try {
    await api.post('/erp/equipment/maintenances', maintenanceForm)
    pages.maintenances.page = 1
    ElMessage.success('维保工单已创建')
    maintenanceVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message || '维保工单创建失败')
  } finally {
    saving.value = false
  }
}

async function startMaintenance(row) {
  try {
    await api.post(`/erp/equipment/maintenances/${row.id}/start`)
    ElMessage.success('维保工单已开始执行')
    await load()
  } catch (error) {
    ElMessage.error(error.message || '操作失败')
  }
}

function openComplete(row) {
  completingMaintenanceId.value = row.id
  resetReactive(completeForm, {
    ...defaultCompleteForm(),
    checker: row.checker || '',
    costAmount: Number(row.costAmount || 0),
  })
  completeVisible.value = true
}

async function submitComplete() {
  saving.value = true
  try {
    await api.post(
      `/erp/equipment/maintenances/${completingMaintenanceId.value}/complete`,
      completeForm,
    )
    ElMessage.success('维保验收已完成')
    completeVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message || '维保验收失败')
  } finally {
    saving.value = false
  }
}

async function cancelMaintenance(row) {
  try {
    await ElMessageBox.confirm('确认作废该维保工单？', '作废维保工单')
    await api.post(`/erp/equipment/maintenances/${row.id}/cancel`)
    ElMessage.success('维保工单已作废')
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error(error.message || '操作失败')
    }
  }
}

function openSparePart(row = null) {
  editingSparePartId.value = row?.id || null
  resetReactive(
    sparePartForm,
    row
      ? {
          partCode: row.partCode,
          partName: row.partName,
          spareType: row.spareType || 'MECHANICAL',
          equipmentType: row.equipmentType || '',
          specification: row.specification || '',
          unitCode: row.unitCode || 'PCS',
          brand: row.brand || '',
          supplierId: row.supplierId || null,
          safetyStock: Number(row.safetyStock || 0),
          referencePrice: Number(row.referencePrice || 0),
          status: row.status,
          remark: row.remark || '',
        }
      : defaultSparePartForm(),
  )
  sparePartVisible.value = true
}

async function submitSparePart() {
  saving.value = true
  try {
    if (editingSparePartId.value) {
      await api.put(`/erp/equipment/spare-parts/${editingSparePartId.value}`, sparePartForm)
    } else {
      await api.post('/erp/equipment/spare-parts', sparePartForm)
      pages.spareParts.page = 1
    }
    ElMessage.success('备件档案已保存')
    sparePartVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message || '备件保存失败')
  } finally {
    saving.value = false
  }
}

function openInbound() {
  resetReactive(inboundForm, defaultInboundForm())
  inboundVisible.value = true
}

function addInboundLine() {
  inboundForm.items.push(defaultInboundLine())
}

function removeInboundLine(index) {
  if (inboundForm.items.length === 1) return
  inboundForm.items.splice(index, 1)
}

function syncInboundPart(line) {
  const part = partById(line.sparePartId)
  line.unitCost = Number(part?.referencePrice || 0)
}

async function submitInbound() {
  saving.value = true
  try {
    await api.post('/erp/equipment/spare-inbounds', inboundForm)
    pages.spareInbounds.page = 1
    ElMessage.success('备件入库单已保存为草稿')
    inboundVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message || '备件入库单创建失败')
  } finally {
    saving.value = false
  }
}

async function postInbound(row) {
  try {
    await ElMessageBox.confirm('过账后将增加统一库存并写入库存流水，是否继续？', '备件入库过账')
    await api.post(`/erp/equipment/spare-inbounds/${row.id}/post`)
    ElMessage.success('备件已入库')
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error(error.message || '入库过账失败')
    }
  }
}

async function cancelInbound(row) {
  try {
    await api.post(`/erp/equipment/spare-inbounds/${row.id}/cancel`)
    ElMessage.success('入库单已作废')
    await load()
  } catch (error) {
    ElMessage.error(error.message || '操作失败')
  }
}

function openIssue() {
  resetReactive(issueForm, defaultIssueForm())
  issueVisible.value = true
}

function addIssueLine() {
  issueForm.items.push(defaultIssueLine())
}

function removeIssueLine(index) {
  if (issueForm.items.length === 1) return
  issueForm.items.splice(index, 1)
}

async function submitIssue() {
  saving.value = true
  try {
    await api.post('/erp/equipment/spare-issues', issueForm)
    pages.spareIssues.page = 1
    ElMessage.success('备件领用单已保存为草稿')
    issueVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message || '备件领用单创建失败')
  } finally {
    saving.value = false
  }
}

async function postIssue(row) {
  try {
    await ElMessageBox.confirm(
      '过账后将从统一库存按 FIFO 扣减，并归集到关联维保工单，是否继续？',
      '备件领用过账',
    )
    await api.post(`/erp/equipment/spare-issues/${row.id}/post`)
    ElMessage.success('备件领用已过账')
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error(error.message || '领用过账失败')
    }
  }
}

async function reverseIssue(row) {
  try {
    await ElMessageBox.confirm('退回后将把本次领用数量全部回补统一库存，是否继续？', '领用退回')
    await api.post(`/erp/equipment/spare-issues/${row.id}/reverse`)
    ElMessage.success('备件领用已退回')
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error(error.message || '领用退回失败')
    }
  }
}

async function cancelIssue(row) {
  try {
    await api.post(`/erp/equipment/spare-issues/${row.id}/cancel`)
    ElMessage.success('领用单已作废')
    await load()
  } catch (error) {
    ElMessage.error(error.message || '操作失败')
  }
}

watch([activeTab, spareTab], load)
onMounted(load)
</script>

<template>
  <div v-loading="loading">
    <section class="erp-hero">
      <div>
        <p class="page-kicker">EQUIPMENT RELIABILITY · MAINTENANCE AND SPARES</p>
        <h2>设备全生命周期与维修备件一体化管理</h2>
        <p>
          设备档案连接生产产线，点检异常可直接形成停机与维修闭环；备件领用复用统一库存和库存流水，
          维修成本自动归集，为后续 OEE 分析保留可靠的停机基础数据。
        </p>
      </div>
      <div class="erp-hero-mark">设</div>
    </section>

    <section class="erp-summary-grid">
      <article class="erp-summary-card">
        <span>设备正常率</span>
        <strong>{{ normalRate }}%</strong>
        <small>{{ summary.normalDevices || 0 }} / {{ summary.totalDevices || 0 }} 台正常</small>
      </article>
      <article class="erp-summary-card">
        <span>当前停机</span>
        <strong>{{ summary.openDowntime || 0 }}</strong>
        <small>本月累计 {{ quantity(summary.downtimeMinutesMonth / 60) }} 小时</small>
      </article>
      <article class="erp-summary-card">
        <span>维保任务</span>
        <strong>{{ summary.pendingMaintenance || 0 }}</strong>
        <small>{{ summary.overdueMaintenance || 0 }} 台设备已到保养期</small>
      </article>
      <article class="erp-summary-card">
        <span>备件预警</span>
        <strong>{{ summary.lowSpareParts || 0 }}</strong>
        <small>低于安全库存的备件</small>
      </article>
    </section>

    <section class="panel erp-panel">
      <el-tabs v-model="activeTab" class="erp-tabs equipment-tabs">
        <el-tab-pane label="设备看板" name="overview" />
        <el-tab-pane label="设备台账" name="devices" />
        <el-tab-pane label="点检管理" name="inspections" />
        <el-tab-pane label="停机管理" name="downtime" />
        <el-tab-pane label="维保工单" name="maintenance" />
        <el-tab-pane label="备件管理" name="spares" />
      </el-tabs>

      <div class="erp-panel-body">
        <div class="erp-filter-bar">
          <div class="toolbar">
            <el-input
              v-model="activeKeyword"
              clearable
              class="equipment-search"
              :disabled="!activePage"
              placeholder="输入编号、名称、类型、人员或状态后回车搜索"
              @keyup.enter="searchCurrent"
              @clear="searchCurrent"
            />
          </div>
          <div class="equipment-actions">
            <el-button @click="load">刷新</el-button>
            <el-button
              v-if="can('equipment:device') && activeTab === 'devices'"
              type="primary"
              @click="openDevice()"
            >
              新增设备
            </el-button>
            <el-button
              v-if="can('equipment:downtime') && activeTab === 'downtime'"
              type="primary"
              @click="openDowntime"
            >
              登记停机
            </el-button>
            <el-button
              v-if="can('equipment:maintenance') && activeTab === 'maintenance'"
              type="primary"
              @click="openMaintenance"
            >
              新建维保工单
            </el-button>
            <el-button
              v-if="can('equipment:spare-part') && activeTab === 'spares' && spareTab === 'parts'"
              type="primary"
              @click="openSparePart()"
            >
              新增备件
            </el-button>
            <el-button
              v-if="
                can('equipment:spare-inbound') &&
                  activeTab === 'spares' &&
                  spareTab === 'inbounds'
              "
              type="primary"
              @click="openInbound"
            >
              新建入库单
            </el-button>
            <el-button
              v-if="
                can('equipment:spare-issue') &&
                  activeTab === 'spares' &&
                  spareTab === 'issues'
              "
              type="primary"
              @click="openIssue"
            >
              新建领用单
            </el-button>
          </div>
        </div>

        <template v-if="activeTab === 'overview'">
          <div class="equipment-overview">
            <article class="equipment-focus-card">
              <span>设备状态分布</span>
              <div class="equipment-status-line">
                <strong>{{ summary.normalDevices || 0 }}</strong>
                <small>正常</small>
              </div>
              <div class="equipment-status-line maintenance">
                <strong>{{ summary.maintenanceDevices || 0 }}</strong>
                <small>维修中</small>
              </div>
              <div class="equipment-status-line stopped">
                <strong>{{ summary.stoppedDevices || 0 }}</strong>
                <small>停机</small>
              </div>
            </article>
            <article class="equipment-list-card">
              <div class="equipment-section-head">
                <div>
                  <h3>需要关注的设备</h3>
                  <span>已到保养期或当前停机</span>
                </div>
                <el-tag type="warning" effect="plain">{{ summary.checkNgCountMonth || 0 }} 个本月NG项目</el-tag>
              </div>
              <el-table :data="references.attentionDevices">
                <el-table-column prop="equipmentCode" label="设备编码" width="120" />
                <el-table-column prop="equipmentName" label="设备名称" min-width="150" />
                <el-table-column prop="lineName" label="产线" min-width="130" />
                <el-table-column label="状态" width="90">
                  <template #default="{ row }">
                    <el-tag size="small" :type="deviceStatusType(row.status)">{{ row.statusName }}</el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="到期" width="120">
                  <template #default="{ row }">
                    <span :class="{ 'equipment-overdue': row.overdue }">
                      {{ row.nextMaintenanceDate || '—' }}
                    </span>
                  </template>
                </el-table-column>
              </el-table>
            </article>
          </div>
        </template>

        <template v-if="activeTab === 'devices'">
          <div class="equipment-section-head">
            <div>
              <h3>设备台账</h3>
              <span>设备编码、产线、型号、责任人和保养周期</span>
            </div>
            <span>{{ pages.devices.total }} 台</span>
          </div>
          <el-table :data="devices">
            <el-table-column prop="equipmentCode" label="设备编码" width="130">
              <template #default="{ row }"><span class="document-no">{{ row.equipmentCode }}</span></template>
            </el-table-column>
            <el-table-column prop="equipmentName" label="设备名称" min-width="150" />
            <el-table-column prop="equipmentType" label="类型" width="115" />
            <el-table-column prop="lineName" label="所属产线" min-width="140" />
            <el-table-column prop="specification" label="型号规格" min-width="130" />
            <el-table-column prop="managerName" label="责任人" width="100" />
            <el-table-column prop="maintenanceCycleDays" label="周期" width="80" align="right">
              <template #default="{ row }">{{ row.maintenanceCycleDays }} 天</template>
            </el-table-column>
            <el-table-column label="下次保养" width="120">
              <template #default="{ row }">
                <span :class="{ 'equipment-overdue': row.overdue }">{{ row.nextMaintenanceDate }}</span>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="90" align="center">
              <template #default="{ row }">
                <el-tag size="small" :type="deviceStatusType(row.status)">{{ row.statusName }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column v-if="can('equipment:device')" label="操作" width="90" align="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openDevice(row)">编辑</el-button>
              </template>
            </el-table-column>
          </el-table>
          <TablePagination
            :page="pages.devices.page"
            :page-size="pages.devices.pageSize"
            :total="pages.devices.total"
            @change="changePage('devices', $event)"
          />
        </template>

        <template v-if="activeTab === 'inspections'">
          <div class="equipment-form-card">
            <div class="equipment-section-head">
              <div>
                <h3>执行设备点检</h3>
                <span>选择设备后自动带出该类型点检模板；NG 项目可自动触发停机和维修</span>
              </div>
            </div>
            <div class="form-grid form-grid-3">
              <el-form-item label="设备" required>
                <el-select v-model="checkForm.equipmentId" filterable @change="changeCheckDevice">
                  <el-option
                    v-for="device in references.equipmentOptions"
                    :key="device.id"
                    :label="`${device.equipmentCode} · ${device.equipmentName}`"
                    :value="device.id"
                  />
                </el-select>
              </el-form-item>
              <el-form-item label="点检日期" required>
                <el-date-picker v-model="checkForm.checkDate" type="date" value-format="YYYY-MM-DD" />
              </el-form-item>
              <el-form-item label="点检人">
                <el-input v-model="checkForm.checker" placeholder="默认当前登录人" />
              </el-form-item>
              <el-form-item label="异常自动开单">
                <el-switch v-model="checkForm.autoCreateOrder" />
              </el-form-item>
              <el-form-item label="备注" class="equipment-span-2">
                <el-input v-model="checkForm.remark" />
              </el-form-item>
            </div>
            <el-table :data="checkForm.items" size="small" class="equipment-line-table">
              <el-table-column type="index" label="#" width="50" />
              <el-table-column prop="itemName" label="点检项目" min-width="170" />
              <el-table-column prop="checkMethod" label="点检方法" width="130" />
              <el-table-column label="结果" width="150">
                <template #default="{ row }">
                  <el-radio-group v-model="row.result" size="small">
                    <el-radio-button label="OK">OK</el-radio-button>
                    <el-radio-button label="NG">NG</el-radio-button>
                  </el-radio-group>
                </template>
              </el-table-column>
              <el-table-column label="异常描述" min-width="230">
                <template #default="{ row }">
                  <el-input
                    v-model="row.abnormalDescription"
                    :disabled="row.result !== 'NG'"
                    placeholder="NG 必填"
                  />
                </template>
              </el-table-column>
            </el-table>
            <div class="equipment-submit-row">
              <span>已加载 {{ checkTemplates.length || checkForm.items.length }} 个模板项目</span>
              <el-button
                v-if="can('equipment:check')"
                type="primary"
                :loading="saving"
                :disabled="!checkForm.equipmentId || !checkForm.items.length"
                @click="submitCheck"
              >
                提交点检
              </el-button>
            </div>
          </div>
          <div class="equipment-section-head">
            <div><h3>点检月报</h3><span>点检确认和 NG 闭环结果</span></div>
            <span>{{ pages.checks.total }} 条</span>
          </div>
          <el-table :data="checks">
            <el-table-column prop="checkNo" label="点检单号" min-width="185">
              <template #default="{ row }"><span class="document-no">{{ row.checkNo }}</span></template>
            </el-table-column>
            <el-table-column prop="checkMonth" label="月份" width="110" />
            <el-table-column prop="equipmentCode" label="设备编码" width="125" />
            <el-table-column prop="equipmentName" label="设备名称" min-width="150" />
            <el-table-column prop="checker" label="点检人" width="100" />
            <el-table-column prop="itemCount" label="项目" width="70" align="center" />
            <el-table-column label="NG" width="70" align="center">
              <template #default="{ row }">
                <el-tag :type="Number(row.ngCount) ? 'danger' : 'success'" size="small">
                  {{ row.ngCount || 0 }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="95" align="center">
              <template #default="{ row }">
                <el-tag :type="statusType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="确认时间" width="145">
              <template #default="{ row }">{{ formatDateTime(row.confirmedAt) }}</template>
            </el-table-column>
          </el-table>
          <TablePagination
            :page="pages.checks.page"
            :page-size="pages.checks.pageSize"
            :total="pages.checks.total"
            @change="changePage('checks', $event)"
          />
        </template>

        <template v-if="activeTab === 'downtime'">
          <div class="equipment-section-head">
            <div><h3>停机记录</h3><span>持续停机保留开放状态，恢复后自动计算时长</span></div>
            <span>{{ pages.downtimes.total }} 条</span>
          </div>
          <el-table :data="downtimes">
            <el-table-column prop="downtimeNo" label="停机单号" min-width="180">
              <template #default="{ row }"><span class="document-no">{{ row.downtimeNo }}</span></template>
            </el-table-column>
            <el-table-column prop="equipmentCode" label="设备" width="120" />
            <el-table-column prop="equipmentName" label="设备名称" min-width="140" />
            <el-table-column prop="lineName" label="产线" min-width="125" />
            <el-table-column label="类型" width="105">
              <template #default="{ row }">{{ downtimeTypeText[row.downtimeType] || row.downtimeType }}</template>
            </el-table-column>
            <el-table-column label="开始时间" width="145">
              <template #default="{ row }">{{ formatDateTime(row.startedAt) }}</template>
            </el-table-column>
            <el-table-column label="结束时间" width="145">
              <template #default="{ row }">{{ formatDateTime(row.endedAt) }}</template>
            </el-table-column>
            <el-table-column label="时长" width="90" align="right">
              <template #default="{ row }">{{ quantity(Number(row.durationMinutes || 0) / 60) }} h</template>
            </el-table-column>
            <el-table-column prop="handler" label="处理人" width="100" />
            <el-table-column label="状态" width="90" align="center">
              <template #default="{ row }">
                <el-tag :type="statusType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column v-if="can('equipment:downtime')" label="操作" width="135" align="right">
              <template #default="{ row }">
                <template v-if="row.status === 'OPEN'">
                  <el-button link type="primary" @click="closeDowntime(row)">恢复</el-button>
                  <el-button link type="danger" @click="cancelDowntime(row)">作废</el-button>
                </template>
              </template>
            </el-table-column>
          </el-table>
          <TablePagination
            :page="pages.downtimes.page"
            :page-size="pages.downtimes.pageSize"
            :total="pages.downtimes.total"
            @change="changePage('downtimes', $event)"
          />
        </template>

        <template v-if="activeTab === 'maintenance'">
          <div class="equipment-section-head">
            <div><h3>维保工单</h3><span>点检 NG 自动生成工单，合格验收自动关闭关联停机</span></div>
            <span>{{ pages.maintenances.total }} 条</span>
          </div>
          <el-table :data="maintenances">
            <el-table-column prop="maintenanceNo" label="维保单号" min-width="180">
              <template #default="{ row }"><span class="document-no">{{ row.maintenanceNo }}</span></template>
            </el-table-column>
            <el-table-column prop="equipmentCode" label="设备" width="120" />
            <el-table-column prop="equipmentName" label="设备名称" min-width="140" />
            <el-table-column label="类型" width="115">
              <template #default="{ row }">{{ maintenanceTypeText[row.maintenanceType] || row.maintenanceType }}</template>
            </el-table-column>
            <el-table-column prop="downtimeNo" label="关联停机单" min-width="175" />
            <el-table-column prop="maintainer" label="维保人" width="100" />
            <el-table-column label="费用" width="105" align="right">
              <template #default="{ row }">¥ {{ money(row.costAmount) }}</template>
            </el-table-column>
            <el-table-column label="状态" width="95" align="center">
              <template #default="{ row }">
                <el-tag :type="statusType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="验收" width="90" align="center">
              <template #default="{ row }">
                <el-tag
                  v-if="row.checkResult"
                  :type="row.checkResult === 'PASS' ? 'success' : 'danger'"
                  size="small"
                >
                  {{ row.checkResult === 'PASS' ? '合格' : '不合格' }}
                </el-tag>
                <span v-else>—</span>
              </template>
            </el-table-column>
            <el-table-column v-if="can('equipment:maintenance')" label="操作" width="150" align="right">
              <template #default="{ row }">
                <el-button v-if="row.status === 'PENDING'" link type="primary" @click="startMaintenance(row)">
                  开始
                </el-button>
                <el-button
                  v-if="['PENDING', 'IN_PROGRESS'].includes(row.status)"
                  link
                  type="success"
                  @click="openComplete(row)"
                >
                  验收
                </el-button>
                <el-button
                  v-if="['PENDING', 'IN_PROGRESS'].includes(row.status)"
                  link
                  type="danger"
                  @click="cancelMaintenance(row)"
                >
                  作废
                </el-button>
              </template>
            </el-table-column>
          </el-table>
          <TablePagination
            :page="pages.maintenances.page"
            :page-size="pages.maintenances.pageSize"
            :total="pages.maintenances.total"
            @change="changePage('maintenances', $event)"
          />
        </template>

        <template v-if="activeTab === 'spares'">
          <el-tabs v-model="spareTab" class="equipment-subtabs">
            <el-tab-pane label="备件档案" name="parts" />
            <el-tab-pane label="统一库存" name="inventory" />
            <el-tab-pane label="备件入库" name="inbounds" />
            <el-tab-pane label="备件领用" name="issues" />
          </el-tabs>

          <template v-if="spareTab === 'parts'">
            <div class="equipment-section-head">
              <div><h3>备件档案</h3><span>每个备件映射统一物料库存，避免形成第二套库存账</span></div>
              <span>{{ pages.spareParts.total }} 种</span>
            </div>
            <el-table :data="spareParts">
              <el-table-column prop="partCode" label="备件编码" width="135">
                <template #default="{ row }"><span class="document-no">{{ row.partCode }}</span></template>
              </el-table-column>
              <el-table-column prop="partName" label="备件名称" min-width="160" />
              <el-table-column label="类型" width="100">
                <template #default="{ row }">{{ spareTypeText[row.spareType] || row.spareType }}</template>
              </el-table-column>
              <el-table-column prop="equipmentType" label="适配设备" width="120" />
              <el-table-column prop="specification" label="规格型号" min-width="150" />
              <el-table-column prop="unitCode" label="单位" width="75" />
              <el-table-column label="当前库存" width="105" align="right">
                <template #default="{ row }">{{ quantity(row.totalStock) }}</template>
              </el-table-column>
              <el-table-column label="安全库存" width="105" align="right">
                <template #default="{ row }">{{ quantity(row.safetyStock) }}</template>
              </el-table-column>
              <el-table-column label="状态" width="100" align="center">
                <template #default="{ row }">
                  <el-tag :type="Number(row.lowStock) ? 'danger' : 'success'" size="small">
                    {{ Number(row.lowStock) ? '库存预警' : '正常' }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column v-if="can('equipment:spare-part')" label="操作" width="90" align="right">
                <template #default="{ row }">
                  <el-button link type="primary" @click="openSparePart(row)">编辑</el-button>
                </template>
              </el-table-column>
            </el-table>
            <TablePagination
              :page="pages.spareParts.page"
              :page-size="pages.spareParts.pageSize"
              :total="pages.spareParts.total"
              @change="changePage('spareParts', $event)"
            />
          </template>

          <template v-if="spareTab === 'inventory'">
            <div class="equipment-section-head">
              <div><h3>统一备件库存</h3><span>直接读取 inv_stock，与仓库管理、库存总览共用同一账</span></div>
              <span>{{ pages.spareInventory.total }} 条余额</span>
            </div>
            <el-table :data="spareInventory">
              <el-table-column prop="partCode" label="备件编码" width="135" />
              <el-table-column prop="partName" label="备件名称" min-width="160" />
              <el-table-column prop="warehouseName" label="仓库" min-width="130" />
              <el-table-column prop="locationCode" label="库位" width="105" />
              <el-table-column prop="batchNo" label="批次" width="110" />
              <el-table-column label="数量" width="95" align="right">
                <template #default="{ row }">{{ quantity(row.quantity) }}</template>
              </el-table-column>
              <el-table-column label="可用" width="95" align="right">
                <template #default="{ row }">{{ quantity(row.availableQuantity) }}</template>
              </el-table-column>
              <el-table-column label="单价" width="105" align="right">
                <template #default="{ row }">¥ {{ money(row.unitCost) }}</template>
              </el-table-column>
              <el-table-column label="金额" width="115" align="right">
                <template #default="{ row }">¥ {{ money(row.stockAmount) }}</template>
              </el-table-column>
              <el-table-column label="预警" width="90" align="center">
                <template #default="{ row }">
                  <el-tag :type="Number(row.lowStock) ? 'danger' : 'success'" size="small">
                    {{ Number(row.lowStock) ? '偏低' : '正常' }}
                  </el-tag>
                </template>
              </el-table-column>
            </el-table>
            <TablePagination
              :page="pages.spareInventory.page"
              :page-size="pages.spareInventory.pageSize"
              :total="pages.spareInventory.total"
              @change="changePage('spareInventory', $event)"
            />
          </template>

          <template v-if="spareTab === 'inbounds'">
            <div class="equipment-section-head">
              <div><h3>备件入库</h3><span>草稿保存后过账，过账时写入统一库存与流水</span></div>
              <span>{{ pages.spareInbounds.total }} 条</span>
            </div>
            <el-table :data="spareInbounds">
              <el-table-column prop="inboundNo" label="入库单号" min-width="180">
                <template #default="{ row }"><span class="document-no">{{ row.inboundNo }}</span></template>
              </el-table-column>
              <el-table-column prop="inboundDate" label="日期" width="110" />
              <el-table-column prop="supplierName" label="供应商" min-width="160" />
              <el-table-column prop="sourceNo" label="来源单号" min-width="130" />
              <el-table-column prop="itemCount" label="明细" width="70" align="center" />
              <el-table-column label="金额" width="115" align="right">
                <template #default="{ row }">¥ {{ money(row.totalAmount) }}</template>
              </el-table-column>
              <el-table-column label="状态" width="95" align="center">
                <template #default="{ row }">
                  <el-tag :type="statusType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column
                v-if="can('equipment:spare-inbound') || can('equipment:spare-inbound-post')"
                label="操作"
                width="120"
                align="right"
              >
                <template #default="{ row }">
                  <template v-if="row.status === 'DRAFT'">
                    <el-button
                      v-if="can('equipment:spare-inbound-post')"
                      link
                      type="primary"
                      @click="postInbound(row)"
                    >
                      过账
                    </el-button>
                    <el-button
                      v-if="can('equipment:spare-inbound')"
                      link
                      type="danger"
                      @click="cancelInbound(row)"
                    >
                      作废
                    </el-button>
                  </template>
                </template>
              </el-table-column>
            </el-table>
            <TablePagination
              :page="pages.spareInbounds.page"
              :page-size="pages.spareInbounds.pageSize"
              :total="pages.spareInbounds.total"
              @change="changePage('spareInbounds', $event)"
            />
          </template>

          <template v-if="spareTab === 'issues'">
            <div class="equipment-section-head">
              <div><h3>备件领用</h3><span>按 FIFO 从统一库存扣减，并归集到关联设备维保成本</span></div>
              <span>{{ pages.spareIssues.total }} 条</span>
            </div>
            <el-table :data="spareIssues">
              <el-table-column prop="issueNo" label="领用单号" min-width="180">
                <template #default="{ row }"><span class="document-no">{{ row.issueNo }}</span></template>
              </el-table-column>
              <el-table-column prop="issueDate" label="日期" width="110" />
              <el-table-column prop="equipmentCode" label="设备" width="120" />
              <el-table-column prop="maintenanceNo" label="关联维保单" min-width="175" />
              <el-table-column prop="requester" label="领用人" width="100" />
              <el-table-column prop="itemCount" label="明细" width="70" align="center" />
              <el-table-column label="金额" width="110" align="right">
                <template #default="{ row }">¥ {{ money(row.totalAmount) }}</template>
              </el-table-column>
              <el-table-column label="状态" width="95" align="center">
                <template #default="{ row }">
                  <el-tag :type="statusType(row.status)" size="small">{{ statusLabel(row.status) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column
                v-if="can('equipment:spare-issue') || can('equipment:spare-issue-post')"
                label="操作"
                width="150"
                align="right"
              >
                <template #default="{ row }">
                  <template v-if="row.status === 'DRAFT'">
                    <el-button
                      v-if="can('equipment:spare-issue-post')"
                      link
                      type="primary"
                      @click="postIssue(row)"
                    >
                      过账
                    </el-button>
                    <el-button
                      v-if="can('equipment:spare-issue')"
                      link
                      type="danger"
                      @click="cancelIssue(row)"
                    >
                      作废
                    </el-button>
                  </template>
                  <el-button
                    v-if="row.status === 'POSTED' && can('equipment:spare-issue-post')"
                    link
                    type="warning"
                    @click="reverseIssue(row)"
                  >
                    全部退回
                  </el-button>
                </template>
              </el-table-column>
            </el-table>
            <TablePagination
              :page="pages.spareIssues.page"
              :page-size="pages.spareIssues.pageSize"
              :total="pages.spareIssues.total"
              @change="changePage('spareIssues', $event)"
            />
          </template>
        </template>
      </div>
    </section>

    <el-dialog v-model="deviceVisible" :title="editingDeviceId ? '编辑设备档案' : '新增设备档案'" width="760px">
      <p class="erp-quick-note equipment-dialog-note">
        设备编码唯一；维保周期用于计算下次保养日期，设备状态会随停机和维保流程自动变化。
      </p>
      <div class="form-grid form-grid-3">
        <el-form-item label="设备编码" required><el-input v-model="deviceForm.equipmentCode" /></el-form-item>
        <el-form-item label="设备名称" required><el-input v-model="deviceForm.equipmentName" /></el-form-item>
        <el-form-item label="设备类型"><el-input v-model="deviceForm.equipmentType" placeholder="例如：钉卷机" /></el-form-item>
        <el-form-item label="所属车间">
          <el-select v-model="deviceForm.workshopId" clearable>
            <el-option v-for="item in references.workshops" :key="item.id" :label="item.workshopName" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="所属产线">
          <el-select
            v-model="deviceForm.lineId"
            clearable
            @change="deviceForm.workshopId = deviceForm.workshopId || lineWorkshopId(deviceForm.lineId)"
          >
            <el-option v-for="item in references.lines" :key="item.id" :label="item.lineName" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="设备状态">
          <el-select v-model="deviceForm.status">
            <el-option label="正常" :value="1" />
            <el-option label="维修中" :value="2" />
            <el-option label="停机" :value="3" />
            <el-option label="报废" :value="4" />
          </el-select>
        </el-form-item>
        <el-form-item label="型号规格"><el-input v-model="deviceForm.specification" /></el-form-item>
        <el-form-item label="制造厂商"><el-input v-model="deviceForm.manufacturer" /></el-form-item>
        <el-form-item label="责任人"><el-input v-model="deviceForm.managerName" /></el-form-item>
        <el-form-item label="采购日期">
          <el-date-picker v-model="deviceForm.purchaseDate" type="date" value-format="YYYY-MM-DD" />
        </el-form-item>
        <el-form-item label="维保周期（天）">
          <el-input-number v-model="deviceForm.maintenanceCycleDays" :min="1" />
        </el-form-item>
        <el-form-item label="备注"><el-input v-model="deviceForm.remark" /></el-form-item>
      </div>
      <template #footer>
        <el-button @click="deviceVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitDevice">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="downtimeVisible" title="登记设备停机" width="620px">
      <div class="form-grid form-grid-2">
        <el-form-item label="设备" required>
          <el-select v-model="downtimeForm.equipmentId" filterable @change="syncDowntimeLine">
            <el-option
              v-for="device in references.equipmentOptions"
              :key="device.id"
              :label="`${device.equipmentCode} · ${device.equipmentName}`"
              :value="device.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="停机类型" required>
          <el-select v-model="downtimeForm.downtimeType">
            <el-option v-for="(label, value) in downtimeTypeText" :key="value" :label="label" :value="value" />
          </el-select>
        </el-form-item>
        <el-form-item label="开始时间" required>
          <el-date-picker v-model="downtimeForm.startedAt" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" />
        </el-form-item>
        <el-form-item label="班次">
          <el-select v-model="downtimeForm.shiftId" clearable>
            <el-option v-for="item in references.shifts" :key="item.id" :label="item.shiftName" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="处理人"><el-input v-model="downtimeForm.handler" /></el-form-item>
        <el-form-item label="停机原因" class="equipment-span-2">
          <el-input v-model="downtimeForm.reason" type="textarea" :rows="3" />
        </el-form-item>
      </div>
      <template #footer>
        <el-button @click="downtimeVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitDowntime">创建停机记录</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="maintenanceVisible" title="新建维保工单" width="680px">
      <div class="form-grid form-grid-2">
        <el-form-item label="设备" required>
          <el-select v-model="maintenanceForm.equipmentId" filterable @change="syncMaintenanceDowntime">
            <el-option
              v-for="device in references.equipmentOptions"
              :key="device.id"
              :label="`${device.equipmentCode} · ${device.equipmentName}`"
              :value="device.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="维保类型" required>
          <el-select v-model="maintenanceForm.maintenanceType">
            <el-option v-for="(label, value) in maintenanceTypeText" :key="value" :label="label" :value="value" />
          </el-select>
        </el-form-item>
        <el-form-item label="关联停机单">
          <el-select v-model="maintenanceForm.downtimeId" clearable>
            <el-option
              v-for="item in references.openDowntimeOptions.filter(
                (row) => Number(row.equipmentId) === Number(maintenanceForm.equipmentId),
              )"
              :key="item.id"
              :label="`${item.downtimeNo} · ${downtimeTypeText[item.downtimeType]}`"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="维保人"><el-input v-model="maintenanceForm.maintainer" /></el-form-item>
        <el-form-item label="计划开始">
          <el-date-picker v-model="maintenanceForm.planStartTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" />
        </el-form-item>
        <el-form-item label="计划结束">
          <el-date-picker v-model="maintenanceForm.planEndTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" />
        </el-form-item>
        <el-form-item label="维保内容" class="equipment-span-2">
          <el-input v-model="maintenanceForm.content" type="textarea" :rows="3" />
        </el-form-item>
        <el-form-item label="备注" class="equipment-span-2"><el-input v-model="maintenanceForm.remark" /></el-form-item>
      </div>
      <template #footer>
        <el-button @click="maintenanceVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitMaintenance">保存工单</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="completeVisible" title="维保验收" width="620px">
      <p class="erp-quick-note equipment-dialog-note">
        验收合格会自动结束关联停机；验收不合格时设备继续保持停机状态。
      </p>
      <div class="form-grid form-grid-2">
        <el-form-item label="验收结果" required>
          <el-radio-group v-model="completeForm.result">
            <el-radio-button label="PASS">合格</el-radio-button>
            <el-radio-button label="FAIL">不合格</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="验收人"><el-input v-model="completeForm.checker" /></el-form-item>
        <el-form-item label="维保费用">
          <el-input-number v-model="completeForm.costAmount" :min="0" :precision="2" />
        </el-form-item>
        <el-form-item label="验收说明"><el-input v-model="completeForm.remark" /></el-form-item>
        <el-form-item label="完成内容" class="equipment-span-2">
          <el-input v-model="completeForm.content" type="textarea" :rows="3" />
        </el-form-item>
      </div>
      <template #footer>
        <el-button @click="completeVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitComplete">提交验收</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="sparePartVisible" :title="editingSparePartId ? '编辑备件档案' : '新增备件档案'" width="720px">
      <p class="erp-quick-note equipment-dialog-note">
        保存备件时会同步建立设备备件物料，后续入库和领用均进入统一库存账。
      </p>
      <div class="form-grid form-grid-3">
        <el-form-item label="备件编码" required><el-input v-model="sparePartForm.partCode" /></el-form-item>
        <el-form-item label="备件名称" required><el-input v-model="sparePartForm.partName" /></el-form-item>
        <el-form-item label="备件类型">
          <el-select v-model="sparePartForm.spareType">
            <el-option v-for="(label, value) in spareTypeText" :key="value" :label="label" :value="value" />
          </el-select>
        </el-form-item>
        <el-form-item label="适配设备"><el-input v-model="sparePartForm.equipmentType" /></el-form-item>
        <el-form-item label="规格型号"><el-input v-model="sparePartForm.specification" /></el-form-item>
        <el-form-item label="单位"><el-input v-model="sparePartForm.unitCode" /></el-form-item>
        <el-form-item label="品牌"><el-input v-model="sparePartForm.brand" /></el-form-item>
        <el-form-item label="供应商">
          <el-select v-model="sparePartForm.supplierId" clearable>
            <el-option v-for="item in references.suppliers" :key="item.id" :label="item.supplierName" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="sparePartForm.status">
            <el-option label="启用" :value="1" />
            <el-option label="停用" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item label="安全库存">
          <el-input-number v-model="sparePartForm.safetyStock" :min="0" :precision="3" />
        </el-form-item>
        <el-form-item label="参考单价">
          <el-input-number v-model="sparePartForm.referencePrice" :min="0" :precision="2" />
        </el-form-item>
        <el-form-item label="备注"><el-input v-model="sparePartForm.remark" /></el-form-item>
      </div>
      <template #footer>
        <el-button @click="sparePartVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitSparePart">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="inboundVisible" title="新建备件入库单" width="980px">
      <div class="form-grid form-grid-3">
        <el-form-item label="入库日期">
          <el-date-picker v-model="inboundForm.inboundDate" type="date" value-format="YYYY-MM-DD" />
        </el-form-item>
        <el-form-item label="来源类型">
          <el-select v-model="inboundForm.sourceType">
            <el-option label="采购入库" value="PURCHASE" />
            <el-option label="退料回库" value="RETURN" />
            <el-option label="盘盈" value="CHECK_IN" />
          </el-select>
        </el-form-item>
        <el-form-item label="供应商">
          <el-select v-model="inboundForm.supplierId" clearable>
            <el-option v-for="item in references.suppliers" :key="item.id" :label="item.supplierName" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="来源单号"><el-input v-model="inboundForm.sourceNo" /></el-form-item>
        <el-form-item label="备注" class="equipment-span-2"><el-input v-model="inboundForm.remark" /></el-form-item>
      </div>
      <div class="equipment-lines-head">
        <strong>入库明细</strong>
        <el-button size="small" @click="addInboundLine">添加明细</el-button>
      </div>
      <el-table :data="inboundForm.items" size="small" class="equipment-line-table">
        <el-table-column label="备件" min-width="180">
          <template #default="{ row }">
            <el-select v-model="row.sparePartId" filterable @change="syncInboundPart(row)">
              <el-option
                v-for="part in references.sparePartOptions"
                :key="part.id"
                :label="`${part.partCode} · ${part.partName}`"
                :value="part.id"
              />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="仓库" min-width="145">
          <template #default="{ row }">
            <el-select v-model="row.warehouseId" @change="row.locationId = null">
              <el-option v-for="item in references.warehouses" :key="item.id" :label="item.warehouseName" :value="item.id" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="库位" min-width="130">
          <template #default="{ row }">
            <el-select v-model="row.locationId" clearable>
              <el-option v-for="item in locationsFor(row.warehouseId)" :key="item.id" :label="item.locationName" :value="item.id" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="数量" width="125">
          <template #default="{ row }"><el-input-number v-model="row.quantity" :min="0.001" :precision="3" /></template>
        </el-table-column>
        <el-table-column label="单价" width="125">
          <template #default="{ row }"><el-input-number v-model="row.unitCost" :min="0" :precision="2" /></template>
        </el-table-column>
        <el-table-column label="备注" min-width="130">
          <template #default="{ row }"><el-input v-model="row.remark" /></template>
        </el-table-column>
        <el-table-column width="65" align="center">
          <template #default="{ $index }">
            <el-button link type="danger" @click="removeInboundLine($index)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <template #footer>
        <el-button @click="inboundVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitInbound">保存草稿</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="issueVisible" title="新建备件领用单" width="900px">
      <div class="form-grid form-grid-3">
        <el-form-item label="设备" required>
          <el-select v-model="issueForm.equipmentId" filterable>
            <el-option
              v-for="device in references.equipmentOptions"
              :key="device.id"
              :label="`${device.equipmentCode} · ${device.equipmentName}`"
              :value="device.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="关联维保单">
          <el-select v-model="issueForm.maintenanceId" clearable>
            <el-option
              v-for="item in references.maintenanceOptions.filter(
                (row) => Number(row.equipmentId) === Number(issueForm.equipmentId),
              )"
              :key="item.id"
              :label="`${item.maintenanceNo} · ${maintenanceTypeText[item.maintenanceType]}`"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="领用日期">
          <el-date-picker v-model="issueForm.issueDate" type="date" value-format="YYYY-MM-DD" />
        </el-form-item>
        <el-form-item label="领用部门">
          <el-select v-model="issueForm.departmentId" clearable>
            <el-option v-for="item in references.departments" :key="item.id" :label="item.departmentName" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="领用人"><el-input v-model="issueForm.requester" /></el-form-item>
        <el-form-item label="备注"><el-input v-model="issueForm.remark" /></el-form-item>
      </div>
      <div class="equipment-lines-head">
        <strong>领用明细</strong>
        <el-button size="small" @click="addIssueLine">添加明细</el-button>
      </div>
      <el-table :data="issueForm.items" size="small" class="equipment-line-table">
        <el-table-column label="备件" min-width="220">
          <template #default="{ row }">
            <el-select v-model="row.sparePartId" filterable>
              <el-option
                v-for="part in references.sparePartOptions"
                :key="part.id"
                :label="`${part.partCode} · ${part.partName} · 库存 ${quantity(part.totalStock)}`"
                :value="part.id"
              />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="仓库" min-width="180">
          <template #default="{ row }">
            <el-select v-model="row.warehouseId">
              <el-option v-for="item in references.warehouses" :key="item.id" :label="item.warehouseName" :value="item.id" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="领用数量" width="135">
          <template #default="{ row }"><el-input-number v-model="row.quantity" :min="0.001" :precision="3" /></template>
        </el-table-column>
        <el-table-column label="备注" min-width="180">
          <template #default="{ row }"><el-input v-model="row.remark" /></template>
        </el-table-column>
        <el-table-column width="65" align="center">
          <template #default="{ $index }">
            <el-button link type="danger" @click="removeIssueLine($index)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <template #footer>
        <el-button @click="issueVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitIssue">保存草稿</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.equipment-tabs > .el-tabs__header {
  overflow-x: auto;
}

.equipment-subtabs {
  margin-bottom: 6px;
}

.equipment-search {
  max-width: 350px;
}

.equipment-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 8px;
}

.equipment-section-head {
  margin: 4px 0 14px;
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 18px;
}

.equipment-section-head h3 {
  margin: 0 0 4px;
  color: #173d61;
  font-family: Georgia, "Songti SC", serif;
  font-size: 20px;
  font-weight: 500;
}

.equipment-section-head span {
  color: #7b90a3;
  font-size: 11px;
}

.equipment-overview {
  display: grid;
  grid-template-columns: minmax(230px, 0.7fr) minmax(0, 2fr);
  gap: 18px;
}

.equipment-focus-card,
.equipment-list-card,
.equipment-form-card {
  padding: 18px;
  border: 1px solid #e1ebf4;
  border-radius: 16px;
  background: linear-gradient(145deg, #fbfdff, #f4f9fd);
}

.equipment-focus-card > span {
  display: block;
  margin-bottom: 14px;
  color: #60788d;
  font-size: 12px;
}

.equipment-status-line {
  margin-top: 10px;
  padding: 15px;
  border-radius: 13px;
  color: #176b52;
  background: #eaf8f2;
}

.equipment-status-line.maintenance {
  color: #9a6700;
  background: #fff6dd;
}

.equipment-status-line.stopped {
  color: #a53d3d;
  background: #fff0f0;
}

.equipment-status-line strong,
.equipment-status-line small {
  display: block;
}

.equipment-status-line strong {
  font-family: Georgia, "Songti SC", serif;
  font-size: 31px;
  font-weight: 500;
}

.equipment-status-line small {
  margin-top: 2px;
  font-size: 11px;
}

.equipment-overdue,
.equipment-negative {
  color: #c24747;
  font-weight: 600;
}

.equipment-dialog-note {
  margin: 0 0 16px;
}

.equipment-form-card {
  margin-bottom: 24px;
}

.equipment-line-table {
  margin-top: 12px;
  border: 1px solid #e3ecf5;
}

.equipment-submit-row,
.equipment-lines-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
}

.equipment-submit-row {
  margin-top: 14px;
}

.equipment-lines-head {
  margin: 18px 0 10px;
}

.equipment-lines-head strong {
  color: #214d73;
  font-size: 13px;
}

.equipment-span-2 {
  grid-column: span 2;
}

@media (max-width: 900px) {
  .equipment-search {
    width: 100%;
    max-width: none;
  }

  .equipment-actions {
    width: 100%;
    justify-content: flex-start;
  }

  .equipment-overview {
    grid-template-columns: 1fr;
  }

  .equipment-section-head {
    align-items: flex-start;
    flex-direction: column;
  }

  .equipment-span-2 {
    grid-column: auto;
  }
}
</style>
