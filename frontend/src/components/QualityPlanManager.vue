<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'

defineProps({
  canEdit: {
    type: Boolean,
    default: false,
  },
})

const emit = defineEmits(['changed'])

const loading = ref(false)
const saving = ref(false)
const plans = ref([])
const dialogVisible = ref(false)
const editingId = ref(null)
const editingStatus = ref('')
const form = reactive(defaultPlan())

const stages = [
  { value: 'IQC', label: 'IQC 来料检验' },
  { value: 'IPQC', label: 'IPQC 制程巡检' },
  { value: 'FQC', label: 'FQC 成品检验' },
  { value: 'OQC', label: 'OQC 出货检验' },
]

const valueTypes = [
  { value: 'TEXT', label: '文本/目视' },
  { value: 'NUMERIC', label: '数值范围' },
  { value: 'BOOLEAN', label: '合格/不合格' },
]

const judgeLevels = ['关键项', '主要项', '一般项']

function defaultPlan() {
  return {
    planCode: '',
    planName: '',
    stage: 'IQC',
    materialCode: '',
    productModel: '',
    supplierCode: '',
    customerCode: '',
    process: '',
    samplePlan: '',
    aqlPlan: '',
    frequency: '每批',
    effectiveFrom: '',
    effectiveTo: '',
    remark: '',
    versionNo: 1,
    items: [defaultItem(1)],
  }
}

function defaultItem(index = 1) {
  return {
    itemCode: '',
    itemName: '',
    methodTool: '',
    standardReq: '',
    valueType: 'TEXT',
    lowerLimit: null,
    upperLimit: null,
    targetValue: '',
    unit: '',
    sampleCount: 0,
    judgeLevel: '主要项',
    aqlPlan: '',
    frequency: '',
    sortNo: (index - 1) * 10,
    status: 1,
    remark: '',
  }
}

function resetReactive(target, source) {
  Object.keys(target).forEach((key) => delete target[key])
  Object.assign(target, source)
}

function statusType(status) {
  return { ACTIVE: 'success', DRAFT: 'warning', RETIRED: 'info' }[status] || 'info'
}

function statusLabel(status) {
  return { ACTIVE: '已生效', DRAFT: '草稿', RETIRED: '已停用' }[status] || status
}

function matchScope(row) {
  const scope = [
    row.materialCode && `物料 ${row.materialCode}`,
    row.productModel && `产品 ${row.productModel}`,
    row.supplierCode && `供应商 ${row.supplierCode}`,
    row.customerCode && `客户 ${row.customerCode}`,
    row.process && `工序 ${row.process}`,
  ].filter(Boolean)
  return scope.length ? scope.join(' · ') : '通用方案（全部匹配）'
}

async function loadPlans() {
  loading.value = true
  try {
    plans.value = (await api.get('/erp/quality/plans')) || []
  } catch (error) {
    ElMessage.error(error.message || '检验方案加载失败')
  } finally {
    loading.value = false
  }
}

function openNew() {
  editingId.value = null
  editingStatus.value = 'DRAFT'
  resetReactive(form, defaultPlan())
  dialogVisible.value = true
}

async function openEdit(row) {
  try {
    const detail = await api.get(`/erp/quality/plans/${row.id}`)
    editingId.value = detail.id
    editingStatus.value = detail.status
    resetReactive(form, {
      planCode: detail.planCode || '',
      planName: detail.planName || '',
      stage: detail.stage || 'IQC',
      materialCode: detail.materialCode || '',
      productModel: detail.productModel || '',
      supplierCode: detail.supplierCode || '',
      customerCode: detail.customerCode || '',
      process: detail.process || '',
      samplePlan: detail.samplePlan || '',
      aqlPlan: detail.aqlPlan || '',
      frequency: detail.frequency || '',
      effectiveFrom: detail.effectiveFrom || '',
      effectiveTo: detail.effectiveTo || '',
      remark: detail.remark || '',
      versionNo: detail.versionNo || 1,
      items: (detail.items || []).map((item) => ({
        itemCode: item.itemCode || '',
        itemName: item.itemName || '',
        methodTool: item.methodTool || '',
        standardReq: item.standardReq || '',
        valueType: item.valueType || 'TEXT',
        lowerLimit: item.lowerLimit,
        upperLimit: item.upperLimit,
        targetValue: item.targetValue || '',
        unit: item.unit || '',
        sampleCount: Number(item.sampleCount || 0),
        judgeLevel: item.judgeLevel || '主要项',
        aqlPlan: item.aqlPlan || '',
        frequency: item.frequency || '',
        sortNo: Number(item.sortNo || 0),
        status: Number(item.status ?? 1),
        remark: item.remark || '',
      })),
    })
    dialogVisible.value = true
  } catch (error) {
    ElMessage.error(error.message || '方案详情加载失败')
  }
}

