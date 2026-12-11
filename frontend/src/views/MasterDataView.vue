<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'
import { can } from '../auth'
import LineItemsEditor from '../components/LineItemsEditor.vue'
import { listFrom, money } from '../utils/erp'

const loading = ref(false)
const saving = ref(false)
const activeTab = ref('materials')
const dialogVisible = ref(false)
const editingId = ref(null)
const formRef = ref()
const master = reactive({
  materials: [],
  suppliers: [],
  customers: [],
  warehouses: [],
  boms: [],
})
const form = reactive(defaultForm())

const tabConfig = {
  materials: { endpoint: 'materials', title: '物料主档', action: '新增物料' },
  suppliers: { endpoint: 'suppliers', title: '供应商档案', action: '新增供应商' },
  customers: { endpoint: 'customers', title: '客户档案', action: '新增客户' },
  warehouses: { endpoint: 'warehouses', title: '仓库与库位', action: '新增仓库' },
  boms: { endpoint: 'boms', title: '产品 BOM', action: '新增 BOM' },
}

const currentConfig = computed(() => tabConfig[activeTab.value])
const currentRows = computed(() => master[activeTab.value] || [])
const materialOptions = computed(() => master.materials || [])

const rules = {
  code: [{ required: true, message: '请输入编码', trigger: 'blur' }],
  name: [{ required: true, message: '请输入名称', trigger: 'blur' }],
}

function defaultForm() {
  return {
    code: '',
    name: '',
    category: '原材料',
    specification: '',
    unit: 'PCS',
    standardPrice: 0,
    contactName: '',
    phone: '',
    address: '',
    location: '',
    parentMaterialId: null,
    componentMaterialId: null,
    quantity: 1,
    lossRate: 0,
    enabled: true,
    bomCode: '',
    productId: null,
    versionNo: 'V1.0',
    effectiveDate: new Date().toISOString().slice(0, 10),
    bomItems: [],
  }
}

async function load() {
  loading.value = true
  try {
    const result = await api.get('/erp/master')
    for (const key of Object.keys(master)) {
      master[key] = listFrom(result, key)
    }
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

function isEnabled(row) {
  if (typeof row.enabled === 'boolean') return row.enabled
  if (typeof row.isEnabled === 'boolean') return row.isEnabled
  return row.status !== 0
}

function openCreate() {
  editingId.value = null
  Object.assign(form, defaultForm())
  dialogVisible.value = true
}

async function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, defaultForm(), {
    code:
      row.code ||
      row.materialCode ||
      row.supplierCode ||
      row.customerCode ||
      row.warehouseCode ||
      row.bomCode ||
      '',
    name: row.name || row.materialName || row.supplierName || row.customerName || row.warehouseName || '',
    category: row.categoryName || row.category || '原材料',
    specification: row.specification || '',
    unit: row.unitCode || row.unit || 'PCS',
    standardPrice: Number(row.standardCost || row.standardPrice || row.price || 0),
    contactName: row.contactName || row.contact || '',
    phone: row.mobile || row.phone || '',
    address: row.address || '',
    location: row.address || row.location || row.locationCode || '',
    enabled: row.status == null ? isEnabled(row) : row.status === 1,
    bomCode: row.bomCode || '',
    productId: row.productId || null,
    versionNo: row.versionNo || 'V1.0',
    effectiveDate: row.effectiveDate || new Date().toISOString().slice(0, 10),
    bomItems: [],
  })
  if (activeTab.value === 'boms') {
    try {
      const detail = await api.get(`/erp/master/boms/${row.id}`)
      form.bomItems = (detail.items || []).map((item) => ({
        materialId: item.materialId,
        quantity: Number(item.quantity || 1),
        unitPrice: 0,
        batchNo: '',
        remark: '',
      }))
    } catch (error) {
      ElMessage.error(error.message)
      return
    }
  }
  dialogVisible.value = true
}

