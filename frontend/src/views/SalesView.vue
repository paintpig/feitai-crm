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
const orders = ref([])
const deliveries = ref([])
const returns = ref([])
const materials = ref([])
const customers = ref([])
const warehouses = ref([])
const salesOrderRefs = ref([])
const deliveryRefs = ref([])
const salesOrderRefsLoading = ref(false)
const deliveryRefsLoading = ref(false)
const summary = ref({
  orders: 0,
  pendingDeliveries: 0,
  returns: 0,
})
const form = reactive(defaultForm())
const pages = reactive({
  orders: { page: 1, pageSize: 20, total: 0, keyword: '' },
  deliveries: { page: 1, pageSize: 20, total: 0, keyword: '' },
  returns: { page: 1, pageSize: 20, total: 0, keyword: '' },
})

const tabConfig = {
  orders: { path: 'orders', rows: orders },
  deliveries: { path: 'deliveries', rows: deliveries },
  returns: { path: 'returns', rows: returns },
}

const currentRows = computed(
  () =>
    ({
      orders: orders.value,
      deliveries: deliveries.value,
      returns: returns.value,
    })[activeTab.value] || [],
)

const currentPage = computed(() => pages[activeTab.value])

const dialogTitle = computed(
  () =>
    ({
      order: '新建销售订单',
      delivery: '新建销售出库',
      return: '新建销售退货',
    })[dialogType.value],
)

const rules = computed(() => ({
  customerId:
    dialogType.value === 'order' ? [{ required: true, message: '请选择客户', trigger: 'change' }] : [],
  warehouseId:
    dialogType.value === 'delivery' || dialogType.value === 'return'
      ? [{ required: true, message: '请选择仓库', trigger: 'change' }]
      : [],
}))

function defaultForm() {
  return {
    customerId: null,
    orderId: null,
    deliveryId: null,
    warehouseId: null,
    orderDate: new Date().toISOString().slice(0, 10),
    deliveryDate: new Date().toISOString().slice(0, 10),
    expectedDate: dateAfter(7),
    returnDate: new Date().toISOString().slice(0, 10),
    locationCode: 'DEFAULT',
    reason: '',
    remark: '',
    items: [],
  }
}

function dateAfter(days) {
  const date = new Date()
  date.setDate(date.getDate() + days)
  return date.toISOString().slice(0, 10)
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
  const result = await api.get(`/erp/sales/${config.path}?${tabQuery(state)}`)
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
      api.get('/erp/sales/summary'),
    ])
    materials.value = listFrom(master, 'materials')
    customers.value = listFrom(master, 'customers')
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

async function loadSalesOrderRefs(keyword = '') {
  salesOrderRefsLoading.value = true
  try {
    const query = keyword.trim() ? `?keyword=${encodeURIComponent(keyword.trim())}` : ''
    salesOrderRefs.value = await api.get(`/erp/sales/orders/references${query}`)
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    salesOrderRefsLoading.value = false
  }
}

async function loadDeliveryRefs(keyword = '') {
  deliveryRefsLoading.value = true
  try {
    const query = keyword.trim() ? `?keyword=${encodeURIComponent(keyword.trim())}` : ''
    deliveryRefs.value = await api.get(`/erp/sales/deliveries/references${query}`)
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    deliveryRefsLoading.value = false
  }
}

function openCreate(type) {
  dialogType.value = type
  Object.assign(form, defaultForm())
  if (type === 'delivery') loadSalesOrderRefs()
  if (type === 'return') loadDeliveryRefs()
  dialogVisible.value = true
}

function onOrderChanged(orderId) {
  form.items = []
  if (!orderId) return
  const order = salesOrderRefs.value.find((row) => row.id === orderId)
  form.customerId = order?.customerId || form.customerId
}

function onDeliveryChanged(deliveryId) {
  form.items = []
  if (!deliveryId) return
  const delivery = deliveryRefs.value.find((row) => row.id === deliveryId)
  form.customerId = delivery?.customerId || form.customerId
}