function addItem() {
  form.items.push(defaultItem(form.items.length + 1))
}

function removeItem(index) {
  if (form.items.length === 1) {
    ElMessage.warning('方案至少保留一个检验项目')
    return
  }
  form.items.splice(index, 1)
}

function validate() {
  if (!form.planCode.trim()) return '请填写方案编码'
  if (!form.planName.trim()) return '请填写方案名称'
  if (!form.items.length) return '至少需要一个检验项目'
  const codes = new Set()
  for (const [index, item] of form.items.entries()) {
    if (!item.itemCode.trim()) return `第 ${index + 1} 行未填写项目编码`
    if (!item.itemName.trim()) return `第 ${index + 1} 行未填写项目名称`
    if (codes.has(item.itemCode.trim().toUpperCase())) return '方案内项目编码不能重复'
    codes.add(item.itemCode.trim().toUpperCase())
    if (
      item.valueType === 'NUMERIC'
      && item.lowerLimit != null
      && item.upperLimit != null
      && Number(item.lowerLimit) > Number(item.upperLimit)
    ) {
      return `第 ${index + 1} 行下限不能大于上限`
    }
    if (
      item.valueType === 'NUMERIC'
      && item.lowerLimit == null
      && item.upperLimit == null
    ) {
      return `第 ${index + 1} 行数值项至少配置一个上下限`
    }
    if (item.valueType === 'NUMERIC' && Number(item.sampleCount) < 1) {
      return `第 ${index + 1} 行数值项样品数量必须大于 0`
    }
  }
  return ''
}

function requestBody() {
  return {
    planCode: form.planCode.trim(),
    planName: form.planName.trim(),
    stage: form.stage,
    materialCode: form.materialCode.trim(),
    productModel: form.productModel.trim(),
    supplierCode: form.supplierCode.trim(),
    customerCode: form.customerCode.trim(),
    process: form.process.trim(),
    samplePlan: form.samplePlan,
    aqlPlan: form.aqlPlan,
    frequency: form.frequency,
    effectiveFrom: form.effectiveFrom || null,
    effectiveTo: form.effectiveTo || null,
    remark: form.remark,
    items: form.items.map((item, index) => ({
      ...item,
      itemCode: item.itemCode.trim(),
      itemName: item.itemName.trim(),
      sortNo: Number(item.sortNo ?? index * 10),
      sampleCount: Number(item.sampleCount || 0),
    })),
  }
}

async function submit() {
  const error = validate()
  if (error) {
    ElMessage.warning(error)
    return
  }
  saving.value = true
  try {
    if (editingId.value) {
      await api.put(`/erp/quality/plans/${editingId.value}`, requestBody())
    } else {
      await api.post('/erp/quality/plans', requestBody())
    }
    dialogVisible.value = false
    ElMessage.success('检验方案草稿已保存')
    await loadPlans()
    emit('changed')
  } catch (submitError) {
    ElMessage.error(submitError.message || '检验方案保存失败')
  } finally {
    saving.value = false
  }
}

async function createVersion(row) {
  try {
    await ElMessageBox.confirm(
      `将基于 ${row.planCode} V${row.versionNo} 创建新版本草稿。历史检验单不会受到影响。`,
      '新建方案版本',
      { type: 'info' },
    )
    const created = await api.post(`/erp/quality/plans/${row.id}/versions`)
    await loadPlans()
    emit('changed')
    ElMessage.success(`已创建 V${created.versionNo} 草稿`)
    await openEdit(created)
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error(error.message || '新建版本失败')
    }
  }
}

async function activate(row) {
  try {
    await ElMessageBox.confirm(
      `启用 ${row.planCode} V${row.versionNo} 后，同方案其他生效版本将自动停用。`,
      '启用检验方案',
      { type: 'warning' },
    )
    await api.post(`/erp/quality/plans/${row.id}/activate`)
    await loadPlans()
    emit('changed')
    ElMessage.success('检验方案已生效')
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error(error.message || '方案启用失败')
    }
  }
}

async function retire(row) {
  try {
    await ElMessageBox.confirm(
      `停用 ${row.planCode} V${row.versionNo} 后将不再匹配新检验单。`,
      '停用检验方案',
      { type: 'warning' },
    )
    await api.post(`/erp/quality/plans/${row.id}/retire`)
    await loadPlans()
    emit('changed')
    ElMessage.success('检验方案已停用')
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error(error.message || '方案停用失败')
    }
  }
}

onMounted(loadPlans)
</script>

