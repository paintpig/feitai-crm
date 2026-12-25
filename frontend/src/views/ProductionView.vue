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
  pageFrom,
  quantity,
  rowNumber,
} from '../utils/erp'

const loading = ref(false)
const saving = ref(false)
const activeTab = ref('orders')
const createVisible = ref(false)
const routeVisible = ref(false)
const actionVisible = ref(false)
const actionType = ref('issue')
const actionOrder = ref(null)
const formRef = ref()
const routeFormRef = ref()
const workOrders = ref([])
const keyword = ref('')
const page = ref(1)
const pageSize = ref(20)
const total = ref(0)
const materials = ref([])
const warehouses = ref([])
const boms = ref([])
const productionConfig = ref({
  routes: [],
  processes: [],
  workshops: [],
  lines: [],
  shifts: [],
  equipment: [],
})
const sourceOrders = ref([])
const summary = ref({})
const traceBatchNo = ref('')
const traceResult = ref(null)
const traceMatches = ref([])
const traceLoading = ref(false)
const form = reactive(defaultForm())
const routeForm = reactive(defaultRouteForm())
const actionForm = reactive(defaultAction())

const products = computed(() =>
  materials.value.filter((row) => {
    const category = row.categoryName || row.category || ''
    return category.includes('成品') || category.includes('半成品') || row.productFlag === 1
  }),
)

const activeCount = computed(
  () =>
    Number(summary.value.draft || 0) +
      Number(summary.value.released || 0) +
      Number(summary.value.inProgress || 0) ||
    workOrders.value.filter((row) => !['COMPLETED', 'CLOSED'].includes(row.status)).length,
)

const progressCount = computed(
  () =>
    summary.value.inProgress ??
    workOrders.value.filter((row) => row.status === 'IN_PROGRESS').length,
)

const completedCount = computed(
  () =>
    summary.value.completed ??
    workOrders.value.filter((row) => row.status === 'COMPLETED').length,
)

const draftCount = computed(
  () => summary.value.draft ?? workOrders.value.filter((row) => row.status === 'DRAFT').length,
)

const rules = {
  productId: [{ required: true, message: '请选择生产产品', trigger: 'change' }],
  plannedQuantity: [{ required: true, message: '请输入计划数量', trigger: 'change' }],
}

const actionTitle = computed(
  () =>
    ({
      issue: '生产领料',
      report: '工序报工',
      finish: '完工入库',
    })[actionType.value],
)

const availableLines = computed(() =>
  productionConfig.value.lines.filter(
    (line) => !form.workshopId || line.parentId === form.workshopId,
  ),
)

const reportSteps = computed(() => actionOrder.value?.routeSteps || [])

const availableEquipment = computed(() =>
  productionConfig.value.equipment.filter(
    (row) => !actionOrder.value?.workshopId || !row.parentId || row.parentId === actionOrder.value.workshopId,
  ),
)

function defaultForm() {
  return {
    productId: null,
    bomId: null,
    routeId: null,
    sourceOrderId: null,
    productionBatchNo: '',
    workshopId: null,
    lineId: null,
    shiftId: null,
    plannedQuantity: 100,
    startDate: new Date().toISOString().slice(0, 10),
    dueDate: dateAfter(3),
    priority: 'NORMAL',
    warehouseId: null,
    remark: '',
  }
}

function defaultAction() {
  return {
    warehouseId: null,
    batchNo: '',
    processName: '',
    routeItemId: null,
    stepNo: null,
    processCode: '',
    inputQuantity: 0,
    goodQuantity: 0,
    defectQuantity: 0,
    reworkQuantity: 0,
    scrapQuantity: 0,
    equipmentId: null,
    workstation: '',
    shiftId: null,
    startedAt: '',
    endedAt: '',
    actionDate: new Date().toISOString().slice(0, 10),
    remark: '',
  }
}

function defaultRouteForm() {
  return {
    routeCode: '',
    routeName: '',
    productId: null,
    versionNo: 'V1.0',
    effectiveDate: new Date().toISOString().slice(0, 10),
    expiryDate: '',
    workshopId: null,
    lineId: null,
    status: 1,
    remark: '',
    items: [defaultRouteItem(1)],
  }
}

function defaultRouteItem(stepNo = 1) {
  return {
    processId: null,
    stepNo,
    standardMinutes: 0,
    keyStep: false,
    qcStep: false,
    equipmentType: '',
    standardParameters: '',
    remark: '',
  }
}

function dateAfter(days) {
  const date = new Date()
  date.setDate(date.getDate() + days)
  return date.toISOString().slice(0, 10)
}