async function submit() {
  try {
    await formRef.value?.validate()
  } catch {
    return
  }
  if (dialogType.value === 'order' && !form.items.length) {
    ElMessage.warning('请至少添加一条物料明细')
    return
  }
  if (
    dialogType.value === 'order' &&
    form.items.some((item) => !item.materialId || Number(item.quantity) <= 0)
  ) {
    ElMessage.warning('请完整填写物料和数量')
    return
  }
  if (dialogType.value === 'delivery' && !form.orderId) {
    ElMessage.warning('请选择来源销售订单')
    return
  }
  if (dialogType.value === 'return' && !form.deliveryId) {
    ElMessage.warning('请选择已过账的销售出库单')
    return
  }

  saving.value = true
  try {
    const endpoint = {
      order: '/erp/sales/orders',
      delivery: '/erp/sales/deliveries',
      return: '/erp/sales/returns',
    }[dialogType.value]
    await api.post(endpoint, payloadFor(dialogType.value))
    ElMessage.success(
      dialogType.value === 'delivery'
        ? '出库单已保存，确认出库后扣减库存'
        : dialogType.value === 'return'
          ? '退货单已保存，确认退货后恢复库存'
          : '销售订单已创建',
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
  if (type === 'order') {
    return {
      customerId: form.customerId,
      orderDate: form.orderDate,
      deliveryDate: form.expectedDate,
      remark: form.remark,
      items: form.items,
    }
  }
  if (type === 'delivery') {
    return {
      orderId: form.orderId,
      warehouseId: form.warehouseId,
      deliveryDate: form.deliveryDate,
      remark: form.remark,
    }
  }
  return {
    deliveryId: form.deliveryId,
    warehouseId: form.warehouseId,
    returnDate: form.returnDate,
    reason: form.reason,
  }
}

async function postDocument(row, type) {
  const isDelivery = type === 'delivery'
  try {
    await ElMessageBox.confirm(
      isDelivery
        ? `确认出库单“${rowNumber(row)}”扣减库存吗？库存不足时系统将拒绝过账。`
        : `确认退货单“${rowNumber(row)}”恢复库存吗？`,
      isDelivery ? '确认销售出库' : '确认销售退货',
      { type: 'warning' },
    )
    await api.post(`/erp/sales/${isDelivery ? 'deliveries' : 'returns'}/${row.id}/post`, {})
    ElMessage.success(isDelivery ? '销售出库已过账' : '销售退货已入库')
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message)
  }
}

function partner(row) {
  return row.customerName || row.customer || '—'
}

function businessDate(row) {
  return (
    row.orderDate ||
    row.deliveryDate ||
    row.returnDate ||
    row.createdAt?.slice?.(0, 10) ||
    row.createdAt ||
    '—'
  )
}

function dialogActions(type) {
  openCreate(type)
}

onMounted(load)
</script>

<template>
  <div v-loading="loading">
    <section class="erp-hero">
      <div>
        <p class="page-kicker">ORDER TO CASH · DELIVERY CONTROL</p>
        <h2>销售订单、出库与退货共用同一份库存账</h2>
        <p>订单承接客户需求，销售出库在过账时校验并扣减库存，退货过账后恢复库存并留下可追溯流水。</p>
      </div>
      <div class="erp-hero-mark">销</div>
    </section>

    <section class="erp-summary-grid">
      <article class="erp-summary-card">
        <span>销售订单</span>
        <strong>{{ summary.orders }}</strong>
        <small>当前已登记客户订单</small>
      </article>
      <article class="erp-summary-card">
        <span>待出库</span>
        <strong>{{ summary.pendingDeliveries }}</strong>
        <small>过账后正式扣减库存</small>
      </article>
      <article class="erp-summary-card">
        <span>销售退货</span>
        <strong>{{ summary.returns }}</strong>
        <small>确认后恢复可用库存</small>
      </article>
      <article class="erp-summary-card">
        <span>客户数量</span>
        <strong>{{ customers.length }}</strong>
        <small>可建立销售订单的客户</small>
      </article>
    </section>

    <section class="panel erp-panel">
      <el-tabs v-model="activeTab" class="erp-tabs">
        <el-tab-pane label="销售订单" name="orders" />
        <el-tab-pane label="销售出库" name="deliveries" />
        <el-tab-pane label="销售退货" name="returns" />
      </el-tabs>

      <div class="erp-panel-body">
        <div class="erp-filter-bar">
          <div>
            <h3 style="margin: 0">
              {{ { orders: '销售订单', deliveries: '销售出库', returns: '销售退货' }[activeTab] }}
            </h3>
            <span class="muted" style="font-size: 12px">共 {{ currentPage.total }} 张单据</span>
          </div>
          <div class="toolbar">
            <el-input
              v-model="currentPage.keyword"
              clearable
              placeholder="搜索单据号、客户或状态"
              style="width: 250px"
              @keyup.enter="searchCurrent"
              @clear="searchCurrent"
            />
            <el-button @click="searchCurrent">查询</el-button>
            <el-button v-if="can('sales:return')" @click="dialogActions('return')">
              新建退货
            </el-button>
            <el-button v-if="can('sales:delivery')" @click="dialogActions('delivery')">
              新建出库
            </el-button>
            <el-button
              v-if="can('sales:order')"
              type="primary"
              @click="dialogActions('order')"
            >
              新建销售订单
            </el-button>
          </div>
        </div>

        <el-table :data="currentRows">
          <el-table-column label="单据编号" min-width="155">
            <template #default="{ row }">
              <span class="document-no">{{ rowNumber(row) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="客户" min-width="170">
            <template #default="{ row }">{{ partner(row) }}</template>
          </el-table-column>
          <el-table-column label="业务日期" width="120">
            <template #default="{ row }">{{ businessDate(row) }}</template>
          </el-table-column>
          <el-table-column label="交期 / 退货原因" min-width="150">
            <template #default="{ row }">
              {{ row.expectedDate || row.deliveryDate || row.reason || '—' }}
            </template>
          </el-table-column>
          <el-table-column label="物料行" width="80" align="center">
            <template #default="{ row }">
              {{ (row.items || row.details || []).length || row.itemCount || 0 }}
            </template>
          </el-table-column>
          <el-table-column label="金额" width="130" align="right">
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
            v-if="
              activeTab !== 'orders' &&
                ((activeTab === 'deliveries' && can('sales:delivery-post')) ||
                  (activeTab === 'returns' && can('sales:return-post')))
            "
            label="操作"
            width="125"
            fixed="right"
          >
            <template #default="{ row }">
              <el-button
                v-if="
                  row.status !== 'POSTED' &&
                    row.status !== 'CANCELLED' &&
                    ((activeTab === 'deliveries' && can('sales:delivery-post')) ||
                      (activeTab === 'returns' && can('sales:return-post')))
                "
                link
                type="primary"
                @click="postDocument(row, activeTab === 'deliveries' ? 'delivery' : 'return')"
              >
                {{ activeTab === 'deliveries' ? '确认出库' : '确认退货' }}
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
      <div v-if="dialogType === 'order'" class="form-grid form-grid-3">
        <el-form-item label="客户" prop="customerId">
          <el-select v-model="form.customerId" filterable style="width: 100%">
            <el-option
              v-for="customer in customers"
              :key="customer.id"
              :label="customer.name || customer.customerName"
              :value="customer.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="订单日期">
          <el-date-picker v-model="form.orderDate" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="客户交期">
          <el-date-picker v-model="form.expectedDate" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
      </div>

      <div v-else-if="dialogType === 'delivery'">
        <div class="form-grid form-grid-3">
          <el-form-item label="来源销售订单">
            <el-select
              v-model="form.orderId"
              filterable
              remote
              :remote-method="loadSalesOrderRefs"
              :loading="salesOrderRefsLoading"
              clearable
              style="width: 100%"
              @change="onOrderChanged"
            >
              <el-option
                v-for="order in salesOrderRefs"
                :key="order.id"
                :label="`${rowNumber(order)} · ${partner(order)}`"
                :value="order.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="出库仓库" prop="warehouseId">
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
          <el-form-item label="出库日期">
            <el-date-picker v-model="form.deliveryDate" value-format="YYYY-MM-DD" style="width: 100%" />
          </el-form-item>
        </div>
        <p class="erp-quick-note">
          选择销售订单后，系统按订单中尚未出库的物料自动生成出库明细，过账时校验并扣减库存。
        </p>
      </div>

      <div v-else>
        <div class="form-grid form-grid-3">
          <el-form-item label="来源出库单">
            <el-select
              v-model="form.deliveryId"
              filterable
              remote
              :remote-method="loadDeliveryRefs"
              :loading="deliveryRefsLoading"
              clearable
              style="width: 100%"
              @change="onDeliveryChanged"
            >
              <el-option
                v-for="delivery in deliveryRefs"
                :key="delivery.id"
                :label="`${rowNumber(delivery)} · ${partner(delivery)}`"
                :value="delivery.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="退货入库仓库" prop="warehouseId">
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
          <el-form-item label="退货日期">
            <el-date-picker v-model="form.returnDate" value-format="YYYY-MM-DD" style="width: 100%" />
          </el-form-item>
          <el-form-item label="退货原因">
            <el-input v-model="form.reason" />
          </el-form-item>
        </div>
      </div>

      <LineItemsEditor
        v-if="dialogType === 'order'"
        v-model="form.items"
        :materials="materials"
        show-price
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
