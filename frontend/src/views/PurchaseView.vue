<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'
import { can } from '../auth'
import LineItemsEditor from '../components/LineItemsEditor.vue'
import TablePagination from '../components/TablePagination.vue'
import {
  displayStatus,
  listFrom,
  money,
  pageFrom,
  rowNumber,
} from '../utils/erp'

const loading = ref(false)
const saving = ref(false)
const activeTab = ref('orders')
const dialogVisible = ref(false)
const dialogType = ref('order')
const formRef = ref()
const requisitions = ref([])
const orders = ref([])
const receipts = ref([])
const materials = ref([])
const suppliers = ref([])
const warehouses = ref([])
const purchaseOrderRefs = ref([])
const purchaseOrderLoading = ref(false)
const summary = ref({
  requisitions: 0,
  orders: 0,
  pendingReceipts: 0,
})
const form = reactive(defaultForm())
const pages = reactive({
  requisitions: { page: 1, pageSize: 20, total: 0, keyword: '' },
  orders: { page: 1, pageSize: 20, total: 0, keyword: '' },
  receipts: { page: 1, pageSize: 20, total: 0, keyword: '' },
})

const tabConfig = {
  requisitions: { path: 'requisitions', rows: requisitions },
  orders: { path: 'orders', rows: orders },
  receipts: { path: 'receipts', rows: receipts },
}

const currentRows = computed(
  () =>
    ({
      requisitions: requisitions.value,
      orders: orders.value,
      receipts: receipts.value,
    })[activeTab.value] || [],
)

const currentPage = computed(() => pages[activeTab.value])

const dialogTitle = computed(
  () =>
    ({
      requisition: '新建采购申请',
      order: '新建采购订单',
      receipt: '新建到货入库单',
    })[dialogType.value],
)

const selectedOrder = computed(() =>
  purchaseOrderRefs.value.find((row) => row.id === form.orderId),
)
const rules = computed(() => ({
  supplierId:
    dialogType.value === 'order' ? [{ required: true, message: '请选择供应商', trigger: 'change' }] : [],
  warehouseId:
    dialogType.value === 'receipt'
      ? [{ required: true, message: '请选择入库仓库', trigger: 'change' }]
      : [],
}))

function defaultForm() {
  return {
    supplierId: null,
    orderId: null,
    warehouseId: null,
    applicantId: null,
    requiredDate: dateAfter(7),
    orderDate: new Date().toISOString().slice(0, 10),
    expectedDate: dateAfter(14),
    receiptDate: new Date().toISOString().slice(0, 10),
    locationCode: 'DEFAULT',
    remark: '',
    items: [],
  }
}

function dateAfter(days) {
  const day = new Date()
  day.setDate(day.getDate() + days)
  return day.toISOString().slice(0, 10)
}

function tabQuery(state) {
  const params = new URLSearchParams({
    page: String(state.page),
    pageSize: String(state.pageSize),
  })
  if (state.keyword.trim()) params.set('keyword', state.keyword.trim())
  return params.toString()
}

async function loadTab(type = activeTab.value) {
  const config = tabConfig[type]
  const state = pages[type]
  const result = await api.get(`/erp/purchase/${config.path}?${tabQuery(state)}`)
  const page = pageFrom(result, 'items')
  config.rows.value = page.items
  state.total = page.total
  state.page = page.page
  state.pageSize = page.pageSize
}