async function submit() {
  let payload
  if (activeTab.value === 'boms') {
    if (!form.bomCode.trim() || !form.productId || !form.bomItems.length) {
      ElMessage.warning('请填写 BOM 编码、父项产品并至少添加一条组件')
      return
    }
    payload = {
      bomCode: form.bomCode.trim(),
      productId: form.productId,
      versionNo: form.versionNo,
      status: 'ACTIVE',
      effectiveDate: form.effectiveDate,
      remark: '',
      items: form.bomItems.map((item, index) => ({
        materialId: item.materialId,
        quantity: item.quantity,
        lossRate: 0,
        sortNo: index,
      })),
    }
  } else {
    try {
      await formRef.value.validate()
    } catch {
      return
    }
    payload = payloadFor(activeTab.value)
  }

  saving.value = true
  try {
    const path = `/erp/master/${currentConfig.value.endpoint}`
    if (editingId.value) {
      await api.put(`${path}/${editingId.value}`, payload)
    } else {
      await api.post(path, payload)
    }
    ElMessage.success(editingId.value ? '资料已更新' : '资料已创建')
    dialogVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

function payloadFor(type) {
  const status = form.enabled ? 1 : 0
  if (type === 'materials') {
    const types = {
      原材料: 'RAW',
      半成品: 'SEMI_FINISHED',
      成品: 'FINISHED',
      包装材料: 'AUXILIARY',
      辅料: 'AUXILIARY',
    }
    return {
      materialCode: form.code.trim(),
      materialName: form.name.trim(),
      specification: form.specification,
      categoryId: null,
      materialType: types[form.category] || 'RAW',
      unitCode: form.unit,
      standardCost: form.standardPrice,
      salePrice: 0,
      safetyStock: 0,
      status,
      remark: '',
    }
  }
  if (type === 'suppliers') {
    return {
      supplierCode: form.code.trim(),
      supplierName: form.name.trim(),
      contactName: form.contactName,
      mobile: form.phone,
      email: '',
      address: form.address,
      status,
      remark: '',
    }
  }
  if (type === 'customers') {
    return {
      customerCode: form.code.trim(),
      customerName: form.name.trim(),
      contactName: form.contactName,
      mobile: form.phone,
      email: '',
      address: form.address,
      creditLimit: 0,
      status,
      remark: '',
    }
  }
  return {
    warehouseCode: form.code.trim(),
    warehouseName: form.name.trim(),
    managerName: '',
    address: form.location,
    status,
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm('确定删除该基础资料吗？已被业务单据引用的数据不能删除。', '删除资料', {
      type: 'warning',
    })
    await api.delete(`/erp/master/${currentConfig.value.endpoint}/${row.id}`)
    ElMessage.success('资料已删除')
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message)
  }
}

onMounted(load)
</script>

<template>
  <div v-loading="loading">
    <section class="erp-hero">
      <div>
        <p class="page-kicker">MASTER DATA FOUNDATION</p>
        <h2>让每一张业务单据引用同一份企业主数据</h2>
        <p>物料、供应商、客户、仓库与 BOM 构成采购、生产、库存和销售的统一底座。</p>
      </div>
      <div class="erp-hero-mark">资</div>
    </section>

    <section class="erp-summary-grid">
      <article class="erp-summary-card">
        <span>物料主档</span>
        <strong>{{ master.materials.length }}</strong>
        <small>原材料、半成品与成品</small>
      </article>
      <article class="erp-summary-card">
        <span>往来单位</span>
        <strong>{{ master.suppliers.length + master.customers.length }}</strong>
        <small>供应商与客户</small>
      </article>
      <article class="erp-summary-card">
        <span>仓库</span>
        <strong>{{ master.warehouses.length }}</strong>
        <small>库存归属与库位管理</small>
      </article>
      <article class="erp-summary-card">
        <span>BOM 构成</span>
        <strong>{{ master.boms.length }}</strong>
        <small>产品与组件用量关系</small>
      </article>
    </section>

    <section class="panel erp-panel">
      <el-tabs v-model="activeTab" class="erp-tabs">
        <el-tab-pane label="物料主档" name="materials" />
        <el-tab-pane label="供应商" name="suppliers" />
        <el-tab-pane label="客户" name="customers" />
        <el-tab-pane label="仓库库位" name="warehouses" />
        <el-tab-pane label="BOM" name="boms" />
      </el-tabs>

      <div class="erp-panel-body">
        <div class="erp-filter-bar">
          <div>
            <h3 style="margin: 0">{{ currentConfig.title }}</h3>
            <span class="muted" style="font-size: 12px">共 {{ currentRows.length }} 条资料</span>
          </div>
          <el-button v-if="can('master:edit')" type="primary" @click="openCreate">
            {{ currentConfig.action }}
          </el-button>
        </div>

        <el-table v-if="activeTab === 'materials'" :data="master.materials">
          <el-table-column prop="code" label="物料编码" min-width="130">
            <template #default="{ row }">
              <code class="code-chip">{{ row.code || row.materialCode }}</code>
            </template>
          </el-table-column>
          <el-table-column label="物料名称" min-width="150">
            <template #default="{ row }">{{ row.name || row.materialName }}</template>
          </el-table-column>
          <el-table-column label="分类" min-width="110">
            <template #default="{ row }">{{ row.categoryName || row.category || '—' }}</template>
          </el-table-column>
          <el-table-column prop="specification" label="规格型号" min-width="150" />
          <el-table-column label="单位" width="80">
            <template #default="{ row }">{{ row.unitCode || row.unit || '—' }}</template>
          </el-table-column>
          <el-table-column label="标准价" width="110" align="right">
            <template #default="{ row }">
              ¥ {{ money(row.standardCost || row.standardPrice || row.price) }}
            </template>
          </el-table-column>
          <el-table-column label="状态" width="80">
            <template #default="{ row }">
              <el-tag :type="isEnabled(row) ? 'success' : 'info'" size="small">
                {{ isEnabled(row) ? '启用' : '停用' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column v-if="can('master:edit')" label="操作" width="120" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button link type="danger" @click="remove(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>

        <el-table v-else-if="activeTab === 'suppliers'" :data="master.suppliers">
          <el-table-column label="供应商编码" min-width="130">
            <template #default="{ row }">
              <code class="code-chip">{{ row.code || row.supplierCode }}</code>
            </template>
          </el-table-column>
          <el-table-column label="供应商名称" min-width="180">
            <template #default="{ row }">{{ row.name || row.supplierName }}</template>
          </el-table-column>
          <el-table-column label="联系人" width="110">
            <template #default="{ row }">{{ row.contactName || row.contact || '—' }}</template>
          </el-table-column>
          <el-table-column label="联系电话" width="130">
            <template #default="{ row }">{{ row.phone || row.mobile || '—' }}</template>
          </el-table-column>
          <el-table-column prop="address" label="地址" min-width="180" />
          <el-table-column v-if="can('master:edit')" label="操作" width="120">
            <template #default="{ row }">
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button link type="danger" @click="remove(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>

        <el-table v-else-if="activeTab === 'customers'" :data="master.customers">
          <el-table-column label="客户编码" min-width="130">
            <template #default="{ row }">
              <code class="code-chip">{{ row.code || row.customerCode }}</code>
            </template>
          </el-table-column>
          <el-table-column label="客户名称" min-width="180">
            <template #default="{ row }">{{ row.name || row.customerName }}</template>
          </el-table-column>
          <el-table-column label="联系人" width="110">
            <template #default="{ row }">{{ row.contactName || row.contact || '—' }}</template>
          </el-table-column>
          <el-table-column label="联系电话" width="130">
            <template #default="{ row }">{{ row.phone || row.mobile || '—' }}</template>
          </el-table-column>
          <el-table-column prop="address" label="地址" min-width="180" />
          <el-table-column v-if="can('master:edit')" label="操作" width="120">
            <template #default="{ row }">
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button link type="danger" @click="remove(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>

        <el-table v-else-if="activeTab === 'warehouses'" :data="master.warehouses">
          <el-table-column label="仓库编码" min-width="130">
            <template #default="{ row }">
              <code class="code-chip">{{ row.code || row.warehouseCode }}</code>
            </template>
          </el-table-column>
          <el-table-column label="仓库名称" min-width="180">
            <template #default="{ row }">{{ row.name || row.warehouseName }}</template>
          </el-table-column>
          <el-table-column label="地址/说明" min-width="220">
            <template #default="{ row }">{{ row.location || row.address || '—' }}</template>
          </el-table-column>
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-tag :type="isEnabled(row) ? 'success' : 'info'" size="small">
                {{ isEnabled(row) ? '启用' : '停用' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column v-if="can('master:edit')" label="操作" width="120">
            <template #default="{ row }">
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button link type="danger" @click="remove(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>

        <el-table v-else :data="master.boms">
          <el-table-column label="父项产品" min-width="190">
            <template #default="{ row }">
              <strong>{{ row.productName || '—' }}</strong>
              <small class="muted" style="display: block">
                {{ row.productCode || '' }}
              </small>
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
          <el-table-column v-if="can('master:edit')" label="操作" width="120">
            <template #default="{ row }">
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button link type="danger" @click="remove(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </section>
  </div>

  <el-dialog
    v-model="dialogVisible"
    :title="editingId ? `编辑${currentConfig.title}` : currentConfig.action"
    width="680px"
    destroy-on-close
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
      <template v-if="activeTab === 'materials'">
        <div class="form-grid">
          <el-form-item label="物料编码" prop="code">
            <el-input v-model="form.code" placeholder="例如 MAT-FOIL-001" />
          </el-form-item>
          <el-form-item label="物料名称" prop="name">
            <el-input v-model="form.name" placeholder="例如 铝箔" />
          </el-form-item>
          <el-form-item label="物料分类">
            <el-select v-model="form.category" style="width: 100%">
              <el-option label="原材料" value="原材料" />
              <el-option label="半成品" value="半成品" />
              <el-option label="成品" value="成品" />
              <el-option label="包装材料" value="包装材料" />
              <el-option label="辅料" value="辅料" />
            </el-select>
          </el-form-item>
          <el-form-item label="规格型号">
            <el-input v-model="form.specification" />
          </el-form-item>
          <el-form-item label="计量单位">
            <el-select v-model="form.unit" filterable allow-create style="width: 100%">
              <el-option label="PCS" value="PCS" />
              <el-option label="KG" value="KG" />
              <el-option label="M" value="M" />
              <el-option label="卷" value="卷" />
            </el-select>
          </el-form-item>
          <el-form-item label="标准成本">
            <el-input-number v-model="form.standardPrice" :min="0" :precision="4" style="width: 100%" />
          </el-form-item>
        </div>
      </template>

      <template v-else-if="activeTab === 'suppliers' || activeTab === 'customers'">
        <div class="form-grid">
          <el-form-item label="单位编码" prop="code">
            <el-input v-model="form.code" />
          </el-form-item>
          <el-form-item label="单位名称" prop="name">
            <el-input v-model="form.name" />
          </el-form-item>
          <el-form-item label="联系人">
            <el-input v-model="form.contactName" />
          </el-form-item>
          <el-form-item label="联系电话">
            <el-input v-model="form.phone" />
          </el-form-item>
        </div>
        <el-form-item label="地址">
          <el-input v-model="form.address" />
        </el-form-item>
      </template>

      <template v-else-if="activeTab === 'warehouses'">
        <div class="form-grid">
          <el-form-item label="仓库编码" prop="code">
            <el-input v-model="form.code" />
          </el-form-item>
          <el-form-item label="仓库名称" prop="name">
            <el-input v-model="form.name" />
          </el-form-item>
        </div>
        <el-form-item label="地址或库位说明">
          <el-input v-model="form.location" />
        </el-form-item>
      </template>

      <template v-else>
        <div class="form-grid">
          <el-form-item label="BOM 编码" prop="code">
            <el-input v-model="form.bomCode" placeholder="例如 BOM-CAP-001" />
          </el-form-item>
          <el-form-item label="父项产品" prop="productId">
            <el-select v-model="form.productId" filterable style="width: 100%">
              <el-option
                v-for="material in materialOptions"
                :key="material.id"
                :label="`${material.materialCode || material.code} · ${material.materialName || material.name}`"
                :value="material.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="BOM 版本">
            <el-input v-model="form.versionNo" />
          </el-form-item>
          <el-form-item label="生效日期">
            <el-date-picker v-model="form.effectiveDate" value-format="YYYY-MM-DD" style="width: 100%" />
          </el-form-item>
        </div>
        <LineItemsEditor
          v-model="form.bomItems"
          :materials="materialOptions"
          quantity-label="单位用量"
        />
      </template>

      <el-form-item label="状态">
        <el-switch v-model="form.enabled" active-text="启用" inactive-text="停用" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="dialogVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">保存资料</el-button>
    </template>
  </el-dialog>
</template>
