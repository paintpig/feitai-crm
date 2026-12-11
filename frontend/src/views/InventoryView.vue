<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api'
import { listFrom, materialName, money, quantity } from '../utils/erp'

const loading = ref(false)
const activeTab = ref('balances')
const keyword = ref('')
const stocks = ref([])
const logs = ref([])

const filteredStocks = computed(() => {
  const needle = keyword.value.trim().toLowerCase()
  if (!needle) return stocks.value
  return stocks.value.filter((row) =>
    [
      row.materialCode,
      row.materialName,
      row.warehouseName,
      row.locationCode,
      row.batchNo,
    ]
      .filter(Boolean)
      .some((value) => String(value).toLowerCase().includes(needle)),
  )
})

const filteredLogs = computed(() => {
  const needle = keyword.value.trim().toLowerCase()
  if (!needle) return logs.value
  return logs.value.filter((row) =>
    [
      row.bizNo,
      row.documentNo,
      row.bizType,
      row.materialCode,
      row.materialName,
      row.warehouseName,
    ]
      .filter(Boolean)
      .some((value) => String(value).toLowerCase().includes(needle)),
  )
})

const totalQuantity = computed(() =>
  stocks.value.reduce((sum, row) => sum + Number(row.quantity ?? row.stockQuantity ?? 0), 0),
)

const totalValue = computed(() =>
  stocks.value.reduce((sum, row) => {
    const value = row.stockAmount ?? row.stockValue ?? row.inventoryValue
    if (value != null) return sum + Number(value)
    return (
      sum +
      Number(row.quantity ?? row.stockQuantity ?? 0) *
        Number(row.unitCost ?? row.averageCost ?? row.costPrice ?? 0)
    )
  }, 0),
)

const warehouseCount = computed(
  () => new Set(stocks.value.map((row) => row.warehouseId || row.warehouseName).filter(Boolean)).size,
)

const batchCount = computed(
  () => new Set(stocks.value.map((row) => row.batchNo || row.batch).filter(Boolean)).size,
)