<template>
  <div v-loading="loading">
    <div class="quality-plan-head">
      <div>
        <h3>检验方案与版本</h3>
        <span>
          按产品、物料、客户、供应商和工序匹配方案；检验单创建时冻结方案版本及上下限。
        </span>
      </div>
      <el-button v-if="canEdit" type="primary" @click="openNew">新增方案</el-button>
    </div>

    <el-table :data="plans" stripe max-height="610">
      <el-table-column label="方案" min-width="210">
        <template #default="{ row }">
          <strong class="document-no">{{ row.planCode }}</strong>
          <small class="quality-block">{{ row.planName }}</small>
        </template>
      </el-table-column>
      <el-table-column label="版本" width="75" align="center">
        <template #default="{ row }">V{{ row.versionNo }}</template>
      </el-table-column>
      <el-table-column prop="stage" label="环节" width="78" />
      <el-table-column label="匹配范围" min-width="260">
        <template #default="{ row }">{{ matchScope(row) }}</template>
      </el-table-column>
      <el-table-column prop="samplePlan" label="抽样规则" min-width="150" />
      <el-table-column label="状态" width="90" align="center">
        <template #default="{ row }">
          <el-tag :type="statusType(row.status)" size="small">
            {{ statusLabel(row.status) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column v-if="canEdit" label="操作" width="220" fixed="right">
        <template #default="{ row }">
          <el-button
            v-if="row.status === 'DRAFT'"
            link
            type="primary"
            @click="openEdit(row)"
          >
            编辑
          </el-button>
          <el-button
            v-if="row.status === 'ACTIVE'"
            link
            type="primary"
            @click="openEdit(row)"
          >
            查看
          </el-button>
          <el-button link type="primary" @click="createVersion(row)">新版本</el-button>
          <el-button
            v-if="row.status !== 'ACTIVE'"
            link
            type="success"
            @click="activate(row)"
          >
            启用
          </el-button>
          <el-button
            v-if="row.status === 'ACTIVE'"
            link
            type="danger"
            @click="retire(row)"
          >
            停用
          </el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog
      v-model="dialogVisible"
      :title="editingId ? `检验方案 · V${form.versionNo}` : '新增检验方案'"
      width="min(1280px, 97vw)"
      append-to-body
    >
      <el-alert
        v-if="editingStatus === 'ACTIVE'"
        title="已生效版本为只读。如需调整标准，请关闭后通过“新版本”创建草稿。"
        type="info"
        :closable="false"
        show-icon
        class="quality-plan-alert"
      />
      <div class="quality-plan-form">
        <el-form-item label="方案编码" required>
          <el-input
            v-model="form.planCode"
            :disabled="Boolean(editingId)"
            placeholder="例如 FQC-450V-220UF"
          />
        </el-form-item>
        <el-form-item label="方案名称" required>
          <el-input v-model="form.planName" :disabled="editingStatus === 'ACTIVE'" />
        </el-form-item>
        <el-form-item label="检验环节" required>
          <el-select v-model="form.stage" :disabled="Boolean(editingId)" style="width: 100%">
            <el-option
              v-for="stage in stages"
              :key="stage.value"
              :label="stage.label"
              :value="stage.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="物料编码">
          <el-input v-model="form.materialCode" :disabled="editingStatus === 'ACTIVE'" />
        </el-form-item>
        <el-form-item label="产品型号">
          <el-input v-model="form.productModel" :disabled="editingStatus === 'ACTIVE'" />
        </el-form-item>
        <el-form-item label="供应商编码">
          <el-input v-model="form.supplierCode" :disabled="editingStatus === 'ACTIVE'" />
        </el-form-item>
        <el-form-item label="客户编码">
          <el-input v-model="form.customerCode" :disabled="editingStatus === 'ACTIVE'" />
        </el-form-item>
        <el-form-item label="适用工序">
          <el-input v-model="form.process" :disabled="editingStatus === 'ACTIVE'" />
        </el-form-item>
        <el-form-item label="抽样方案">
          <el-input v-model="form.samplePlan" :disabled="editingStatus === 'ACTIVE'" />
        </el-form-item>
        <el-form-item label="AQL">
          <el-input v-model="form.aqlPlan" :disabled="editingStatus === 'ACTIVE'" />
        </el-form-item>
        <el-form-item label="检验频次">
          <el-input v-model="form.frequency" :disabled="editingStatus === 'ACTIVE'" />
        </el-form-item>
        <el-form-item label="生效日期">
          <el-date-picker
            v-model="form.effectiveFrom"
            value-format="YYYY-MM-DD"
            :disabled="editingStatus === 'ACTIVE'"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="失效日期">
          <el-date-picker
            v-model="form.effectiveTo"
            value-format="YYYY-MM-DD"
            :disabled="editingStatus === 'ACTIVE'"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="备注" class="quality-plan-span-2">
          <el-input v-model="form.remark" :disabled="editingStatus === 'ACTIVE'" />
        </el-form-item>
      </div>

      <div class="quality-plan-items-head">
        <div>
          <strong>检验项目与判定规则</strong>
          <span>数值项按样品逐件判定；任一样品 NG，则该项目 NG。</span>
        </div>
        <el-button
          v-if="editingStatus !== 'ACTIVE'"
          plain
          type="primary"
          size="small"
          @click="addItem"
        >
          添加检验项目
        </el-button>
      </div>

      <el-table :data="form.items" border size="small" max-height="430">
        <el-table-column label="项目编码" width="125">
          <template #default="{ row }">
            <el-input v-model="row.itemCode" :disabled="editingStatus === 'ACTIVE'" />
          </template>
        </el-table-column>
        <el-table-column label="项目名称" min-width="150">
          <template #default="{ row }">
            <el-input v-model="row.itemName" :disabled="editingStatus === 'ACTIVE'" />
          </template>
        </el-table-column>
        <el-table-column label="取值类型" width="110">
          <template #default="{ row }">
            <el-select v-model="row.valueType" :disabled="editingStatus === 'ACTIVE'">
              <el-option
                v-for="type in valueTypes"
                :key="type.value"
                :label="type.label"
                :value="type.value"
              />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="标准要求" min-width="190">
          <template #default="{ row }">
            <el-input
              v-model="row.standardReq"
              :disabled="editingStatus === 'ACTIVE'"
            />
          </template>
        </el-table-column>
        <el-table-column label="下限" width="105">
          <template #default="{ row }">
            <el-input-number
              v-model="row.lowerLimit"
              :controls="false"
              :disabled="editingStatus === 'ACTIVE' || row.valueType !== 'NUMERIC'"
              style="width: 100%"
            />
          </template>
        </el-table-column>
        <el-table-column label="上限" width="105">
          <template #default="{ row }">
            <el-input-number
              v-model="row.upperLimit"
              :controls="false"
              :disabled="editingStatus === 'ACTIVE' || row.valueType !== 'NUMERIC'"
              style="width: 100%"
            />
          </template>
        </el-table-column>
        <el-table-column label="单位" width="85">
          <template #default="{ row }">
            <el-input v-model="row.unit" :disabled="editingStatus === 'ACTIVE'" />
          </template>
        </el-table-column>
        <el-table-column label="样品数" width="90">
          <template #default="{ row }">
            <el-input-number
              v-model="row.sampleCount"
              :min="0"
              :disabled="editingStatus === 'ACTIVE'"
              style="width: 100%"
            />
          </template>
        </el-table-column>
        <el-table-column label="判定级别" width="105">
          <template #default="{ row }">
            <el-select v-model="row.judgeLevel" :disabled="editingStatus === 'ACTIVE'">
              <el-option
                v-for="level in judgeLevels"
                :key="level"
                :label="level"
                :value="level"
              />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="排序" width="72">
          <template #default="{ row }">
            <el-input-number
              v-model="row.sortNo"
              :controls="false"
              :min="0"
              :disabled="editingStatus === 'ACTIVE'"
              style="width: 100%"
            />
          </template>
        </el-table-column>
        <el-table-column v-if="editingStatus !== 'ACTIVE'" label="操作" width="62">
          <template #default="{ $index }">
            <el-button link type="danger" @click="removeItem($index)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <template #footer>
        <el-button @click="dialogVisible = false">关闭</el-button>
        <el-button
          v-if="editingStatus !== 'ACTIVE'"
          type="primary"
          :loading="saving"
          @click="submit"
        >
          保存草稿
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.quality-plan-head,
.quality-plan-items-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 18px;
}

.quality-plan-head {
  margin-bottom: 16px;
}

.quality-plan-head h3,
.quality-plan-items-head strong {
  color: #173d61;
  font-family: Georgia, "Songti SC", serif;
  font-weight: 500;
}

.quality-plan-head h3 {
  margin: 0 0 5px;
  font-size: 20px;
}

.quality-plan-head span,
.quality-plan-items-head span {
  color: #7b90a3;
  font-size: 11px;
}

.quality-plan-alert {
  margin-bottom: 16px;
}

.quality-plan-form {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 0 14px;
}

.quality-plan-span-2 {
  grid-column: span 2;
}

.quality-plan-items-head {
  margin: 14px 0 10px;
  align-items: center;
}

.quality-plan-items-head strong,
.quality-plan-items-head span {
  display: block;
}

.quality-plan-items-head strong {
  margin-bottom: 3px;
  font-size: 16px;
}

.document-no {
  color: #22648f;
}

.quality-block {
  display: block;
  margin-top: 3px;
  color: #8a9cad;
  font-size: 10px;
}

@media (max-width: 900px) {
  .quality-plan-form {
    grid-template-columns: 1fr 1fr;
  }

  .quality-plan-span-2 {
    grid-column: auto;
  }
}

@media (max-width: 640px) {
  .quality-plan-form {
    grid-template-columns: 1fr;
  }

  .quality-plan-head {
    flex-direction: column;
  }
}
</style>