async function load() {
  loading.value = true
  try {
    const params = new URLSearchParams({
      page: String(page.value),
      pageSize: String(pageSize.value),
    })
    if (keyword.value.trim()) params.set('keyword', keyword.value.trim())
    const [master, orderList, configResult, summaryResult] = await Promise.all([
      api.get('/erp/master'),
      api.get(`/erp/production/work-orders?${params}`),
      api.get('/erp/production/configuration'),
      api.get('/erp/production/summary'),
    ])
    materials.value = listFrom(master, 'materials')
    warehouses.value = listFrom(master, 'warehouses')
    boms.value = listFrom(master, 'boms')
    productionConfig.value = configResult || productionConfig.value
    const orderResult = pageFrom(orderList, 'workOrders')
    workOrders.value = orderResult.items
    total.value = orderResult.total
    summary.value = summaryResult || {}
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

function search() {
  page.value = 1
  load()
}

function changePage(next) {
  page.value = next.page
  pageSize.value = next.pageSize
  load()
}

function onProductChanged(productId) {
  const bom = boms.value.find((row) => row.productId === productId && row.status === 'ACTIVE')
  const route = productionConfig.value.routes.find(
    (row) => row.productId === productId && row.status === 1,
  )
  form.bomId = bom?.id || null
  form.routeId = route?.id || null
  form.workshopId = route?.workshopId || form.workshopId
  form.lineId = route?.lineId || null
}

async function openCreate() {
  Object.assign(form, defaultForm())
  form.warehouseId = warehouses.value[0]?.id || null
  form.shiftId = productionConfig.value.shifts[0]?.id || null
  createVisible.value = true
  try {
    sourceOrders.value = await api.get('/erp/production/source-orders')
  } catch (error) {
    ElMessage.error(error.message)
  }
}

async function submitCreate() {
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  if (!form.bomId) {
    ElMessage.warning('该产品没有启用中的 BOM，请先在基础资料中维护')
    return
  }
  saving.value = true
  try {
    await api.post('/erp/production/work-orders', {
      productId: form.productId,
      bomId: form.bomId,
      routeId: form.routeId,
      sourceOrderId: form.sourceOrderId,
      productionBatchNo: form.productionBatchNo,
      workshopId: form.workshopId,
      lineId: form.lineId,
      shiftId: form.shiftId,
      plannedQuantity: form.plannedQuantity,
      startDate: form.startDate,
      dueDate: form.dueDate,
      priority: form.priority,
      warehouseId: form.warehouseId,
      remark: form.remark,
    })
    ElMessage.success('生产工单已创建')
    createVisible.value = false
    page.value = 1
    await load()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

async function release(row) {
  try {
    await ElMessageBox.confirm(
      `下达工单“${rowNumber(row)}”后即可领料和报工，是否继续？`,
      '下达工单',
      { type: 'warning' },
    )
    await api.post(`/erp/production/work-orders/${row.id}/release`, {})
    ElMessage.success('工单已下达')
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message)
  }
}

async function openAction(row, type) {
  actionOrder.value = row
  actionType.value = type
  Object.assign(actionForm, defaultAction())
  try {
    actionOrder.value = await api.get(`/erp/production/work-orders/${row.id}`)
  } catch (error) {
    ElMessage.error(error.message)
    return
  }
  if (type === 'issue') {
    actionForm.warehouseId = row.warehouseId || null
  } else if (type === 'report') {
    actionForm.goodQuantity = Number(row.plannedQuantity || 0) - Number(row.completedQuantity || 0)
    actionForm.inputQuantity = actionForm.goodQuantity
    actionForm.shiftId = actionOrder.value.shiftId || productionConfig.value.shifts[0]?.id || null
    if (reportSteps.value.length) onReportStepChanged(reportSteps.value[0].stepNo)
  } else {
    actionForm.warehouseId = row.warehouseId || warehouses.value[0]?.id || null
    actionForm.goodQuantity =
      Number(row.plannedQuantity || 0) - Number(row.completedQuantity || 0)
  }
  actionVisible.value = true
}

function onReportStepChanged(stepNo) {
  const step = reportSteps.value.find((row) => row.stepNo === stepNo)
  if (!step) return
  actionForm.routeItemId = step.routeItemId
  actionForm.stepNo = step.stepNo
  actionForm.processCode = step.processCode
  actionForm.processName = step.processName
}

async function submitAction() {
  if (actionType.value === 'report' && reportSteps.value.length && !actionForm.stepNo) {
    ElMessage.warning('请选择本次报工的工艺步骤')
    return
  }
  saving.value = true
  try {
    await api.post(
      `/erp/production/work-orders/${actionOrder.value.id}/${actionType.value}`,
      actionType.value === 'report'
        ? {
            routeItemId: actionForm.routeItemId,
            stepNo: actionForm.stepNo,
            processCode: actionForm.processCode,
            processName: actionForm.processName,
            inputQuantity: actionForm.inputQuantity,
            goodQuantity: actionForm.goodQuantity,
            defectQuantity: actionForm.defectQuantity,
            reworkQuantity: actionForm.reworkQuantity,
            scrapQuantity: actionForm.scrapQuantity,
            equipmentId: actionForm.equipmentId,
            workstation: actionForm.workstation,
            shiftId: actionForm.shiftId,
            startedAt: actionForm.startedAt,
            endedAt: actionForm.endedAt,
            actionDate: actionForm.actionDate,
            remark: actionForm.remark,
          }
        : actionType.value === 'finish'
          ? {
              warehouseId: actionForm.warehouseId,
              batchNo: actionForm.batchNo,
              goodQuantity: actionForm.goodQuantity,
              actionDate: actionForm.actionDate,
              remark: actionForm.remark,
            }
          : {},
    )
    ElMessage.success(`${actionTitle.value}已完成`)
    actionVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

function openRoute() {
  Object.assign(routeForm, defaultRouteForm())
  routeForm.productId = form.productId || products.value[0]?.id || null
  routeForm.workshopId = productionConfig.value.workshops[0]?.id || null
  routeVisible.value = true
}

function addRouteStep() {
  routeForm.items.push(defaultRouteItem(routeForm.items.length + 1))
}

function removeRouteStep(index) {
  if (routeForm.items.length === 1) {
    ElMessage.warning('工艺路线至少保留一道工序')
    return
  }
  routeForm.items.splice(index, 1)
  routeForm.items.forEach((item, index) => {
    item.stepNo = index + 1
  })
}

async function submitRoute() {
  try {
    await routeFormRef.value?.validate()
  } catch {
    return
  }
  if (routeForm.items.some((item) => !item.processId)) {
    ElMessage.warning('请为每一道工序选择工序档案')
    return
  }
  saving.value = true
  try {
    await api.post('/erp/production/routes', {
      ...routeForm,
      items: routeForm.items.map((item, index) => ({
        ...item,
        stepNo: index + 1,
      })),
    })
    ElMessage.success('工艺路线已创建')
    routeVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

async function searchTrace() {
  if (!traceBatchNo.value.trim()) {
    ElMessage.warning('请输入生产批次或成品批次')
    return
  }
  traceLoading.value = true
  traceMatches.value = []
  try {
    const direct = await api.get(
      `/erp/production/traceability?batchNo=${encodeURIComponent(traceBatchNo.value.trim())}`,
    )
    traceMatches.value = [direct]
    traceResult.value = direct
  } catch (error) {
    try {
      const matches = await api.get(
        `/erp/production/traceability/raw-material?batchNo=${encodeURIComponent(
          traceBatchNo.value.trim(),
        )}`,
      )
      traceMatches.value = matches || []
      traceResult.value = traceMatches.value[0] || null
      if (!traceResult.value) ElMessage.warning('未找到匹配的生产或原料批次')
    } catch {
      traceResult.value = null
      ElMessage.error(error.message)
    }
  } finally {
    traceLoading.value = false
  }
}

function selectTraceMatch(batchNo) {
  traceResult.value = traceMatches.value.find((item) => item.workOrder?.productionBatchNo === batchNo)
}

function routeLabel(route) {
  return `${route.routeCode} · ${route.routeName} · ${route.versionNo || 'V1.0'}`
}

function reportNumber(row) {
  return (
    row.reportedQuantity ??
    row.completedQuantity ??
    row.reportQuantity ??
    row.actualQuantity ??
    0
  )
}

onMounted(load)
</script>

<template>
  <div v-loading="loading">
    <section class="erp-hero">
      <div>
        <p class="page-kicker">MANUFACTURING EXECUTION</p>
        <h2>工单驱动领料、报工与完工入库</h2>
        <p>以产品 BOM 为依据控制物料需求，生产领料扣减库存，完工入库增加成品库存并形成完整流水。</p>
      </div>
      <div class="erp-hero-mark">产</div>
    </section>

    <section class="erp-summary-grid">
      <article class="erp-summary-card">
        <span>未关闭工单</span>
        <strong>{{ activeCount }}</strong>
        <small>草稿、已下达或生产中</small>
      </article>
      <article class="erp-summary-card">
        <span>生产中</span>
        <strong>{{ progressCount }}</strong>
        <small>已开始领料或报工</small>
      </article>
      <article class="erp-summary-card">
        <span>已完工</span>
        <strong>{{ completedCount }}</strong>
        <small>完成生产并办理入库</small>
      </article>
      <article class="erp-summary-card">
        <span>草稿待下达</span>
        <strong>{{ draftCount }}</strong>
        <small>下达后进入领料与报工</small>
      </article>
    </section>

    <section class="panel erp-panel">
      <el-tabs v-model="activeTab" class="erp-tabs">
        <el-tab-pane label="生产工单" name="orders" />
        <el-tab-pane label="BOM 与物料需求" name="bom" />
        <el-tab-pane label="工艺路线" name="routes" />
        <el-tab-pane label="批次追溯" name="trace" />
      </el-tabs>

      <div class="erp-panel-body">
        <template v-if="activeTab === 'orders'">
          <div class="erp-filter-bar">
            <div>
              <h3 style="margin: 0">生产工单</h3>
              <span class="muted" style="font-size: 12px">共 {{ total }} 张工单</span>
            </div>
            <div class="toolbar">
              <el-input
                v-model="keyword"
                clearable
                placeholder="搜索工单、生产批次或产品"
                style="width: 240px"
                @keyup.enter="search"
                @clear="search"
              />
              <el-button @click="search">查询</el-button>
              <el-button
                v-if="can('production:work-order')"
                type="primary"
                @click="openCreate"
              >
                新建生产工单
              </el-button>
            </div>
          </div>

          <el-table :data="workOrders">
            <el-table-column label="工单号" min-width="150">
              <template #default="{ row }">
                <span class="document-no">{{ rowNumber(row) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="生产批次" min-width="165">
              <template #default="{ row }">
                <span class="document-no">{{ row.productionBatchNo || '—' }}</span>
              </template>
            </el-table-column>
            <el-table-column label="生产产品" min-width="180">
              <template #default="{ row }">
                <strong>{{ materialName(row) }}</strong>
                <small class="muted" style="display: block">
                  {{ row.materialCode || row.productCode || '—' }}
                </small>
              </template>
            </el-table-column>
            <el-table-column label="路线 / 来源" min-width="190">
              <template #default="{ row }">
                <span>{{ row.routeCode || '未绑定路线' }}</span>
                <small class="muted" style="display: block">
                  {{ row.sourceOrderNo || '无来源销售订单' }}
                </small>
              </template>
            </el-table-column>
            <el-table-column label="计划数量" width="105" align="right">
              <template #default="{ row }">{{ quantity(row.planQuantity || row.plannedQuantity) }}</template>
            </el-table-column>
            <el-table-column label="已报工" width="105" align="right">
              <template #default="{ row }">{{ quantity(reportNumber(row)) }}</template>
            </el-table-column>
            <el-table-column label="计划周期" width="190">
              <template #default="{ row }">
                {{ row.planStartDate || row.startDate || '—' }}
                <span class="muted">至</span>
                {{ row.planEndDate || row.dueDate || row.endDate || '—' }}
              </template>
            </el-table-column>
            <el-table-column label="车间 / 班次" min-width="160">
              <template #default="{ row }">
                {{ row.workshopName || '—' }}
                <small class="muted" style="display: block">{{ row.shiftName || '未指定班次' }}</small>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="100" align="center">
              <template #default="{ row }">
                <el-tag :type="displayStatus(row.status)[1]" size="small">
                  {{ row.statusName || displayStatus(row.status)[0] }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column
              v-if="
                can('production:release') ||
                  can('production:issue') ||
                  can('production:report') ||
                  can('production:finish')
              "
              label="业务操作"
              width="230"
              fixed="right"
            >
              <template #default="{ row }">
                <div class="erp-action-stack">
                  <el-button
                    v-if="row.status === 'DRAFT' && can('production:release')"
                    link
                    type="primary"
                    @click="release(row)"
                  >
                    下达
                  </el-button>
                  <el-button
                    v-if="
                      ['RELEASED', 'IN_PROGRESS'].includes(row.status) &&
                        can('production:issue')
                    "
                    link
                    type="primary"
                    @click="openAction(row, 'issue')"
                  >
                    领料
                  </el-button>
                  <el-button
                    v-if="
                      ['RELEASED', 'IN_PROGRESS'].includes(row.status) &&
                        can('production:report')
                    "
                    link
                    @click="openAction(row, 'report')"
                  >
                    报工
                  </el-button>
                  <el-button
                    v-if="row.status === 'IN_PROGRESS' && can('production:finish')"
                    link
                    type="success"
                    @click="openAction(row, 'finish')"
                  >
                    完工入库
                  </el-button>
                  <span v-if="row.status === 'DRAFT'" class="muted" style="font-size: 10px">
                    下达后可执行
                  </span>
                </div>
              </template>
            </el-table-column>
          </el-table>
          <TablePagination
            :page="page"
            :page-size="pageSize"
            :total="total"
            @change="changePage"
          />
        </template>

        <template v-else-if="activeTab === 'bom'">
          <div class="erp-filter-bar">
            <div>
              <h3 style="margin: 0">BOM 物料结构</h3>
              <span class="muted" style="font-size: 12px">生产工单创建时自动带出组件需求</span>
            </div>
            <router-link v-if="can('master:view')" to="/master-data" class="text-link">
              前往基础资料维护
            </router-link>
          </div>
          <el-table :data="boms">
            <el-table-column label="父项产品" min-width="180">
              <template #default="{ row }">
                <strong>{{ row.productName || '—' }}</strong>
                <small class="muted" style="display: block">{{ row.productCode || '' }}</small>
              </template>
            </el-table-column>
            <el-table-column label="BOM 编码" min-width="150">
              <template #default="{ row }">
                <code class="code-chip">{{ row.bomCode }}</code>
              </template>
            </el-table-column>
            <el-table-column prop="versionNo" label="版本" width="90" />
            <el-table-column label="组件数" width="90" align="right">
              <template #default="{ row }">{{ row.itemCount || 0 }}</template>
            </el-table-column>
            <el-table-column prop="effectiveDate" label="生效日期" width="120" />
          </el-table>
          <el-empty v-if="!boms.length" description="尚未维护 BOM" :image-size="72" />
        </template>

        <template v-else-if="activeTab === 'routes'">
          <div class="erp-filter-bar">
            <div>
              <h3 style="margin: 0">工艺路线</h3>
              <span class="muted" style="font-size: 12px">
                工单创建时会固定当前路线版本和工序快照
              </span>
            </div>
            <el-button v-if="can('production:route')" type="primary" @click="openRoute">
              新建工艺路线
            </el-button>
          </div>
          <el-table :data="productionConfig.routes" row-key="id">
            <el-table-column type="expand">
              <template #default="{ row }">
                <div style="padding: 8px 24px 20px">
                  <el-table :data="row.items || []" size="small">
                    <el-table-column prop="stepNo" label="步骤" width="70" />
                    <el-table-column prop="processCode" label="工序编码" width="130" />
                    <el-table-column prop="processName" label="工序名称" min-width="150" />
                    <el-table-column label="控制属性" width="170">
                      <template #default="{ row: item }">
                        <el-tag v-if="item.keyStep" size="small" type="warning">关键</el-tag>
                        <el-tag v-if="item.qcStep" size="small" type="success" style="margin-left: 4px">
                          质检
                        </el-tag>
                        <span v-if="!item.keyStep && !item.qcStep" class="muted">普通工序</span>
                      </template>
                    </el-table-column>
                    <el-table-column prop="equipmentType" label="设备类型" min-width="120" />
                    <el-table-column prop="standardParameters" label="标准参数" min-width="200" />
                  </el-table>
                </div>
              </template>
            </el-table-column>
            <el-table-column prop="routeCode" label="路线编码" min-width="140" />
            <el-table-column prop="routeName" label="路线名称" min-width="180" />
            <el-table-column label="产品" min-width="170">
              <template #default="{ row }">{{ row.productCode }} · {{ row.productName }}</template>
            </el-table-column>
            <el-table-column prop="versionNo" label="版本" width="90" />
            <el-table-column label="车间 / 产线" min-width="180">
              <template #default="{ row }">
                {{ row.workshopName || '—' }} / {{ row.lineName || '—' }}
              </template>
            </el-table-column>
            <el-table-column label="工序数" width="80" align="right">
              <template #default="{ row }">{{ (row.items || []).length }}</template>
            </el-table-column>
            <el-table-column label="状态" width="90" align="center">
              <template #default="{ row }">
                <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
                  {{ row.status === 1 ? '启用' : '停用' }}
                </el-tag>
              </template>
            </el-table-column>
          </el-table>
          <el-empty
            v-if="!productionConfig.routes.length"
            description="尚未维护工艺路线；仍可创建旧版无路线工单"
            :image-size="72"
          />
        </template>

        <template v-else>
          <div class="erp-filter-bar">
            <div>
              <h3 style="margin: 0">正向 / 反向批次追溯</h3>
              <span class="muted" style="font-size: 12px">
                可输入生产批次、成品入库批次或原料批次
              </span>
            </div>
            <div class="toolbar">
              <el-input
                v-model="traceBatchNo"
                clearable
                placeholder="例如 PB2026..."
                style="width: 260px"
                @keyup.enter="searchTrace"
              />
              <el-button type="primary" :loading="traceLoading" @click="searchTrace">
                查询追溯
              </el-button>
            </div>
          </div>

          <template v-if="traceResult">
            <div v-if="traceMatches.length > 1" style="margin-bottom: 14px">
              <span class="muted" style="margin-right: 10px">
                该原料批次涉及 {{ traceMatches.length }} 张工单：
              </span>
              <el-select
                :model-value="traceResult.workOrder?.productionBatchNo"
                style="width: 320px"
                @change="selectTraceMatch"
              >
                <el-option
                  v-for="item in traceMatches"
                  :key="item.workOrder?.id"
                  :label="`${item.workOrder?.workOrderNo} · ${item.workOrder?.productionBatchNo}`"
                  :value="item.workOrder?.productionBatchNo"
                />
              </el-select>
            </div>
            <el-descriptions :column="3" border style="margin-bottom: 18px">
              <el-descriptions-item label="工单">
                {{ traceResult.workOrder?.workOrderNo }}
              </el-descriptions-item>
              <el-descriptions-item label="生产批次">
                {{ traceResult.workOrder?.productionBatchNo }}
              </el-descriptions-item>
              <el-descriptions-item label="产品">
                {{ traceResult.workOrder?.productCode }} · {{ traceResult.workOrder?.productName }}
              </el-descriptions-item>
              <el-descriptions-item label="销售来源">
                {{ traceResult.workOrder?.sourceOrderNo || '无' }}
              </el-descriptions-item>
              <el-descriptions-item label="工艺路线">
                {{ traceResult.workOrder?.routeCode || '旧版无路线' }}
                {{ traceResult.workOrder?.routeVersion || '' }}
              </el-descriptions-item>
              <el-descriptions-item label="车间 / 产线 / 班次">
                {{ traceResult.workOrder?.workshopName || '—' }} /
                {{ traceResult.workOrder?.lineName || '—' }} /
                {{ traceResult.workOrder?.shiftName || '—' }}
              </el-descriptions-item>
            </el-descriptions>

            <h3>原料批次</h3>
            <el-table :data="traceResult.materialLots || []" size="small">
              <el-table-column prop="materialCode" label="物料编码" width="140" />
              <el-table-column prop="materialName" label="物料名称" min-width="160" />
              <el-table-column prop="batchNo" label="原料批次" min-width="140" />
              <el-table-column prop="warehouseName" label="仓库" min-width="120" />
              <el-table-column prop="locationCode" label="库位" width="100" />
              <el-table-column label="领用数量" width="110" align="right">
                <template #default="{ row }">{{ quantity(row.quantity) }}</template>
              </el-table-column>
            </el-table>

            <h3 style="margin-top: 22px">工序流转与报工</h3>
            <el-table :data="traceResult.reports || []" size="small">
              <el-table-column prop="stepNo" label="步骤" width="70" />
              <el-table-column prop="processName" label="工序" min-width="140" />
              <el-table-column prop="reportDate" label="日期" width="110" />
              <el-table-column label="投入 / 合格 / 不良" width="200">
                <template #default="{ row }">
                  {{ quantity(row.inputQuantity) }} / {{ quantity(row.goodQuantity) }} /
                  {{ quantity(row.defectQuantity) }}
                </template>
              </el-table-column>
              <el-table-column label="返工 / 报废" width="130">
                <template #default="{ row }">
                  {{ quantity(row.reworkQuantity) }} / {{ quantity(row.scrapQuantity) }}
                </template>
              </el-table-column>
              <el-table-column prop="equipmentName" label="设备" min-width="130" />
              <el-table-column prop="shiftName" label="班次" width="100" />
            </el-table>

            <h3 style="margin-top: 22px">成品入库批次</h3>
            <el-table :data="traceResult.finishedLots || []" size="small">
              <el-table-column prop="finishNo" label="完工单号" min-width="160" />
              <el-table-column prop="productionBatchNo" label="生产批次" min-width="150" />
              <el-table-column prop="finishedBatchNo" label="成品批次" min-width="150" />
              <el-table-column prop="finishDate" label="入库日期" width="115" />
              <el-table-column prop="locationCode" label="库位" width="100" />
              <el-table-column label="入库数量" width="110" align="right">
                <template #default="{ row }">{{ quantity(row.quantity) }}</template>
              </el-table-column>
            </el-table>
          </template>
          <el-empty v-else description="输入批次号后查看原料、工序与成品全链路" :image-size="88" />
        </template>
      </div>
    </section>
  </div>

  <el-dialog v-model="createVisible" title="新建生产工单" width="860px" destroy-on-close>
    <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
      <div class="form-grid form-grid-3">
        <el-form-item label="生产产品" prop="productId">
          <el-select
            v-model="form.productId"
            filterable
            style="width: 100%"
            @change="onProductChanged"
          >
            <el-option
              v-for="material in products.length ? products : materials"
              :key="material.id"
              :label="`${material.code || material.materialCode} · ${material.name || material.materialName}`"
              :value="material.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="计划数量" prop="plannedQuantity">
          <el-input-number v-model="form.plannedQuantity" :min="0.001" :precision="3" style="width: 100%" />
        </el-form-item>
        <el-form-item label="默认发料仓">
          <el-select v-model="form.warehouseId" style="width: 100%">
            <el-option
              v-for="warehouse in warehouses"
              :key="warehouse.id"
              :label="warehouse.warehouseName || warehouse.name"
              :value="warehouse.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="生产批次">
          <el-input v-model="form.productionBatchNo" placeholder="留空由系统生成" />
        </el-form-item>
        <el-form-item label="来源销售订单">
          <el-select v-model="form.sourceOrderId" filterable clearable style="width: 100%">
            <el-option
              v-for="order in sourceOrders"
              :key="order.id"
              :label="`${order.orderNo} · ${order.customerName}`"
              :value="order.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="工艺路线">
          <el-select v-model="form.routeId" clearable style="width: 100%">
            <el-option
              v-for="route in productionConfig.routes.filter(
                (item) => item.productId === form.productId && item.status === 1,
              )"
              :key="route.id"
              :label="routeLabel(route)"
              :value="route.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="生产车间">
          <el-select v-model="form.workshopId" clearable style="width: 100%">
            <el-option
              v-for="workshop in productionConfig.workshops"
              :key="workshop.id"
              :label="workshop.name"
              :value="workshop.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="生产线">
          <el-select v-model="form.lineId" clearable style="width: 100%">
            <el-option
              v-for="line in availableLines"
              :key="line.id"
              :label="line.name"
              :value="line.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="生产班次">
          <el-select v-model="form.shiftId" clearable style="width: 100%">
            <el-option
              v-for="shift in productionConfig.shifts"
              :key="shift.id"
              :label="shift.name"
              :value="shift.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="计划开始">
          <el-date-picker v-model="form.startDate" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="计划完成">
          <el-date-picker v-model="form.dueDate" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="优先级">
          <el-select v-model="form.priority" style="width: 100%">
            <el-option label="普通" value="NORMAL" />
            <el-option label="加急" value="URGENT" />
          </el-select>
        </el-form-item>
      </div>
      <p v-if="form.productId && !form.bomId" class="erp-quick-note">
        当前产品没有启用中的 BOM，需先在基础资料中建立 BOM。
      </p>
      <p v-else-if="form.bomId" class="erp-quick-note">
        已关联 BOM。创建工单时将自动生成物料需求快照；如选择工艺路线，会同时固定路线版本和全部工序。
      </p>
      <el-form-item label="备注" style="margin-top: 16px">
        <el-input v-model="form.remark" type="textarea" :rows="2" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="createVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitCreate">创建工单</el-button>
    </template>
  </el-dialog>

  <el-dialog v-model="actionVisible" :title="actionTitle" width="700px" destroy-on-close>
    <p class="erp-quick-note" style="margin-top: 0">
      工单：{{ rowNumber(actionOrder) }} · {{ materialName(actionOrder || {}) }}
    </p>

    <el-form v-if="actionType === 'issue'" :model="actionForm" label-position="top">
      <p class="erp-quick-note">
        系统将按 BOM 快照自动计算剩余领料量，从工单默认仓库按 FIFO 选择实际库位和原料批次，并保存每一笔批次耗用记录。库存不足时会整单回滚。
      </p>
    </el-form>

    <el-form v-else-if="actionType === 'report'" :model="actionForm" label-position="top">
      <div class="form-grid form-grid-3">
        <el-form-item label="工艺步骤">
          <el-select
            v-if="reportSteps.length"
            v-model="actionForm.stepNo"
            style="width: 100%"
            @change="onReportStepChanged"
          >
            <el-option
              v-for="step in reportSteps"
              :key="step.id"
              :label="`${step.stepNo}. ${step.processName}`"
              :value="step.stepNo"
            />
          </el-select>
          <el-input v-else v-model="actionForm.processName" placeholder="旧版工单可手工填写工序" />
        </el-form-item>
        <el-form-item label="投入数量">
          <el-input-number
            v-model="actionForm.inputQuantity"
            :min="0"
            :precision="3"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="报工数量">
          <el-input-number
            v-model="actionForm.goodQuantity"
            :min="0.001"
            :precision="3"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="不良数量">
          <el-input-number
            v-model="actionForm.defectQuantity"
            :min="0"
            :precision="3"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="返工数量">
          <el-input-number
            v-model="actionForm.reworkQuantity"
            :min="0"
            :precision="3"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="报废数量">
          <el-input-number
            v-model="actionForm.scrapQuantity"
            :min="0"
            :precision="3"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="设备">
          <el-select v-model="actionForm.equipmentId" clearable filterable style="width: 100%">
            <el-option
              v-for="equipment in availableEquipment"
              :key="equipment.id"
              :label="`${equipment.code} · ${equipment.name}`"
              :value="equipment.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="班次">
          <el-select v-model="actionForm.shiftId" clearable style="width: 100%">
            <el-option
              v-for="shift in productionConfig.shifts"
              :key="shift.id"
              :label="shift.name"
              :value="shift.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="工位">
          <el-input v-model="actionForm.workstation" placeholder="例如卷绕 3 号工位" />
        </el-form-item>
        <el-form-item label="开始时间">
          <el-date-picker
            v-model="actionForm.startedAt"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="结束时间">
          <el-date-picker
            v-model="actionForm.endedAt"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="报工日期">
          <el-date-picker v-model="actionForm.actionDate" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
      </div>
      <el-form-item label="备注">
        <el-input v-model="actionForm.remark" type="textarea" :rows="2" />
      </el-form-item>
    </el-form>

    <el-form v-else :model="actionForm" label-position="top">
      <div class="form-grid form-grid-3">
        <el-form-item label="成品入库仓库" required>
          <el-select v-model="actionForm.warehouseId" filterable style="width: 100%">
            <el-option
              v-for="warehouse in warehouses"
              :key="warehouse.id"
              :label="warehouse.name || warehouse.warehouseName"
              :value="warehouse.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="批次号">
          <el-input v-model="actionForm.batchNo" />
        </el-form-item>
        <el-form-item label="完工数量">
          <el-input-number
            v-model="actionForm.goodQuantity"
            :min="0.001"
            :precision="3"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="完工日期">
          <el-date-picker
            v-model="actionForm.actionDate"
            value-format="YYYY-MM-DD"
            style="width: 100%"
          />
        </el-form-item>
      </div>
      <el-form-item label="备注">
        <el-input v-model="actionForm.remark" type="textarea" :rows="2" />
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="actionVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitAction">
        确认{{ actionTitle }}
      </el-button>
    </template>
  </el-dialog>

  <el-dialog v-model="routeVisible" title="新建工艺路线" width="980px" destroy-on-close>
    <el-form ref="routeFormRef" :model="routeForm" label-position="top">
      <div class="form-grid form-grid-3">
        <el-form-item label="路线编码" required>
          <el-input v-model="routeForm.routeCode" placeholder="例如 ROUTE-CAP-01" />
        </el-form-item>
        <el-form-item label="路线名称" required>
          <el-input v-model="routeForm.routeName" placeholder="例如 引线电容标准工艺" />
        </el-form-item>
        <el-form-item label="版本">
          <el-input v-model="routeForm.versionNo" />
        </el-form-item>
        <el-form-item label="生产产品" required>
          <el-select v-model="routeForm.productId" filterable style="width: 100%">
            <el-option
              v-for="material in products.length ? products : materials"
              :key="material.id"
              :label="`${material.code || material.materialCode} · ${material.name || material.materialName}`"
              :value="material.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="生效日期">
          <el-date-picker
            v-model="routeForm.effectiveDate"
            value-format="YYYY-MM-DD"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="失效日期">
          <el-date-picker
            v-model="routeForm.expiryDate"
            value-format="YYYY-MM-DD"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="车间">
          <el-select v-model="routeForm.workshopId" clearable style="width: 100%">
            <el-option
              v-for="workshop in productionConfig.workshops"
              :key="workshop.id"
              :label="workshop.name"
              :value="workshop.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="生产线">
          <el-select v-model="routeForm.lineId" clearable style="width: 100%">
            <el-option
              v-for="line in productionConfig.lines.filter(
                (item) => !routeForm.workshopId || item.parentId === routeForm.workshopId,
              )"
              :key="line.id"
              :label="line.name"
              :value="line.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="routeForm.status" style="width: 100%">
            <el-option label="启用" :value="1" />
            <el-option label="停用" :value="0" />
          </el-select>
        </el-form-item>
      </div>

      <div class="erp-filter-bar" style="margin-top: 12px">
        <div>
          <h3 style="margin: 0">工序明细</h3>
          <span class="muted" style="font-size: 12px">
            步骤按编号依次流转；后道报工合格数不得超过前道已报合格数
          </span>
        </div>
        <el-button type="primary" plain @click="addRouteStep">添加工序</el-button>
      </div>
      <el-table :data="routeForm.items" size="small">
        <el-table-column label="步骤" width="70">
          <template #default="{ $index }">{{ $index + 1 }}</template>
        </el-table-column>
        <el-table-column label="工序" min-width="190">
          <template #default="{ row }">
            <el-select v-model="row.processId" filterable style="width: 100%">
              <el-option
                v-for="process in productionConfig.processes"
                :key="process.id"
                :label="`${process.code} · ${process.name}`"
                :value="process.id"
              />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="标准分钟" width="120">
          <template #default="{ row }">
            <el-input-number v-model="row.standardMinutes" :min="0" :precision="2" />
          </template>
        </el-table-column>
        <el-table-column label="关键/质检" width="140">
          <template #default="{ row }">
            <el-checkbox v-model="row.keyStep">关键</el-checkbox>
            <el-checkbox v-model="row.qcStep">质检</el-checkbox>
          </template>
        </el-table-column>
        <el-table-column label="设备类型" min-width="130">
          <template #default="{ row }">
            <el-input v-model="row.equipmentType" />
          </template>
        </el-table-column>
        <el-table-column label="标准参数" min-width="160">
          <template #default="{ row }">
            <el-input v-model="row.standardParameters" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="70">
          <template #default="{ $index }">
            <el-button link type="danger" @click="removeRouteStep($index)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-form-item label="路线说明" style="margin-top: 16px">
        <el-input v-model="routeForm.remark" type="textarea" :rows="2" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="routeVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitRoute">创建路线</el-button>
    </template>
  </el-dialog>
</template>