async function load() {
  loading.value = true
  try {
    const [master, summaryResult] = await Promise.all([
      api.get('/erp/master'),
      api.get('/erp/purchase/summary'),
    ])
    materials.value = listFrom(master, 'materials')
    suppliers.value = listFrom(master, 'suppliers')
    warehouses.value = listFrom(master, 'warehouses')
    summary.value = summaryResult || summary.value
    await Promise.all(Object.keys(tabConfig).map((type) => loadTab(type)))
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

function searchCurrent() {
  currentPage.value.page = 1
  loadTab(activeTab.value).catch((error) => ElMessage.error(error.message))
}

function changePage({ page, pageSize }) {
  currentPage.value.page = page
  currentPage.value.pageSize = pageSize
  loadTab(activeTab.value).catch((error) => ElMessage.error(error.message))
}

async function loadPurchaseOrderRefs(keyword = '') {
  purchaseOrderLoading.value = true
  try {
    const query = keyword.trim() ? `?keyword=${encodeURIComponent(keyword.trim())}` : ''
    purchaseOrderRefs.value = await api.get(`/erp/purchase/orders/references${query}`)
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    purchaseOrderLoading.value = false
  }
}

function openCreate(type) {
  dialogType.value = type
  Object.assign(form, defaultForm())
  if (type === 'receipt') {
    form.items = []
    loadPurchaseOrderRefs()
  }
  dialogVisible.value = true
}

function onOrderChanged(orderId) {
  form.items = []
  if (!orderId) return
}

async function submit() {
  try {
    await formRef.value?.validate()
  } catch {
    return
  }
  if (dialogType.value !== 'receipt' && !form.items.length) {
    ElMessage.warning('请至少添加一条物料明细')
    return
  }
  if (
    dialogType.value !== 'receipt' &&
    form.items.some((item) => !item.materialId || Number(item.quantity) <= 0)
  ) {
    ElMessage.warning('请完整填写物料和数量')
    return
  }
  if (dialogType.value === 'receipt' && !form.orderId) {
    ElMessage.warning('请选择来源采购订单')
    return
  }

  saving.value = true
  try {
    const endpoint = {
      requisition: '/erp/purchase/requisitions',
      order: '/erp/purchase/orders',
      receipt: '/erp/purchase/receipts',
    }[dialogType.value]
    await api.post(endpoint, payloadFor(dialogType.value))
    ElMessage.success(
      dialogType.value === 'receipt' ? '入库单已保存，确认入库后更新库存' : '单据已创建',
    )
    dialogVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

function payloadFor(type) {
  if (type === 'requisition') {
    return {
      applicantId: form.applicantId,
      requiredDate: form.requiredDate,
      remark: form.remark,
      items: form.items,
    }
  }
  if (type === 'order') {
    return {
      supplierId: form.supplierId,
      orderDate: form.orderDate,
      expectedDate: form.expectedDate,
      remark: form.remark,
      items: form.items,
    }
  }
  return {
    orderId: form.orderId,
    warehouseId: form.warehouseId,
    receiptDate: form.receiptDate,
    remark: form.remark,
  }
}

async function postReceipt(row) {
  try {
    await ElMessageBox.confirm(
      `确认将到货单“${rowNumber(row)}”过账入库吗？过账后库存数量将增加。`,
      '确认入库',
      { type: 'warning' },
    )
    await api.post(`/erp/purchase/receipts/${row.id}/post`, {})
    ElMessage.success('到货已入库')
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message)
  }
}

function documentDate(row) {
  return (
    row.orderDate ||
    row.requestDate ||
    row.receiptDate ||
    row.createdAt?.slice?.(0, 10) ||
    row.createdAt ||
    '—'
  )
}

function partner(row) {
  return row.supplierName || row.vendorName || row.applicantName || row.department || '—'
}

function itemsOf(row) {
  return row.items || row.details || row.lines || []
}

onMounted(load)
</script>

<template>
  <div v-loading="loading">
    <section class="erp-hero">
      <div>
        <p class="page-kicker">SOURCE TO STOCK</p>
        <h2>从采购申请到到货入库的一条清晰链路</h2>
        <p>采购申请、采购订单和到货单相互关联；到货单确认入库后同步生成库存余额与流水。</p>
      </div>
      <div class="erp-hero-mark">采</div>
    </section>

    <section class="erp-summary-grid">
      <article class="erp-summary-card">
        <span>采购申请</span>
        <strong>{{ summary.requisitions }}</strong>
        <small>待归集与执行的需求</small>
      </article>
      <article class="erp-summary-card">
        <span>采购订单</span>
        <strong>{{ summary.orders }}</strong>
        <small>已建立的供应承诺</small>
      </article>
      <article class="erp-summary-card">
        <span>待到货入库</span>
        <strong>{{ summary.pendingReceipts }}</strong>
        <small>过账后增加可用库存</small>
      </article>
      <article class="erp-summary-card">
        <span>供应商</span>
        <strong>{{ suppliers.length }}</strong>
        <small>可下单的合格供应来源</small>
      </article>
    </section>

    <section class="panel erp-panel">
      <el-tabs v-model="activeTab" class="erp-tabs">
        <el-tab-pane label="采购订单" name="orders" />
        <el-tab-pane label="采购申请" name="requisitions" />
        <el-tab-pane label="到货入库" name="receipts" />
      </el-tabs>

      <div class="erp-panel-body">
        <div class="erp-filter-bar">
          <div>
            <h3 style="margin: 0">
              {{ { orders: '采购订单', requisitions: '采购申请', receipts: '到货入库' }[activeTab] }}
            </h3>
            <span class="muted" style="font-size: 12px">共 {{ currentPage.total }} 张单据</span>
          </div>
          <div class="toolbar">
            <el-input
              v-model="currentPage.keyword"
              clearable
              placeholder="搜索单据号、供应商或状态"
              style="width: 250px"
              @keyup.enter="searchCurrent"
              @clear="searchCurrent"
            />
            <el-button @click="searchCurrent">查询</el-button>
            <el-button
              v-if="can('purchase:requisition')"
              @click="openCreate('requisition')"
            >
              新建申请
            </el-button>
            <el-button v-if="can('purchase:receipt')" @click="openCreate('receipt')">
              到货入库
            </el-button>
            <el-button
              v-if="can('purchase:order')"
              type="primary"
              @click="openCreate('order')"
            >
              新建采购订单
            </el-button>
          </div>
        </div>

        <el-table :data="currentRows">
          <el-table-column label="单据编号" min-width="155">
            <template #default="{ row }">
              <span class="document-no">{{ rowNumber(row) }}</span>
            </template>
          </el-table-column>
          <el-table-column :label="activeTab === 'requisitions' ? '申请部门' : '供应商'" min-width="160">
            <template #default="{ row }">{{ partner(row) }}</template>
          </el-table-column>
          <el-table-column label="业务日期" width="120">
            <template #default="{ row }">{{ documentDate(row) }}</template>
          </el-table-column>
          <el-table-column label="需求/预计到货" width="130">
            <template #default="{ row }">
              {{ row.requiredDate || row.expectedDate || row.expectedArrivalDate || '—' }}
            </template>
          </el-table-column>
          <el-table-column label="物料行" width="80" align="center">
            <template #default="{ row }">{{ itemsOf(row).length || row.itemCount || 0 }}</template>
          </el-table-column>
          <el-table-column label="含税金额" width="130" align="right">
            <template #default="{ row }">
              <span class="money">¥ {{ money(row.totalAmount || row.amount || 0) }}</span>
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
            v-if="activeTab === 'receipts' && can('purchase:receipt-post')"
            label="操作"
            width="125"
            fixed="right"
          >
            <template #default="{ row }">
              <el-button
                v-if="row.status !== 'POSTED' && row.status !== 'CANCELLED'"
                link
                type="primary"
                @click="postReceipt(row)"
              >
                确认入库
              </el-button>
              <span v-else class="muted">已处理</span>
            </template>
          </el-table-column>
        </el-table>
        <TablePagination
          :page="currentPage.page"
          :page-size="currentPage.pageSize"
          :total="currentPage.total"
          @change="changePage"
        />
      </div>
    </section>
  </div>

  <el-dialog v-model="dialogVisible" :title="dialogTitle" width="860px" destroy-on-close>
    <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
      <div v-if="dialogType === 'requisition'" class="form-grid">
        <el-form-item label="需求日期">
          <el-date-picker v-model="form.requiredDate" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
      </div>

      <div v-else-if="dialogType === 'order'" class="form-grid form-grid-3">
        <el-form-item label="供应商" prop="supplierId">
          <el-select v-model="form.supplierId" filterable style="width: 100%">
            <el-option
              v-for="supplier in suppliers"
              :key="supplier.id"
              :label="supplier.name || supplier.supplierName"
              :value="supplier.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="订单日期">
          <el-date-picker v-model="form.orderDate" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="预计到货">
          <el-date-picker v-model="form.expectedDate" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
      </div>

      <div v-else>
        <div class="form-grid form-grid-3">
          <el-form-item label="来源采购订单">
            <el-select
              v-model="form.orderId"
              filterable
              remote
              :remote-method="loadPurchaseOrderRefs"
              :loading="purchaseOrderLoading"
              clearable
              style="width: 100%"
              @change="onOrderChanged"
            >
              <el-option
                v-for="order in purchaseOrderRefs"
                :key="order.id"
                :label="`${rowNumber(order)} · ${partner(order)}`"
                :value="order.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="入库仓库" prop="warehouseId">
            <el-select v-model="form.warehouseId" filterable style="width: 100%">
              <el-option
                v-for="warehouse in warehouses"
                :key="warehouse.id"
                :label="warehouse.name || warehouse.warehouseName"
                :value="warehouse.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="库位">
            <el-input v-model="form.locationCode" />
          </el-form-item>
          <el-form-item label="到货日期">
            <el-date-picker v-model="form.receiptDate" value-format="YYYY-MM-DD" style="width: 100%" />
          </el-form-item>
        </div>
        <p v-if="selectedOrder" class="erp-quick-note">
          来源订单：{{ rowNumber(selectedOrder) }}。系统将按订单中尚未到货的物料自动生成到货明细，过账后更新库存。
        </p>
      </div>

      <LineItemsEditor
        v-if="dialogType !== 'receipt'"
        v-model="form.items"
        :materials="materials"
        :show-price="dialogType === 'order'"
        show-remark
        quantity-label="数量"
      />
      <el-form-item label="备注" style="margin-top: 16px">
        <el-input v-model="form.remark" type="textarea" :rows="2" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="dialogVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">保存单据</el-button>
    </template>
  </el-dialog>
</template>