async function load() {
  loading.value = true
  try {
    const [balances, history] = await Promise.all([
      api.get('/erp/inventory'),
      api.get('/erp/inventory/logs'),
    ])
    stocks.value = listFrom(balances, 'stocks')
    logs.value = listFrom(history, 'logs')
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

function stockNumber(row, keys) {
  for (const key of keys) {
    if (row[key] != null) return Number(row[key])
  }
  return 0
}

function actionLabel(row) {
  return row.bizTypeName || row.bizType || row.changeType || '库存变动'
}

onMounted(load)
</script>

<template>
  <div v-loading="loading">
    <section class="erp-hero">
      <div>
        <p class="page-kicker">INVENTORY CONTROL TOWER</p>
        <h2>库存余额与每一笔出入库动作都可追溯</h2>
        <p>按物料、仓库、库位和批次管理库存；采购入库、生产领料与完工、销售出库和退货均同步更新流水。</p>
      </div>
      <div class="erp-hero-mark">库</div>
    </section>

    <section class="erp-summary-grid">
      <article class="erp-summary-card">
        <span>库存总量</span>
        <strong>{{ quantity(totalQuantity) }}</strong>
        <small>跨物料、仓库汇总</small>
      </article>
      <article class="erp-summary-card">
        <span>库存金额</span>
        <strong>¥ {{ money(totalValue) }}</strong>
        <small>按当前成本口径估算</small>
      </article>
      <article class="erp-summary-card">
        <span>有库存仓库</span>
        <strong>{{ warehouseCount }}</strong>
        <small>参与当前库存的仓库</small>
      </article>
      <article class="erp-summary-card">
        <span>批次数量</span>
        <strong>{{ batchCount }}</strong>
        <small>有批次库存的明细</small>
      </article>
    </section>

    <section class="panel erp-panel">
      <el-tabs v-model="activeTab" class="erp-tabs">
        <el-tab-pane label="库存余额" name="balances" />
        <el-tab-pane label="库存流水" name="logs" />
      </el-tabs>

      <div class="erp-panel-body">
        <div class="erp-filter-bar">
          <div class="toolbar">
            <el-input
              v-model="keyword"
              clearable
              placeholder="搜索物料、仓库、库位或批次"
              style="width: 290px"
            />
            <el-button @click="load">刷新</el-button>
          </div>
          <span class="muted" style="font-size: 12px">
            {{ activeTab === 'balances' ? filteredStocks.length : filteredLogs.length }} 条记录
          </span>
        </div>

        <el-table v-if="activeTab === 'balances'" :data="filteredStocks">
          <el-table-column label="物料" min-width="190">
            <template #default="{ row }">
              <strong>{{ materialName(row) }}</strong>
              <small class="muted" style="display: block">{{ row.materialCode || row.code || '—' }}</small>
            </template>
          </el-table-column>
          <el-table-column prop="specification" label="规格型号" min-width="140" />
          <el-table-column label="仓库 / 库位" min-width="150">
            <template #default="{ row }">
              <span>{{ row.warehouseName || row.warehouse || '—' }}</span>
              <small class="muted" style="display: block">
                {{ row.locationName || row.locationCode || row.location || '默认库位' }}
              </small>
            </template>
          </el-table-column>
          <el-table-column label="批次" width="130">
            <template #default="{ row }">{{ row.batchNo || row.batch || '—' }}</template>
          </el-table-column>
          <el-table-column label="在库数量" width="120" align="right">
            <template #default="{ row }">
              <strong>{{ quantity(stockNumber(row, ['quantity', 'stockQuantity', 'onHandQuantity'])) }}</strong>
            </template>
          </el-table-column>
          <el-table-column label="可用数量" width="120" align="right">
            <template #default="{ row }">
              {{ quantity(stockNumber(row, ['availableQuantity', 'availableQty', 'availableQuantityBase'])) }}
            </template>
          </el-table-column>
          <el-table-column label="成本单价" width="110" align="right">
            <template #default="{ row }">
              ¥ {{ money(row.unitCost ?? row.averageCost ?? row.costPrice) }}
            </template>
          </el-table-column>
          <el-table-column label="库存金额" width="120" align="right">
            <template #default="{ row }">
              <span class="money">
                ¥
                {{
                  money(
                    row.stockAmount ??
                      row.stockValue ??
                      stockNumber(row, ['quantity', 'stockQuantity']) *
                        Number(row.unitCost ?? row.averageCost ?? row.costPrice ?? 0),
                  )
                }}
              </span>
            </template>
          </el-table-column>
        </el-table>

        <el-table v-else :data="filteredLogs">
          <el-table-column label="发生时间" width="165">
            <template #default="{ row }">
              {{ row.bizTime || row.occurredAt || row.createdAt || '—' }}
            </template>
          </el-table-column>
          <el-table-column label="业务类型" width="110">
            <template #default="{ row }">
              <el-tag size="small" effect="plain">{{ actionLabel(row) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="业务单号" min-width="150">
            <template #default="{ row }">
              <span class="document-no">{{ row.bizNo || row.documentNo || '—' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="物料" min-width="170">
            <template #default="{ row }">{{ materialName(row) }}</template>
          </el-table-column>
          <el-table-column label="仓库" min-width="120">
            <template #default="{ row }">{{ row.warehouseName || '—' }}</template>
          </el-table-column>
          <el-table-column label="变动数量" width="110" align="right">
            <template #default="{ row }">
              <strong :class="{ 'text-success': Number(row.quantity || row.changeQuantity) >= 0 }">
                {{ Number(row.quantity || row.changeQuantity || 0) > 0 ? '+' : '' }}
                {{ quantity(row.quantity ?? row.changeQuantity) }}
              </strong>
            </template>
          </el-table-column>
          <el-table-column label="结存" width="100" align="right">
            <template #default="{ row }">{{ quantity(row.stockAfter ?? row.balanceQuantity) }}</template>
          </el-table-column>
          <el-table-column prop="remark" label="备注" min-width="150" />
        </el-table>
      </div>
    </section>
  </div>
</template>

<style scoped>
.text-success {
  color: #18835b;
}
</style>
