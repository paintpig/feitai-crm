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
const actionVisible = ref(false)
const actionType = ref('issue')
const actionOrder = ref(null)
const formRef = ref()
const workOrders = ref([])
const keyword = ref('')
const page = ref(1)
const pageSize = ref(20)
const total = ref(0)
const materials = ref([])
const warehouses = ref([])
const boms = ref([])
const summary = ref({})
const form = reactive(defaultForm())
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

function defaultForm() {
  return {
    productId: null,
    bomId: null,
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
    goodQuantity: 0,
    defectQuantity: 0,
    actionDate: new Date().toISOString().slice(0, 10),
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
    const [master, orderList, summaryResult] = await Promise.all([
      api.get('/erp/master'),
      api.get(`/erp/production/work-orders?${params}`),
      api.get('/erp/production/summary'),
    ])
    materials.value = listFrom(master, 'materials')
    warehouses.value = listFrom(master, 'warehouses')
    boms.value = listFrom(master, 'boms')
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
  form.bomId =
    boms.value.find((row) => row.productId === productId && row.status === 'ACTIVE')?.id || null
}

function openCreate() {
  Object.assign(form, defaultForm())
  form.warehouseId = warehouses.value[0]?.id || null
  createVisible.value = true
}

async function submitCreate() {
  await formRef.value.validate()
  if (!form.bomId) {
    ElMessage.warning('该产品没有启用中的 BOM，请先在基础资料中维护')
    return
  }
  saving.value = true
  try {
    await api.post('/erp/production/work-orders', {
      productId: form.productId,
      bomId: form.bomId,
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

function openAction(row, type) {
  actionOrder.value = row
  actionType.value = type
  Object.assign(actionForm, defaultAction())
  if (type === 'issue') {
    actionForm.warehouseId = row.warehouseId || null
  } else if (type === 'report') {
    actionForm.goodQuantity = Number(row.plannedQuantity || 0) - Number(row.completedQuantity || 0)
  } else {
    actionForm.warehouseId = row.warehouseId || warehouses.value[0]?.id || null
    actionForm.goodQuantity =
      Number(row.plannedQuantity || 0) - Number(row.completedQuantity || 0)
  }
  actionVisible.value = true
}

async function submitAction() {
  saving.value = true
  try {
    await api.post(
      `/erp/production/work-orders/${actionOrder.value.id}/${actionType.value}`,
      actionType.value === 'report'
        ? {
            processName: actionForm.processName,
            goodQuantity: actionForm.goodQuantity,
            defectQuantity: actionForm.defectQuantity,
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
                placeholder="搜索工单号或产品"
                style="width: 240px"
                @keyup.enter="search"
                @clear="search"
              />
              <el-button @click="search">查询</el-button>
              <el-button v-if="can('production:edit')" type="primary" @click="openCreate">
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
            <el-table-column label="生产产品" min-width="180">
              <template #default="{ row }">
                <strong>{{ materialName(row) }}</strong>
                <small class="muted" style="display: block">
                  {{ row.materialCode || row.productCode || '—' }}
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
            <el-table-column prop="warehouseName" label="默认发料仓" min-width="130" />
            <el-table-column label="状态" width="100" align="center">
              <template #default="{ row }">
                <el-tag :type="displayStatus(row.status)[1]" size="small">
                  {{ row.statusName || displayStatus(row.status)[0] }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column v-if="can('production:edit')" label="业务操作" width="230" fixed="right">
              <template #default="{ row }">
                <div class="erp-action-stack">
                  <el-button
                    v-if="row.status === 'DRAFT'"
                    link
                    type="primary"
                    @click="release(row)"
                  >
                    下达
                  </el-button>
                  <el-button
                    v-if="['RELEASED', 'IN_PROGRESS'].includes(row.status)"
                    link
                    type="primary"
                    @click="openAction(row, 'issue')"
                  >
                    领料
                  </el-button>
                  <el-button
                    v-if="['RELEASED', 'IN_PROGRESS'].includes(row.status)"
                    link
                    @click="openAction(row, 'report')"
                  >
                    报工
                  </el-button>
                  <el-button
                    v-if="row.status === 'IN_PROGRESS'"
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

        <template v-else>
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
        已关联 BOM。创建工单时将自动生成物料需求快照并按计划数量计算领料需求。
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
        系统将按 BOM 快照自动计算剩余领料量，从工单默认仓库一次性发料并扣减库存。库存不足时会拒绝领料。
      </p>
    </el-form>

    <el-form v-else-if="actionType === 'report'" :model="actionForm" label-position="top">
      <div class="form-grid form-grid-3">
        <el-form-item label="工序">
          <el-input v-model="actionForm.processName" placeholder="例如卷绕、组立、检测" />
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
</template>
