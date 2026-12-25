<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'
import { can } from '../auth'
import QualityPlanManager from '../components/QualityPlanManager.vue'
import TablePagination from '../components/TablePagination.vue'
import { pageFrom, passRateText, quantity } from '../utils/erp'

const loading = ref(false)
const saving = ref(false)
const activeTab = ref('overview')

const summary = ref({})
const passRates = ref([])
const pareto = ref([])
const standards = ref([])
const defectCodes = ref([])
const qualityPlans = ref([])
const sourceOptions = ref([])
const sourceLoading = ref(false)
const detail = ref(null)
const selectedLedger = ref(null)
const selectedItem = ref(null)
const selectedSampleItem = ref(null)

const inspectionPage = reactive(pageState())
const ledgerPage = reactive(pageState())

const createVisible = ref(false)
const detailVisible = ref(false)
const judgeVisible = ref(false)
const reviewVisible = ref(false)
const ledgerVisible = ref(false)
const standardVisible = ref(false)
const defectCodeVisible = ref(false)
const sampleVisible = ref(false)
const editingStandardId = ref(null)
const editingDefectCodeId = ref(null)

const createForm = reactive(defaultCreateForm())
const judgeForm = reactive(defaultJudgeForm())
const reviewForm = reactive({ action: '', remark: '' })
const ledgerForm = reactive(defaultLedgerForm())
const standardForm = reactive(defaultStandardForm())
const defectCodeForm = reactive(defaultDefectCodeForm())
const sampleForm = reactive(defaultSampleForm())

const stages = [
  { value: 'IQC', label: 'IQC 来料检验', short: '来料', hint: '采购收料 → 来料检验' },
  { value: 'IPQC', label: 'IPQC 制程巡检', short: '制程', hint: '生产工单 → 工序巡检' },
  { value: 'FQC', label: 'FQC 成品检验', short: '成品', hint: '完工工单 → 成品检验' },
  { value: 'OQC', label: 'OQC 出货检验', short: '出货', hint: '销售发货 → 出货放行' },
]

const judgeLevels = [
  { value: '关键项', label: '关键项' },
  { value: '主要项', label: '主要项' },
  { value: '一般项', label: '一般项' },
]

const dutyTypes = [
  { value: 1, label: '供应商' },
  { value: 2, label: '本工序' },
  { value: 3, label: '上工序' },
  { value: 4, label: '设备' },
  { value: 5, label: '来料' },
  { value: 6, label: '其他' },
]

const stageCards = computed(() =>
  stages.map((stage) => ({
    ...stage,
    pending:
      summary.value[
        {
          IQC: 'iqcPending',
          IPQC: 'ipqcPending',
          FQC: 'fqcPending',
          OQC: 'oqcPending',
        }[stage.value]
      ] || 0,
  })),
)

const currentPassRate = computed(() => Number(summary.value.passRate || 0))
const hasConcludedInspections = computed(
  () => Number(summary.value.concludedInspections || 0) > 0,
)
const openDefectRatio = computed(() => {
  const total = Number(summary.value.concludedInspections || 0)
  if (!total) return 0
  return Math.min(100, Math.round((Number(summary.value.openDefects || 0) / total) * 100))
})
const maxParetoQty = computed(() =>
  Math.max(1, ...pareto.value.map((row) => Number(row.defectQty || 0))),
)

const inspectionStageFilter = computed({
  get: () => inspectionPage.stage || 'ALL',
  set: (value) => {
    inspectionPage.stage = value === 'ALL' ? '' : value
    inspectionPage.page = 1
  },
})

const ledgerStageFilter = computed({
  get: () => ledgerPage.stage || 'ALL',
  set: (value) => {
    ledgerPage.stage = value === 'ALL' ? '' : value
    ledgerPage.page = 1
  },
})

const filteredJudgeCodes = computed(() =>
  defectCodes.value.filter((row) => {
    if (Number(row.status) !== 1) return false
    if (!row.applyStage) return true
    return row.applyStage
      .split(',')
      .map((stage) => stage.trim())
      .includes(detail.value?.stage || createForm.stage)
  }),
)

const activeInspectionItems = computed(() => detail.value?.items || [])
const availablePlans = computed(() =>
  qualityPlans.value.filter(
    (plan) =>
      plan.stage === createForm.stage
      && plan.status === 'ACTIVE'
      && Number(plan.current) === 1,
  ),
)
const canInspection = computed(() => can('quality:inspection'))
const canStandard = computed(() => can('quality:standard'))
const canPlan = computed(() => can('quality:plan'))
const canDefect = computed(() => can('quality:defect'))
const canApprove = computed(() => can('quality:approve'))

function pageState() {
  return {
    items: [],
    total: 0,
    page: 1,
    pageSize: 20,
    keyword: '',
    stage: '',
    status: '',
  }
}

function today() {
  const date = new Date()
  date.setMinutes(date.getMinutes() - date.getTimezoneOffset())
  return date.toISOString().slice(0, 10)
}

function defaultCreateForm() {
  return {
    stage: 'IQC',
    planId: null,
    sourceOptionId: null,
    inspectionDate: today(),
    process: '',
    shift: '白班',
    machineNo: '',
    batchQty: 0,
    sampleQty: 0,
    inspectorCode: '',
    reviewerCode: '',
    releaseCode: '',
    brand: '飞泰',
    caseSpec: '',
    remark: '',
  }
}

function defaultJudgeForm() {
  return {
    result: 'OK',
    measuredValue: '',
    defectCode: '',
    defectQty: 0,
    dutyType: null,
    dutyName: '',
    disposal: '',
    remark: '',
  }
}

function defaultLedgerForm() {
  return {
    recordStatus: '开放',
    dutyType: null,
    dutyName: '',
    handlerCode: '',
    disposalCode: '',
    remark: '',
  }
}

function defaultStandardForm() {
  return {
    itemCode: '',
    stage: 'IQC',
    process: '原材料入库',
    itemName: '',
    methodTool: '',
    standardReq: '',
    aqlPlan: '',
    frequency: '每批',
    judgeLevel: '主要项',
    sortNo: 0,
    status: 1,
    remark: '',
  }
}

function defaultDefectCodeForm() {
  return {
    defectCode: '',
    defectCategory: '',
    defectDesc: '',
    applyStage: 'IQC',
    judgeLevel: '主要项',
    status: 1,
    remark: '',
  }
}

function defaultSampleForm() {
  return {
    sampleNo: 1,
    measuredValue: '',
    numericValue: null,
    manualResult: 'OK',
    defectCode: '',
    defectQty: 1,
    remark: '',
  }
}

function resetReactive(target, source) {
  Object.keys(target).forEach((key) => delete target[key])
  Object.assign(target, source)
}

function queryString(state) {
  const params = new URLSearchParams({
    page: String(state.page),
    pageSize: String(state.pageSize),
  })
  if (state.keyword.trim()) params.set('keyword', state.keyword.trim())
  if (state.stage) params.set('stage', state.stage)
  if (state.status) params.set('status', state.status)
  return params.toString()
}

async function loadOverview() {
  const [summaryResult, rates, paretoRows] = await Promise.all([
    api.get('/erp/quality/summary'),
    api.get('/erp/quality/analytics/pass-rate'),
    api.get('/erp/quality/analytics/pareto?limit=12'),
  ])
  summary.value = summaryResult || {}
  passRates.value = rates || []
  pareto.value = paretoRows || []
}

async function loadInspections() {
  const result = pageFrom(
    await api.get(`/erp/quality/inspections?${queryString(inspectionPage)}`),
  )
  inspectionPage.items = result.items
  inspectionPage.total = result.total
  inspectionPage.page = result.page
  inspectionPage.pageSize = result.pageSize
}

async function loadLedger() {
  const result = pageFrom(
    await api.get(`/erp/quality/defect-records?${queryString(ledgerPage)}`),
  )
  ledgerPage.items = result.items
  ledgerPage.total = result.total
  ledgerPage.page = result.page
  ledgerPage.pageSize = result.pageSize
}

async function loadDictionaries() {
  const [standardRows, codeRows, planRows] = await Promise.all([
    api.get('/erp/quality/standards?activeOnly=false'),
    api.get('/erp/quality/defects?activeOnly=false'),
    api.get('/erp/quality/plans'),
  ])
  standards.value = standardRows || []
  defectCodes.value = codeRows || []
  qualityPlans.value = planRows || []
}

async function loadActiveTab() {
  if (activeTab.value === 'overview' || activeTab.value === 'analytics') {
    await loadOverview()
  } else if (activeTab.value === 'inspections') {
    await loadInspections()
  } else if (activeTab.value === 'ledger') {
    await loadLedger()
  } else {
    await loadDictionaries()
  }
}

async function loadAll() {
  loading.value = true
  try {
    await Promise.all([
      loadOverview(),
      loadInspections(),
      loadLedger(),
      loadDictionaries(),
    ])
  } catch (error) {
    ElMessage.error(error.message || '质检数据加载失败')
  } finally {
    loading.value = false
  }
}

async function refreshActive(showLoading = true) {
  if (showLoading) loading.value = true
  try {
    await loadActiveTab()
  } catch (error) {
    ElMessage.error(error.message || '质检数据加载失败')
  } finally {
    if (showLoading) loading.value = false
  }
}

async function changeInspectionPage(change) {
  inspectionPage.page = change.page
  inspectionPage.pageSize = change.pageSize
  await refreshActive()
}

async function changeLedgerPage(change) {
  ledgerPage.page = change.page
  ledgerPage.pageSize = change.pageSize
  await refreshActive()
}

async function searchInspections() {
  inspectionPage.page = 1
  await refreshActive()
}

async function searchLedger() {
  ledgerPage.page = 1
  await refreshActive()
}

function stageLabel(stage) {
  return stages.find((item) => item.value === stage)?.label || stage || '—'
}

function statusType(status) {
  return (
    {
      待检: 'info',
      检验中: 'warning',
      已判定: 'primary',
      已审核: 'success',
      已关闭: 'success',
    }[status] || 'info'
  )
}

function conclusionType(conclusion) {
  if (['不合格', '拒放出货'].includes(conclusion)) return 'danger'
  if (['暂缓放行', '让步接收', '合格(返工)', '合格(让步待定)'].includes(conclusion)) {
    return 'warning'
  }
  if (['合格', '放行'].includes(conclusion)) return 'success'
  return 'info'
}

function dutyTypeLabel(value) {
  return dutyTypes.find((item) => Number(item.value) === Number(value))?.label || '待判定'
}

function formatDate(value) {
  return value ? String(value).slice(0, 10) : '—'
}

function itemProgress(row) {
  return `${Number(row.judgedCount || 0)} / ${Number(row.itemCount || 0)}`
}

async function loadSources(keyword = '') {
  sourceLoading.value = true
  try {
    const params = new URLSearchParams({ stage: createForm.stage })
    if (keyword.trim()) params.set('keyword', keyword.trim())
    const result = await api.get(`/erp/quality/references?${params.toString()}`)
    sourceOptions.value = result?.sources || []
  } catch (error) {
    ElMessage.error(error.message || '来源单据加载失败')
  } finally {
    sourceLoading.value = false
  }
}

function openCreate(stage = 'IQC') {
  resetReactive(createForm, { ...defaultCreateForm(), stage })
  createForm.planId =
    qualityPlans.value.find(
      (plan) =>
        plan.stage === stage
        && plan.status === 'ACTIVE'
        && Number(plan.current) === 1
        && plan.planCode === `${stage}-DEFAULT`,
    )?.id || null
  sourceOptions.value = []
  createVisible.value = true
  loadSources()
}

async function changeCreateStage() {
  createForm.planId = null
  createForm.sourceOptionId = null
  createForm.batchQty = 0
  createForm.process = ''
  const defaultPlan = qualityPlans.value.find(
    (plan) =>
      plan.stage === createForm.stage
      && plan.status === 'ACTIVE'
      && Number(plan.current) === 1
      && plan.planCode === `${createForm.stage}-DEFAULT`,
  )
  createForm.planId = defaultPlan?.id || null
  await loadSources()
}

async function sourceChanged(sourceId) {
  const source = sourceOptions.value.find((row) => Number(row.id) === Number(sourceId))
  if (!source) return
  createForm.batchQty = Number(source.quantity || 0)
  createForm.sampleQty = Number(source.quantity || 0)
  createForm.caseSpec = source.specification || ''
  if (createForm.stage === 'IPQC' && !createForm.process) {
    createForm.process = '卷绕/装配'
  }
  await matchInspectionPlan(source)
}

async function matchInspectionPlan(source) {
  const params = new URLSearchParams({
    stage: createForm.stage,
    materialCode: source.itemCode || '',
    productModel: source.specification
      ? `${source.itemName || ''} / ${source.specification}`
      : source.itemName || '',
    supplierCode: createForm.stage === 'IQC' ? source.partnerCode || '' : '',
    customerCode: createForm.stage === 'OQC' ? source.partnerCode || '' : '',
    process: createForm.stage === 'IPQC' ? createForm.process || '' : '',
  })
  try {
    const plan = await api.get(`/erp/quality/plans/match?${params.toString()}`)
    if (plan?.id) {
      createForm.planId = plan.id
    }
  } catch (error) {
    ElMessage.warning(error.message || '未找到匹配方案，将使用通用检验标准')
  }
}

function validateCreate() {
  if (!createForm.sourceOptionId) return '请选择来源单据'
  if (createForm.stage === 'IPQC' && !createForm.process.trim()) return '请选择巡检工序'
  if (Number(createForm.sampleQty) < 0) return '抽样数量不能小于 0'
  return ''
}

async function submitCreate() {
  const validation = validateCreate()
  if (validation) {
    ElMessage.warning(validation)
    return
  }
  saving.value = true
  try {
    const { stage, ...body } = createForm
    const result = await api.post(
      `/erp/quality/inspections/${stage}`,
      body,
    )
    ElMessage.success(
      result.planCode
        ? `${stageLabel(stage)}单据已创建，已冻结方案 ${result.planCode} V${result.planVersion}`
        : `${stageLabel(stage)}单据已创建，检验标准已自动带入`,
    )
    createVisible.value = false
    inspectionPage.stage = stage
    inspectionPage.page = 1
    await loadInspections()
    openDetail(result)
  } catch (error) {
    ElMessage.error(error.message || '质检单据创建失败')
  } finally {
    saving.value = false
  }
}

async function openDetail(row) {
  try {
    detail.value = await api.get(
      `/erp/quality/inspections/${row.stage || createForm.stage}/${row.id}`,
    )
    detailVisible.value = true
  } catch (error) {
    ElMessage.error(error.message || '检验明细加载失败')
  }
}

function openJudge(item) {
  if (item.valueType === 'NUMERIC') {
    ElMessage.info('数值型项目请通过“样品”录入实测值，由系统按上下限自动判定')
    return
  }
  selectedItem.value = item
  resetReactive(judgeForm, {
    ...defaultJudgeForm(),
    result: item.judgeResult || 'OK',
    measuredValue: item.measuredValue || '',
    defectCode: item.defectCode || '',
    defectQty: Number(item.defectQty || 0),
    disposal: item.disposal || '',
    remark: item.remark || '',
  })
  judgeVisible.value = true
}

async function submitJudge() {
  if (!detail.value || !selectedItem.value) return
  if (judgeForm.result === 'NG') {
    if (!judgeForm.defectCode) {
      ElMessage.warning('判定 NG 时必须选择缺陷代码')
      return
    }
    if (Number(judgeForm.defectQty) <= 0) {
      ElMessage.warning('判定 NG 时不良数量必须大于 0')
      return
    }
  }
  saving.value = true
  try {
    const body = {
      measuredValue: judgeForm.measuredValue,
      defectCode: judgeForm.result === 'NG' ? judgeForm.defectCode : '',
      defectQty: judgeForm.result === 'NG' ? judgeForm.defectQty : 0,
      dutyType: judgeForm.result === 'NG' ? judgeForm.dutyType : null,
      dutyName: judgeForm.result === 'NG' ? judgeForm.dutyName : '',
      disposal: judgeForm.disposal,
      remark: judgeForm.remark,
    }
    detail.value = await api.post(
      `/erp/quality/inspections/${detail.value.stage}/${detail.value.id}/judge/${selectedItem.value.id}`,
      body,
    )
    judgeVisible.value = false
    ElMessage.success(judgeForm.result === 'NG' ? 'NG 已登记并写入不良台账' : '检验项目判定为 OK')
    await loadInspections()
  } catch (error) {
    ElMessage.error(error.message || '单项判定失败')
  } finally {
    saving.value = false
  }
}

function openSample(item) {
  selectedSampleItem.value = item
  const nextNo = Math.max(0, ...(item.samples || []).map((sample) => Number(sample.sampleNo || 0))) + 1
  resetReactive(sampleForm, {
    ...defaultSampleForm(),
    sampleNo: Math.min(nextNo, 100),
  })
  sampleVisible.value = true
}

function editSample(sample) {
  resetReactive(sampleForm, {
    sampleNo: Number(sample.sampleNo || 1),
    measuredValue: sample.measuredValue || '',
    numericValue: sample.numericValue,
    manualResult: sample.manualResult || sample.autoResult || 'OK',
    defectCode: sample.defectCode || '',
    defectQty: Number(sample.defectQty || 1),
    remark: sample.remark || '',
  })
}

function limitLabel(item) {
  if (item.valueType !== 'NUMERIC') return '—'
  const lower = item.lowerLimit == null ? '−∞' : item.lowerLimit
  const upper = item.upperLimit == null ? '+∞' : item.upperLimit
  return `${lower} ~ ${upper}${item.unit ? ` ${item.unit}` : ''}`
}

async function submitSample() {
  if (!detail.value || !selectedSampleItem.value) return
  if (selectedSampleItem.value.valueType === 'NUMERIC'
      && (sampleForm.numericValue == null || Number.isNaN(Number(sampleForm.numericValue)))) {
    ElMessage.warning('请录入数值型样品实测值')
    return
  }
  saving.value = true
  try {
    const isNumeric = selectedSampleItem.value.valueType === 'NUMERIC'
    const body = {
      sampleNo: sampleForm.sampleNo,
      measuredValue: isNumeric
        ? String(sampleForm.numericValue)
        : sampleForm.measuredValue,
      numericValue: isNumeric ? sampleForm.numericValue : null,
      manualResult: isNumeric ? null : sampleForm.manualResult,
      defectCode: sampleForm.defectCode || '',
      defectQty: sampleForm.defectCode ? sampleForm.defectQty : 0,
      remark: sampleForm.remark,
    }
    detail.value = await api.post(
      `/erp/quality/inspections/${detail.value.stage}/${detail.value.id}/items/${selectedSampleItem.value.id}/samples`,
      body,
    )
    sampleVisible.value = false
    ElMessage.success('样品实测值已保存并完成自动判定')
    await loadInspections()
  } catch (error) {
    ElMessage.error(error.message || '样品实测值保存失败')
  } finally {
    saving.value = false
  }
}

async function concludeInspection() {
  if (!detail.value) return
  try {
    await ElMessageBox.confirm(
      '系统将按关键项、主要项、一般项自动生成批次结论；已判定后不能继续修改项目结果。',
      '生成批次结论',
      { type: 'warning' },
    )
    detail.value = await api.post(
      `/erp/quality/inspections/${detail.value.stage}/${detail.value.id}/conclude`,
    )
    ElMessage.success('批次结论已生成')
    await loadInspections()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') {
      ElMessage.error(error.message || '批次汇总失败')
    }
  }
}

function openReview() {
  if (!detail.value) return
  if (detail.value.stage === 'IQC') {
    reviewForm.action = '入库放行'
  } else if (detail.value.stage === 'FQC') {
    reviewForm.action = detail.value.conclusion === '不合格' ? '隔离' : '放行'
  } else {
    reviewForm.action = '放行'
  }
  reviewForm.remark = ''
  reviewVisible.value = true
}

async function submitReview() {
  if (!detail.value || !reviewForm.action) {
    ElMessage.warning('请选择审核动作')
    return
  }
  saving.value = true
  try {
    detail.value = await api.post(
      `/erp/quality/inspections/${detail.value.stage}/${detail.value.id}/review`,
      reviewForm,
    )
    reviewVisible.value = false
    ElMessage.success('质检审核已完成')
    await Promise.all([loadInspections(), loadOverview()])
  } catch (error) {
    ElMessage.error(error.message || '审核失败')
  } finally {
    saving.value = false
  }
}

function openLedger(row) {
  selectedLedger.value = row
  resetReactive(ledgerForm, {
    recordStatus: row.recordStatus || '开放',
    dutyType: row.dutyType,
    dutyName: row.dutyName || '',
    handlerCode: row.handlerCode || '',
    disposalCode: row.disposalCode || '',
    remark: row.remark || '',
  })
  ledgerVisible.value = true
}

async function submitLedger() {
  if (!selectedLedger.value) return
  saving.value = true
  try {
    await api.put(`/erp/quality/defect-records/${selectedLedger.value.id}`, ledgerForm)
    ledgerVisible.value = false
    ElMessage.success('不良台账已更新')
    await Promise.all([loadLedger(), loadOverview()])
  } catch (error) {
    ElMessage.error(error.message || '不良台账更新失败')
  } finally {
    saving.value = false
  }
}

function openStandard(row = null) {
  editingStandardId.value = row?.id || null
  resetReactive(
    standardForm,
    row
      ? {
          itemCode: row.itemCode,
          stage: row.stage,
          process: row.process,
          itemName: row.itemName,
          methodTool: row.methodTool || '',
          standardReq: row.standardReq || '',
          aqlPlan: row.aqlPlan || '',
          frequency: row.frequency || '',
          judgeLevel: row.judgeLevel,
          sortNo: Number(row.sortNo || 0),
          status: Number(row.status),
          remark: row.remark || '',
        }
      : defaultStandardForm(),
  )
  standardVisible.value = true
}

async function submitStandard() {
  saving.value = true
  try {
    if (editingStandardId.value) {
      await api.put(`/erp/quality/standards/${editingStandardId.value}`, standardForm)
    } else {
      await api.post('/erp/quality/standards', standardForm)
    }
    standardVisible.value = false
    ElMessage.success('检验标准已保存')
    await loadDictionaries()
  } catch (error) {
    ElMessage.error(error.message || '检验标准保存失败')
  } finally {
    saving.value = false
  }
}

function openDefectCode(row = null) {
  editingDefectCodeId.value = row?.id || null
  resetReactive(
    defectCodeForm,
    row
      ? {
          defectCode: row.defectCode,
          defectCategory: row.defectCategory,
          defectDesc: row.defectDesc,
          applyStage: row.applyStage || '',
          judgeLevel: row.judgeLevel,
          status: Number(row.status),
          remark: row.remark || '',
        }
      : defaultDefectCodeForm(),
  )
  defectCodeVisible.value = true
}

async function submitDefectCode() {
  saving.value = true
  try {
    if (editingDefectCodeId.value) {
      await api.put(`/erp/quality/defects/${editingDefectCodeId.value}`, defectCodeForm)
    } else {
      await api.post('/erp/quality/defects', defectCodeForm)
    }
    defectCodeVisible.value = false
    ElMessage.success('缺陷代码已保存')
    await loadDictionaries()
  } catch (error) {
    ElMessage.error(error.message || '缺陷代码保存失败')
  } finally {
    saving.value = false
  }
}

function reviewActions(stage, conclusion) {
  if (stage === 'IQC') return ['入库放行', '特采接收', '隔离']
  if (stage === 'FQC') return conclusion === '不合格' ? ['隔离'] : ['放行']
  return ['放行', '暂缓放行', '拒放出货']
}

onMounted(loadAll)
</script>

<template>
  <div v-loading="loading" class="quality-view">
    <section class="erp-hero quality-hero">
      <div>
        <p class="page-kicker">QUALITY CONTROL · CLOSED LOOP</p>
        <h2>从来料到出货的质量闭环</h2>
        <p>
          检验标准自动带入检验单，NG 项目同步进入不良台账；IQC 与 OQC
          的放行结论由质量主管审核确认。
        </p>
      </div>
      <div class="erp-hero-mark">质</div>
    </section>

    <div class="erp-summary-grid quality-summary-grid">
      <article class="erp-summary-card">
        <span>检验单据总数</span>
        <strong>{{ summary.totalInspections || 0 }}</strong>
        <small>覆盖 IQC / IPQC / FQC / OQC</small>
      </article>
      <article class="erp-summary-card quality-summary-warning">
        <span>待检与在检</span>
        <strong>{{ summary.pendingInspections || 0 }}</strong>
        <small>需要检验员继续推进</small>
      </article>
      <article class="erp-summary-card quality-summary-success">
        <span>批次合格率</span>
        <strong>{{ passRateText(currentPassRate, summary.concludedInspections) }}</strong>
        <small>
          {{ hasConcludedInspections ? '已形成批次结论的单据' : '暂无已判定批次' }}
        </small>
      </article>
      <article class="erp-summary-card quality-summary-danger">
        <span>开放不良</span>
        <strong>{{ summary.openDefects || 0 }}</strong>
        <small>待责任分析、处置或关闭</small>
      </article>
    </div>

    <section class="erp-panel">
      <el-tabs v-model="activeTab" class="erp-tabs quality-tabs" @tab-change="refreshActive">
        <el-tab-pane label="质检总览" name="overview">
          <div class="quality-stage-grid">
            <article
              v-for="stage in stageCards"
              :key="stage.value"
              class="quality-stage-card"
            >
              <div>
                <span>{{ stage.value }}</span>
                <strong>{{ stage.short }}</strong>
                <small>{{ stage.hint }}</small>
              </div>
              <div class="quality-stage-count">
                <strong>{{ stage.pending }}</strong>
                <small>待处理</small>
              </div>
              <el-button
                v-if="canInspection"
                plain
                type="primary"
                size="small"
                @click="openCreate(stage.value)"
              >
                发起检验
              </el-button>
            </article>
          </div>

          <div class="quality-overview-grid">
            <article class="quality-focus-card">
              <div class="quality-panel-heading">
                <div>
                  <span>质量闭环状态</span>
                  <h3>批次结论与不良处置</h3>
                </div>
                <el-tag type="success" effect="plain">运行中</el-tag>
              </div>
              <div class="quality-closure-bar">
                <div>
                  <span>已形成结论</span>
                  <strong>{{ summary.concludedInspections || 0 }}</strong>
                </div>
                <div>
                  <span>已审核放行</span>
                  <strong>{{ summary.releasedInspections || 0 }}</strong>
                </div>
                <div>
                  <span>开放不良占比</span>
                  <strong>{{ hasConcludedInspections ? `${openDefectRatio}%` : '—' }}</strong>
                </div>
              </div>
              <p class="erp-quick-note">
                推荐顺序：来源单据建立 → 发起检验 → 逐项判定 → 生成批次结论 →
                IQC/OQC 审核放行 → 质量工程师关闭不良台账。
              </p>
            </article>

            <article class="quality-focus-card">
              <div class="quality-panel-heading">
                <div>
                  <span>重点缺陷</span>
                  <h3>不良发生次数 Top 6</h3>
                </div>
                <el-button link type="primary" @click="activeTab = 'analytics'">
                  查看分析
                </el-button>
              </div>
              <div v-if="pareto.length" class="quality-defect-rank">
                <div v-for="(row, index) in pareto.slice(0, 6)" :key="`${row.stage}-${row.defectCode}`">
                  <span class="quality-rank-no">{{ String(index + 1).padStart(2, '0') }}</span>
                  <span class="quality-rank-name">
                    <strong>{{ row.defectCode }}</strong>
                    <small>{{ row.defectDesc }}</small>
                  </span>
                  <span class="quality-rank-value">{{ Number(row.defectQty || 0) }}</span>
                </div>
              </div>
              <el-empty v-else description="尚无不良台账数据" :image-size="68" />
            </article>
          </div>
        </el-tab-pane>

        <el-tab-pane label="检验执行" name="inspections">
          <div class="quality-table-meta">
            <div>
              <h3>检验单据</h3>
              <span>统一管理来料、制程、成品和出货检验</span>
            </div>
            <el-button v-if="canInspection" type="primary" @click="openCreate('IQC')">
              发起检验
            </el-button>
          </div>

          <el-tabs
            v-model="inspectionStageFilter"
            class="quality-stage-tabs"
            @tab-change="searchInspections"
          >
            <el-tab-pane label="全部" name="ALL" />
            <el-tab-pane
              v-for="stage in stages"
              :key="stage.value"
              :label="stage.value"
              :name="stage.value"
            />
          </el-tabs>

          <div class="erp-filter-bar quality-filter-bar">
            <div class="toolbar">
              <el-input
                v-model="inspectionPage.keyword"
                class="quality-search"
                clearable
                placeholder="搜索检验单号、来源单号、供应商或物料"
                @keyup.enter="searchInspections"
              />
              <el-button type="primary" plain @click="searchInspections">查询</el-button>
            </div>
          </div>

          <el-table :data="inspectionPage.items" stripe>
            <el-table-column label="检验单" min-width="170">
              <template #default="{ row }">
                <strong class="document-no">{{ row.inspectionNo }}</strong>
                <small class="quality-block">{{ formatDate(row.inspectionDate) }}</small>
              </template>
            </el-table-column>
            <el-table-column label="环节" width="105">
              <template #default="{ row }">
                <el-tag effect="plain">{{ row.stage }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="检验方案" min-width="145">
              <template #default="{ row }">
                {{ row.planCode ? `${row.planCode} V${row.planVersion}` : '通用标准' }}
              </template>
            </el-table-column>
            <el-table-column label="来源单据" min-width="150">
              <template #default="{ row }">
                {{ row.sourceNo || '—' }}
                <small class="quality-block">{{ row.partnerName || '—' }}</small>
              </template>
            </el-table-column>
            <el-table-column label="物料 / 产品" min-width="190">
              <template #default="{ row }">{{ row.materialProduct || '—' }}</template>
            </el-table-column>
            <el-table-column label="批量 / 抽样" width="125" align="right">
              <template #default="{ row }">
                {{ quantity(row.batchQty) }} / {{ quantity(row.sampleQty) }}
              </template>
            </el-table-column>
            <el-table-column label="检验进度" width="105" align="center">
              <template #default="{ row }">
                <strong>{{ itemProgress(row) }}</strong>
                <small v-if="Number(row.ngCount)" class="quality-block quality-danger">
                  NG {{ row.ngCount }}
                </small>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="105" align="center">
              <template #default="{ row }">
                <el-tag :type="statusType(row.status)" size="small">{{ row.status }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="批次结论" width="125" align="center">
              <template #default="{ row }">
                <el-tag :type="conclusionType(row.conclusion)" effect="plain" size="small">
                  {{ row.conclusion || '待汇总' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="105" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openDetail(row)">查看检验</el-button>
              </template>
            </el-table-column>
          </el-table>
          <TablePagination
            :page="inspectionPage.page"
            :page-size="inspectionPage.pageSize"
            :total="inspectionPage.total"
            @change="changeInspectionPage"
          />
        </el-tab-pane>

        <el-tab-pane label="不良台账" name="ledger">
          <div class="quality-table-meta">
            <div>
              <h3>统一不良台账</h3>
              <span>所有 NG 项目自动落账，后续补充责任、处置与关闭状态</span>
            </div>
            <el-tag type="warning" effect="plain">
              开放 {{ summary.openDefects || 0 }} 条
            </el-tag>
          </div>

          <div class="erp-filter-bar quality-filter-bar">
            <div class="toolbar">
              <el-select v-model="ledgerStageFilter" style="width: 150px">
                <el-option label="全部环节" value="ALL" />
                <el-option
                  v-for="stage in stages"
                  :key="stage.value"
                  :label="stage.value"
                  :value="stage.value"
                />
              </el-select>
              <el-select v-model="ledgerPage.status" clearable placeholder="全部状态" style="width: 130px">
                <el-option label="开放" value="开放" />
                <el-option label="已处理" value="已处理" />
                <el-option label="已关闭" value="已关闭" />
              </el-select>
              <el-input
                v-model="ledgerPage.keyword"
                class="quality-search"
                clearable
                placeholder="搜索检验单、物料、批次或缺陷"
                @keyup.enter="searchLedger"
              />
              <el-button type="primary" plain @click="searchLedger">查询</el-button>
            </div>
          </div>

          <el-table :data="ledgerPage.items" stripe>
            <el-table-column label="来源检验单" min-width="155">
              <template #default="{ row }">
                <strong class="document-no">{{ row.orderNo }}</strong>
                <small class="quality-block">{{ row.stage }} · {{ formatDate(row.discoverTime) }}</small>
              </template>
            </el-table-column>
            <el-table-column label="物料 / 产品" min-width="185">
              <template #default="{ row }">{{ row.productModel || '—' }}</template>
            </el-table-column>
            <el-table-column label="缺陷" min-width="190">
              <template #default="{ row }">
                <strong>{{ row.defectCode }}</strong>
                <small class="quality-block">{{ row.defectDesc }}</small>
              </template>
            </el-table-column>
            <el-table-column prop="defectQty" label="不良数量" width="105" align="right" />
            <el-table-column label="责任归属" width="120">
              <template #default="{ row }">
                {{ row.dutyName || dutyTypeLabel(row.dutyType) }}
              </template>
            </el-table-column>
            <el-table-column label="处置" width="110">
              <template #default="{ row }">{{ row.disposalCode || '待处置' }}</template>
            </el-table-column>
            <el-table-column label="状态" width="100" align="center">
              <template #default="{ row }">
                <el-tag
                  :type="row.recordStatus === '已关闭' ? 'success' : row.recordStatus === '已处理' ? 'warning' : 'danger'"
                  size="small"
                >
                  {{ row.recordStatus }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="95" fixed="right">
              <template #default="{ row }">
                <el-button v-if="canDefect" link type="primary" @click="openLedger(row)">
                  处理
                </el-button>
                <span v-else>{{ row.handlerCode || '—' }}</span>
              </template>
            </el-table-column>
          </el-table>
          <TablePagination
            :page="ledgerPage.page"
            :page-size="ledgerPage.pageSize"
            :total="ledgerPage.total"
            @change="changeLedgerPage"
          />
        </el-tab-pane>

        <el-tab-pane label="检验方案" name="plans">
          <QualityPlanManager :can-edit="canPlan" @changed="loadDictionaries" />
        </el-tab-pane>

        <el-tab-pane label="检验标准" name="standards">
          <div class="quality-table-meta">
            <div>
              <h3>检验项目标准</h3>
              <span>发起检验时按环节与工序自动复制到检验单，保证检验口径一致</span>
            </div>
            <el-button v-if="canStandard" type="primary" @click="openStandard()">
              新增检验标准
            </el-button>
          </div>
          <el-table :data="standards" stripe max-height="610">
            <el-table-column prop="itemCode" label="项目编码" width="115" />
            <el-table-column prop="stage" label="环节" width="85" />
            <el-table-column prop="process" label="工序" min-width="120" />
            <el-table-column prop="itemName" label="检验项目" min-width="170" />
            <el-table-column prop="standardReq" label="标准要求" min-width="250" show-overflow-tooltip />
            <el-table-column prop="methodTool" label="方法 / 量具" min-width="145" />
            <el-table-column label="判定级别" width="100" align="center">
              <template #default="{ row }">
                <el-tag
                  :type="row.judgeLevel === '关键项' ? 'danger' : row.judgeLevel === '主要项' ? 'warning' : 'info'"
                  effect="plain"
                  size="small"
                >
                  {{ row.judgeLevel }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="80" align="center">
              <template #default="{ row }">
                <el-tag :type="Number(row.status) === 1 ? 'success' : 'info'" size="small">
                  {{ Number(row.status) === 1 ? '启用' : '停用' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column v-if="canStandard" label="操作" width="80" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openStandard(row)">编辑</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="缺陷字典" name="codes">
          <div class="quality-table-meta">
            <div>
              <h3>不良缺陷代码</h3>
              <span>NG 判定必须选择缺陷代码，用于不良台账、责任分析和 Pareto 统计</span>
            </div>
            <el-button v-if="canStandard" type="primary" @click="openDefectCode()">
              新增缺陷代码
            </el-button>
          </div>
          <el-table :data="defectCodes" stripe max-height="610">
            <el-table-column prop="defectCode" label="代码" width="90" />
            <el-table-column prop="defectCategory" label="分类" width="120" />
            <el-table-column prop="defectDesc" label="缺陷描述" min-width="240" />
            <el-table-column prop="applyStage" label="适用环节" min-width="135" />
            <el-table-column label="建议级别" width="105" align="center">
              <template #default="{ row }">
                <el-tag effect="plain" size="small">{{ row.judgeLevel }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="85" align="center">
              <template #default="{ row }">
                <el-tag :type="Number(row.status) === 1 ? 'success' : 'info'" size="small">
                  {{ Number(row.status) === 1 ? '启用' : '停用' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column v-if="canStandard" label="操作" width="80" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openDefectCode(row)">编辑</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="质量分析" name="analytics">
          <div class="quality-table-meta">
            <div>
              <h3>质量趋势与缺陷 Pareto</h3>
              <span>按检验环节统计批次合格率，并按缺陷代码定位主要质量问题</span>
            </div>
          </div>
          <div class="quality-analytics-grid">
            <article class="quality-analysis-card">
              <div class="quality-panel-heading">
                <div>
                  <span>阶段质量</span>
                  <h3>检验批次合格率</h3>
                </div>
              </div>
              <div class="quality-rate-list">
                <div v-for="rate in passRates" :key="rate.stage" class="quality-rate-item">
                  <div>
                    <strong>{{ stageLabel(rate.stage) }}</strong>
                    <span>{{ rate.passed || 0 }} / {{ rate.total || 0 }} 批合格</span>
                  </div>
                  <div class="quality-rate-track">
                    <i :style="{ width: `${Number(rate.passRate || 0)}%` }"></i>
                  </div>
                  <b>{{ Number(rate.passRate || 0).toFixed(2) }}%</b>
                </div>
              </div>
              <el-empty v-if="!passRates.length" description="尚无已判定批次" :image-size="76" />
            </article>

            <article class="quality-analysis-card">
              <div class="quality-panel-heading">
                <div>
                  <span>缺陷 Pareto</span>
                  <h3>主要不良项目</h3>
                </div>
                <el-tag type="info" effect="plain">按不良数量排序</el-tag>
              </div>
              <div v-if="pareto.length" class="quality-pareto-list">
                <div v-for="row in pareto" :key="`${row.stage}-${row.defectCode}`" class="quality-pareto-row">
                  <div class="quality-pareto-label">
                    <strong>{{ row.defectCode }} · {{ row.defectDesc }}</strong>
                    <span>{{ row.stage }} · {{ row.occurrences }} 次</span>
                  </div>
                  <div class="quality-rate-track">
                    <i :style="{ width: `${Math.max(4, Number(row.defectQty || 0) / maxParetoQty * 100)}%` }"></i>
                  </div>
                  <b>{{ quantity(row.defectQty) }}</b>
                </div>
              </div>
              <el-empty v-else description="尚无不良台账数据" :image-size="76" />
            </article>
          </div>
        </el-tab-pane>
      </el-tabs>
    </section>

    <el-dialog
      v-model="createVisible"
      title="发起质量检验"
      width="min(760px, 94vw)"
      destroy-on-close
      append-to-body
    >
      <p class="erp-quick-note quality-dialog-note">
        选择来源单据后，系统优先匹配产品、物料、客户、供应商和工序对应的生效方案，并冻结方案版本与检验项目；未匹配时沿用通用检验标准。
      </p>
      <div class="form-grid form-grid-2">
        <el-form-item label="检验环节" required>
          <el-select v-model="createForm.stage" style="width: 100%" @change="changeCreateStage">
            <el-option
              v-for="stage in stages"
              :key="stage.value"
              :label="stage.label"
              :value="stage.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="检验日期">
          <el-date-picker
            v-model="createForm.inspectionDate"
            value-format="YYYY-MM-DD"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="检验方案" class="quality-span-2">
          <el-select
            v-model="createForm.planId"
            clearable
            filterable
            placeholder="可手工指定当前生效方案"
            style="width: 100%"
          >
            <el-option
              v-for="plan in availablePlans"
              :key="plan.id"
              :label="`${plan.planCode} V${plan.versionNo} · ${plan.planName}`"
              :value="plan.id"
            >
              <div class="quality-source-option">
                <strong>{{ plan.planCode }} V{{ plan.versionNo }}</strong>
                <span>{{ plan.planName }} · {{ plan.samplePlan || '未配置抽样规则' }}</span>
              </div>
            </el-option>
          </el-select>
        </el-form-item>
        <el-form-item label="来源单据" required class="quality-span-2">
          <el-select
            v-model="createForm.sourceOptionId"
            filterable
            remote
            reserve-keyword
            :remote-method="loadSources"
            :loading="sourceLoading"
            placeholder="输入单号、供应商、客户、物料或工单搜索"
            style="width: 100%"
            @change="sourceChanged"
          >
            <el-option
              v-for="source in sourceOptions"
              :key="source.id"
              :label="`${source.sourceNo} · ${source.batchNo || ''} · ${source.itemCode || ''} ${source.itemName || ''} · ${source.partnerName || ''}`"
              :value="source.id"
            >
              <div class="quality-source-option">
                <strong>
                  {{ source.sourceNo }}
                  <template v-if="source.batchNo"> · 批次 {{ source.batchNo }}</template>
                  · {{ source.itemCode }}
                </strong>
                <span>{{ source.itemName }} · {{ source.partnerName || '生产部' }}</span>
              </div>
            </el-option>
          </el-select>
        </el-form-item>
        <el-form-item v-if="createForm.stage === 'IPQC'" label="巡检工序" required>
          <el-select
            v-model="createForm.process"
            filterable
            allow-create
            style="width: 100%"
            @change="sourceChanged(createForm.sourceOptionId)"
          >
            <el-option label="卷绕/装配" value="卷绕/装配" />
            <el-option label="含浸" value="含浸" />
            <el-option label="组立" value="组立" />
            <el-option label="老化" value="老化" />
            <el-option label="制程首件" value="制程首件" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="createForm.stage === 'IPQC'" label="班次">
          <el-select v-model="createForm.shift" style="width: 100%">
            <el-option label="白班" value="白班" />
            <el-option label="夜班" value="夜班" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="createForm.stage === 'IPQC'" label="机台 / 线别">
          <el-input v-model="createForm.machineNo" placeholder="例如 DJ-01" />
        </el-form-item>
        <el-form-item label="批量">
          <el-input-number v-model="createForm.batchQty" :min="0" :precision="4" style="width: 100%" />
        </el-form-item>
        <el-form-item label="抽样数量">
          <el-input-number v-model="createForm.sampleQty" :min="0" :precision="4" style="width: 100%" />
        </el-form-item>
        <el-form-item label="检验员工号">
          <el-input v-model="createForm.inspectorCode" placeholder="例如 QA-01" />
        </el-form-item>
        <el-form-item label="复核 / 班组长工号">
          <el-input v-model="createForm.reviewerCode" />
        </el-form-item>
        <el-form-item
          v-if="['IQC', 'OQC'].includes(createForm.stage)"
          label="放行人工号"
        >
          <el-input v-model="createForm.releaseCode" placeholder="用于 IQC / OQC 放行记录" />
        </el-form-item>
        <el-form-item v-if="createForm.stage === 'FQC'" label="品牌">
          <el-input v-model="createForm.brand" />
        </el-form-item>
        <el-form-item v-if="createForm.stage === 'FQC'" label="外壳规格">
          <el-input v-model="createForm.caseSpec" />
        </el-form-item>
        <el-form-item label="备注" class="quality-span-2">
          <el-input v-model="createForm.remark" type="textarea" :rows="2" />
        </el-form-item>
      </div>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitCreate">
          创建并带入检验标准
        </el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="detailVisible"
      :title="detail ? `${detail.stage} 检验 · ${detail.inspectionNo}` : '检验明细'"
      width="min(1180px, 97vw)"
      append-to-body
    >
      <template v-if="detail">
        <div class="quality-detail-head">
          <div>
            <span>来源单据</span>
            <strong>{{ detail.sourceNo || '—' }}</strong>
            <small>{{ detail.partnerName || detail.workOrderNo || '—' }}</small>
          </div>
          <div>
            <span>物料 / 产品</span>
            <strong>{{ detail.materialProduct || detail.productModel || '—' }}</strong>
            <small>批次 {{ detail.batchNo || detail.materialBatch || '—' }}</small>
          </div>
          <div>
            <span>检验日期</span>
            <strong>{{ formatDate(detail.inspectionDate) }}</strong>
            <small>检验员 {{ detail.inspectorCode || '—' }}</small>
          </div>
          <div>
            <span>当前结论</span>
            <el-tag :type="conclusionType(detail.conclusion)" effect="plain">
              {{ detail.conclusion || '待汇总' }}
            </el-tag>
            <small>{{ detail.status }}</small>
            <small v-if="detail.planCode">
              方案 {{ detail.planCode }} V{{ detail.planVersion }}
            </small>
          </div>
        </div>

        <div class="quality-detail-actions">
          <span>
            已判定 {{ detail.judgedCount || 0 }} / {{ detail.itemCount || 0 }}，
            NG {{ detail.ngCount || 0 }} 项
          </span>
          <div>
            <el-button
              v-if="canInspection && ['待检', '检验中'].includes(detail.status)"
              type="primary"
              plain
              :disabled="Number(detail.judgedCount || 0) < Number(detail.itemCount || 0)"
              @click="concludeInspection"
            >
              生成批次结论
            </el-button>
            <el-button
              v-if="
                canApprove
                  && ['IQC', 'FQC', 'OQC'].includes(detail.stage)
                  && detail.status === '已判定'
              "
              type="success"
              @click="openReview"
            >
              审核放行
            </el-button>
          </div>
        </div>

        <el-table :data="activeInspectionItems" size="small" stripe max-height="430">
          <el-table-column prop="itemCode" label="项目编码" width="110" />
          <el-table-column prop="itemName" label="检验项目" min-width="155" />
          <el-table-column prop="standardReq" label="标准要求" min-width="245" show-overflow-tooltip />
          <el-table-column prop="methodTool" label="方法 / 量具" min-width="130" />
          <el-table-column label="自动判定规则" min-width="155">
            <template #default="{ row }">
              {{ limitLabel(row) }}
              <small v-if="row.targetValue" class="quality-block">
                目标 {{ row.targetValue }}
              </small>
            </template>
          </el-table-column>
          <el-table-column label="样品进度" width="95" align="center">
            <template #default="{ row }">
              {{ Number(row.sampleCountSaved || 0) }} /
              {{ Number(row.sampleCount || 0) || '按实' }}
            </template>
          </el-table-column>
          <el-table-column label="判定级别" width="95" align="center">
            <template #default="{ row }">
              <el-tag
                :type="row.judgeLevel === '关键项' ? 'danger' : row.judgeLevel === '主要项' ? 'warning' : 'info'"
                size="small"
                effect="plain"
              >
                {{ row.judgeLevel }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="measuredValue" label="实测值" min-width="115" />
          <el-table-column label="单项判定" width="95" align="center">
            <template #default="{ row }">
              <el-tag
                :type="row.judgeResult === 'OK' ? 'success' : row.judgeResult === 'NG' ? 'danger' : 'info'"
                size="small"
              >
                {{ row.judgeResult || '待判定' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="不良信息" min-width="130">
            <template #default="{ row }">
              <span v-if="row.defectCode">{{ row.defectCode }} · {{ quantity(row.defectQty) }}</span>
              <span v-else>—</span>
            </template>
          </el-table-column>
          <el-table-column v-if="canInspection" label="操作" width="125" fixed="right">
            <template #default="{ row }">
              <el-button
                v-if="!['已判定', '已审核', '已关闭'].includes(detail.status)"
                link
                type="success"
                @click="openSample(row)"
              >
                样品
              </el-button>
              <el-button
                v-if="
                  !['已判定', '已审核', '已关闭'].includes(detail.status)
                    && row.valueType !== 'NUMERIC'
                "
                link
                type="primary"
                @click="openJudge(row)"
              >
                判定
              </el-button>
              <span v-else>—</span>
            </template>
          </el-table-column>
        </el-table>
      </template>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="judgeVisible"
      :title="selectedItem ? `检验判定 · ${selectedItem.itemName}` : '检验判定'"
      width="min(620px, 94vw)"
      append-to-body
    >
      <p v-if="selectedItem" class="erp-quick-note quality-dialog-note">
        标准要求：{{ selectedItem.standardReq || '—' }}
      </p>
      <div class="form-grid form-grid-2">
        <el-form-item label="判定结果" required class="quality-span-2">
          <el-radio-group v-model="judgeForm.result">
            <el-radio-button label="OK">OK 合格</el-radio-button>
            <el-radio-button label="NG">NG 不合格</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="实测值 / 检验记录" class="quality-span-2">
          <el-input v-model="judgeForm.measuredValue" type="textarea" :rows="2" />
        </el-form-item>
        <template v-if="judgeForm.result === 'NG'">
          <el-form-item label="缺陷代码" required>
            <el-select v-model="judgeForm.defectCode" filterable style="width: 100%">
              <el-option
                v-for="code in filteredJudgeCodes"
                :key="code.id"
                :label="`${code.defectCode} · ${code.defectDesc}`"
                :value="code.defectCode"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="不良数量" required>
            <el-input-number
              v-model="judgeForm.defectQty"
              :min="0.0001"
              :precision="4"
              style="width: 100%"
            />
          </el-form-item>
          <el-form-item label="责任类型">
            <el-select v-model="judgeForm.dutyType" clearable style="width: 100%">
              <el-option
                v-for="duty in dutyTypes"
                :key="duty.value"
                :label="duty.label"
                :value="duty.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="责任方 / 工序">
            <el-input v-model="judgeForm.dutyName" placeholder="可后续在不良台账补充" />
          </el-form-item>
          <el-form-item label="建议处置">
            <el-input v-model="judgeForm.disposal" placeholder="退回 / 返工 / 让步 / 报废" />
          </el-form-item>
        </template>
        <el-form-item label="备注" class="quality-span-2">
          <el-input v-model="judgeForm.remark" />
        </el-form-item>
      </div>
      <template #footer>
        <el-button @click="judgeVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitJudge">
          保存判定
        </el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="sampleVisible"
      :title="selectedSampleItem ? `样品实测 · ${selectedSampleItem.itemName}` : '样品实测'"
      width="min(760px, 95vw)"
      append-to-body
    >
      <template v-if="selectedSampleItem">
        <p class="erp-quick-note quality-dialog-note">
          标准：{{ selectedSampleItem.standardReq || '—' }}；
          自动判定：{{ limitLabel(selectedSampleItem) }}；
          要求样品数：{{ selectedSampleItem.sampleCount || '按实录入' }}。
        </p>
        <el-table
          v-if="selectedSampleItem.samples?.length"
          :data="selectedSampleItem.samples"
          size="small"
          stripe
          max-height="210"
          class="quality-sample-list"
        >
          <el-table-column prop="sampleNo" label="样品" width="64" />
          <el-table-column prop="measuredValue" label="实测值" min-width="100" />
          <el-table-column prop="unit" label="单位" width="80" />
          <el-table-column label="自动判定" width="88" align="center">
            <template #default="{ row }">
              <el-tag
                :type="row.autoResult === 'OK' ? 'success' : row.autoResult === 'NG' ? 'danger' : 'info'"
                size="small"
              >
                {{ row.autoResult || row.manualResult || '待判' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="defectCode" label="缺陷" width="75" />
          <el-table-column label="操作" width="65">
            <template #default="{ row }">
              <el-button link type="primary" @click="editSample(row)">修改</el-button>
            </template>
          </el-table-column>
        </el-table>

        <div class="form-grid form-grid-2 quality-sample-form">
          <el-form-item label="样品序号" required>
            <el-input-number
              v-model="sampleForm.sampleNo"
              :min="1"
              :max="100"
              style="width: 100%"
            />
          </el-form-item>
          <el-form-item label="样品实测值" required>
            <el-input-number
              v-if="selectedSampleItem.valueType === 'NUMERIC'"
              v-model="sampleForm.numericValue"
              :controls="false"
              style="width: 100%"
            />
            <el-input
              v-else
              v-model="sampleForm.measuredValue"
              placeholder="例如 合格 / 外观无缺陷"
            />
          </el-form-item>
          <el-form-item
            v-if="selectedSampleItem.valueType !== 'NUMERIC'"
            label="人工判定"
          >
            <el-radio-group v-model="sampleForm.manualResult">
              <el-radio-button label="OK">OK</el-radio-button>
              <el-radio-button label="NG">NG</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="缺陷代码">
            <el-select v-model="sampleForm.defectCode" clearable filterable style="width: 100%">
              <el-option
                v-for="code in filteredJudgeCodes"
                :key="code.id"
                :label="`${code.defectCode} · ${code.defectDesc}`"
                :value="code.defectCode"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="不良数量">
            <el-input-number
              v-model="sampleForm.defectQty"
              :min="0"
              :precision="4"
              style="width: 100%"
            />
          </el-form-item>
          <el-form-item label="样品备注" class="quality-span-2">
            <el-input v-model="sampleForm.remark" />
          </el-form-item>
        </div>
      </template>
      <template #footer>
        <el-button @click="sampleVisible = false">关闭</el-button>
        <el-button type="primary" :loading="saving" @click="submitSample">
          保存并自动判定
        </el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="reviewVisible"
      :title="
        detail?.stage === 'IQC'
          ? 'IQC 审核放行'
          : detail?.stage === 'FQC'
            ? 'FQC 成品批次审核放行'
            : 'OQC 出货放行'
      "
      width="min(560px, 94vw)"
      append-to-body
    >
      <p class="erp-quick-note quality-dialog-note">
        审核动作会更新单据状态与放行标记。FQC 只释放本次生产完工对应的成品批次；
        OQC 存在关键项 NG 或拒放出货结论时不得通过普通审核放行。
      </p>
      <div class="form-grid">
        <el-form-item label="审核动作" required>
          <el-select v-model="reviewForm.action" style="width: 100%">
            <el-option
              v-for="action in reviewActions(detail?.stage, detail?.conclusion)"
              :key="action"
              :label="action"
              :value="action"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="审核意见">
          <el-input v-model="reviewForm.remark" type="textarea" :rows="3" />
        </el-form-item>
      </div>
      <template #footer>
        <el-button @click="reviewVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitReview">
          确认审核
        </el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="ledgerVisible"
      title="不良台账处置"
      width="min(650px, 94vw)"
      append-to-body
    >
      <p v-if="selectedLedger" class="erp-quick-note quality-dialog-note">
        {{ selectedLedger.orderNo }} · {{ selectedLedger.defectCode }}
        {{ selectedLedger.defectDesc }} · 不良数量 {{ quantity(selectedLedger.defectQty) }}
      </p>
      <div class="form-grid form-grid-2">
        <el-form-item label="处理状态" required>
          <el-select v-model="ledgerForm.recordStatus" style="width: 100%">
            <el-option label="开放" value="开放" />
            <el-option label="已处理" value="已处理" />
            <el-option label="已关闭" value="已关闭" />
          </el-select>
        </el-form-item>
        <el-form-item label="责任类型">
          <el-select v-model="ledgerForm.dutyType" clearable style="width: 100%">
            <el-option
              v-for="duty in dutyTypes"
              :key="duty.value"
              :label="duty.label"
              :value="duty.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="责任方 / 工序">
          <el-input v-model="ledgerForm.dutyName" />
        </el-form-item>
        <el-form-item label="处理人工号">
          <el-input v-model="ledgerForm.handlerCode" />
        </el-form-item>
        <el-form-item label="处置方式">
          <el-input v-model="ledgerForm.disposalCode" placeholder="返工 / 退回 / 让步 / 报废" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="ledgerForm.remark" />
        </el-form-item>
      </div>
      <template #footer>
        <el-button @click="ledgerVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitLedger">
          保存台账
        </el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="standardVisible"
      :title="editingStandardId ? '编辑检验标准' : '新增检验标准'"
      width="min(760px, 95vw)"
      append-to-body
    >
      <div class="form-grid form-grid-2">
        <el-form-item label="项目编码" required>
          <el-input v-model="standardForm.itemCode" />
        </el-form-item>
        <el-form-item label="检验环节" required>
          <el-select v-model="standardForm.stage" style="width: 100%">
            <el-option
              v-for="stage in stages"
              :key="stage.value"
              :label="stage.label"
              :value="stage.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="检验工序" required>
          <el-input v-model="standardForm.process" />
        </el-form-item>
        <el-form-item label="检验项目名称" required>
          <el-input v-model="standardForm.itemName" />
        </el-form-item>
        <el-form-item label="规格 / 标准要求" class="quality-span-2">
          <el-input v-model="standardForm.standardReq" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item label="检验方法 / 量具">
          <el-input v-model="standardForm.methodTool" />
        </el-form-item>
        <el-form-item label="抽样方案 / AQL">
          <el-input v-model="standardForm.aqlPlan" />
        </el-form-item>
        <el-form-item label="频次">
          <el-input v-model="standardForm.frequency" />
        </el-form-item>
        <el-form-item label="判定级别" required>
          <el-select v-model="standardForm.judgeLevel" style="width: 100%">
            <el-option
              v-for="level in judgeLevels"
              :key="level.value"
              :label="level.label"
              :value="level.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="排序号">
          <el-input-number v-model="standardForm.sortNo" :min="0" style="width: 100%" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="standardForm.status" style="width: 100%">
            <el-option label="启用" :value="1" />
            <el-option label="停用" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注" class="quality-span-2">
          <el-input v-model="standardForm.remark" />
        </el-form-item>
      </div>
      <template #footer>
        <el-button @click="standardVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitStandard">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="defectCodeVisible"
      :title="editingDefectCodeId ? '编辑缺陷代码' : '新增缺陷代码'"
      width="min(620px, 94vw)"
      append-to-body
    >
      <div class="form-grid form-grid-2">
        <el-form-item label="缺陷代码" required>
          <el-input v-model="defectCodeForm.defectCode" maxlength="10" />
        </el-form-item>
        <el-form-item label="缺陷分类" required>
          <el-input v-model="defectCodeForm.defectCategory" />
        </el-form-item>
        <el-form-item label="缺陷描述" required class="quality-span-2">
          <el-input v-model="defectCodeForm.defectDesc" />
        </el-form-item>
        <el-form-item label="适用环节">
          <el-input
            v-model="defectCodeForm.applyStage"
            placeholder="例如 IQC 或 FQC,OQC"
          />
        </el-form-item>
        <el-form-item label="建议判定级别">
          <el-select v-model="defectCodeForm.judgeLevel" style="width: 100%">
            <el-option
              v-for="level in judgeLevels"
              :key="level.value"
              :label="level.label"
              :value="level.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="defectCodeForm.status" style="width: 100%">
            <el-option label="启用" :value="1" />
            <el-option label="停用" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="defectCodeForm.remark" />
        </el-form-item>
      </div>
      <template #footer>
        <el-button @click="defectCodeVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitDefectCode">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.quality-view {
  min-height: 320px;
}

.quality-hero {
  background: linear-gradient(120deg, #082d4c, #0d5684 64%, #1474a8);
}

.quality-summary-grid {
  grid-template-columns: repeat(4, minmax(0, 1fr));
}

.quality-summary-warning strong {
  color: #b77710;
}

.quality-summary-success strong {
  color: #13835d;
}

.quality-summary-danger strong {
  color: #bf4141;
}

.quality-tabs :deep(.el-tabs__header),
.quality-stage-tabs :deep(.el-tabs__header) {
  overflow-x: auto;
}

.quality-stage-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
  margin-bottom: 18px;
}

.quality-stage-card {
  min-height: 174px;
  padding: 17px;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 12px;
  border: 1px solid #dceaf5;
  border-radius: 16px;
  background: linear-gradient(145deg, #fbfdff, #f1f8fd);
}

.quality-stage-card > div:first-child > span,
.quality-stage-card > div:first-child > strong,
.quality-stage-card > div:first-child > small {
  display: block;
}

.quality-stage-card > div:first-child > span {
  color: #1b6e9f;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.14em;
}

.quality-stage-card > div:first-child > strong {
  margin-top: 4px;
  color: #173d61;
  font-family: Georgia, "Songti SC", serif;
  font-size: 21px;
  font-weight: 500;
}

.quality-stage-card > div:first-child > small {
  margin-top: 5px;
  color: #7990a3;
  font-size: 11px;
}

.quality-stage-card .el-button {
  margin-top: auto;
}

.quality-stage-count {
  display: flex;
  align-items: baseline;
  gap: 7px;
}

.quality-stage-count strong {
  color: #0e6e9f;
  font-size: 28px;
  font-weight: 500;
}

.quality-stage-count small {
  color: #8195a7;
  font-size: 11px;
}

.quality-overview-grid,
.quality-analytics-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.quality-focus-card,
.quality-analysis-card {
  padding: 18px;
  border: 1px solid #e0ebf4;
  border-radius: 16px;
  background: #fbfdff;
}

.quality-panel-heading {
  margin-bottom: 16px;
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
}

.quality-panel-heading span,
.quality-panel-heading h3 {
  display: block;
}

.quality-panel-heading span {
  color: #7590a5;
  font-size: 10px;
  letter-spacing: 0.08em;
  text-transform: uppercase;
}

.quality-panel-heading h3 {
  margin: 4px 0 0;
  color: #173d61;
  font-family: Georgia, "Songti SC", serif;
  font-size: 19px;
  font-weight: 500;
}

.quality-closure-bar {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}

.quality-closure-bar > div {
  padding: 12px;
  border-radius: 12px;
  background: #f1f8fd;
}

.quality-closure-bar span,
.quality-closure-bar strong {
  display: block;
}

.quality-closure-bar span {
  color: #778ea1;
  font-size: 11px;
}

.quality-closure-bar strong {
  margin-top: 5px;
  color: #155d86;
  font-size: 23px;
  font-weight: 500;
}

.quality-focus-card .erp-quick-note {
  margin-top: 14px;
  margin-bottom: 0;
}

.quality-defect-rank > div {
  padding: 10px 0;
  display: grid;
  grid-template-columns: 34px minmax(0, 1fr) auto;
  align-items: center;
  gap: 10px;
  border-bottom: 1px solid #edf2f7;
}

.quality-defect-rank > div:last-child {
  border-bottom: 0;
}

.quality-rank-no {
  color: #b2c0cc;
  font-family: Georgia, serif;
  font-size: 14px;
}

.quality-rank-name strong,
.quality-rank-name small {
  display: block;
}

.quality-rank-name strong {
  color: #2d597c;
  font-size: 12px;
}

.quality-rank-name small {
  margin-top: 2px;
  color: #8093a3;
  font-size: 10px;
}

.quality-rank-value {
  color: #bf4b4b;
  font-family: Georgia, serif;
  font-size: 19px;
}

.quality-table-meta {
  margin: 6px 0 14px;
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 18px;
}

.quality-table-meta h3 {
  margin: 0 0 4px;
  color: #173d61;
  font-family: Georgia, "Songti SC", serif;
  font-size: 20px;
  font-weight: 500;
}

.quality-table-meta span {
  color: #7b90a3;
  font-size: 11px;
}

.quality-filter-bar {
  border-radius: 12px;
}

.quality-stage-tabs :deep(.el-tabs__header) {
  margin-bottom: 14px;
}

.quality-filter-bar .toolbar {
  align-items: center;
}

.quality-search {
  width: min(340px, 34vw);
}

.quality-block {
  display: block;
  margin-top: 3px;
  color: #8a9cad;
  font-size: 10px;
}

.quality-danger {
  color: #c24646;
}

.quality-rate-list,
.quality-pareto-list {
  display: flex;
  flex-direction: column;
  gap: 17px;
}

.quality-rate-item {
  display: grid;
  grid-template-columns: 155px minmax(90px, 1fr) 68px;
  align-items: center;
  gap: 12px;
}

.quality-rate-item > div:first-child strong,
.quality-rate-item > div:first-child span {
  display: block;
}

.quality-rate-item > div:first-child strong {
  color: #315a78;
  font-size: 12px;
}

.quality-rate-item > div:first-child span {
  margin-top: 2px;
  color: #8a9cab;
  font-size: 10px;
}

.quality-rate-item > b,
.quality-pareto-row > b {
  color: #1b6f9f;
  font-family: Georgia, serif;
  font-weight: 500;
  text-align: right;
}

.quality-rate-track {
  height: 8px;
  overflow: hidden;
  border-radius: 999px;
  background: #e9f1f7;
}

.quality-rate-track i {
  height: 100%;
  display: block;
  border-radius: inherit;
  background: linear-gradient(90deg, #2a8bc1, #72c7e8);
}

.quality-pareto-row {
  display: grid;
  grid-template-columns: minmax(150px, 1.5fr) minmax(100px, 1fr) 65px;
  align-items: center;
  gap: 12px;
}

.quality-pareto-label strong,
.quality-pareto-label span {
  display: block;
}

.quality-pareto-label strong {
  color: #315a78;
  font-size: 11px;
}

.quality-pareto-label span {
  margin-top: 2px;
  color: #8a9cab;
  font-size: 10px;
}

.quality-dialog-note {
  margin: 0 0 16px;
}

.quality-span-2 {
  grid-column: span 2;
}

.quality-source-option {
  display: flex;
  flex-direction: column;
}

.quality-source-option strong {
  color: #315a78;
  font-size: 12px;
}

.quality-source-option span {
  color: #8a9cab;
  font-size: 10px;
}

.quality-detail-head {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px;
  margin-bottom: 14px;
}

.quality-detail-head > div {
  min-height: 92px;
  padding: 13px;
  border: 1px solid #e0ebf4;
  border-radius: 12px;
  background: #f7fbfe;
}

.quality-detail-head span,
.quality-detail-head strong,
.quality-detail-head small {
  display: block;
}

.quality-detail-head span {
  color: #7f95a7;
  font-size: 10px;
}

.quality-detail-head strong {
  margin-top: 6px;
  color: #285573;
  font-size: 13px;
}

.quality-detail-head small {
  margin-top: 5px;
  color: #8a9cab;
  font-size: 10px;
}

.quality-detail-actions {
  margin-bottom: 12px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
}

.quality-detail-actions > span {
  color: #6f879a;
  font-size: 11px;
}

.quality-detail-actions > div {
  display: flex;
  gap: 8px;
}

.quality-sample-list {
  margin-bottom: 16px;
}

.quality-sample-form {
  padding-top: 14px;
  border-top: 1px solid #e8f0f6;
}

@media (max-width: 1050px) {
  .quality-summary-grid,
  .quality-stage-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .quality-detail-head {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 860px) {
  .quality-span-2 {
    grid-column: auto;
  }

  .quality-view :deep(.table-pagination) {
    justify-content: flex-start;
    overflow-x: auto;
  }
}

@media (max-width: 760px) {
  .quality-summary-grid,
  .quality-stage-grid,
  .quality-overview-grid,
  .quality-analytics-grid,
  .quality-detail-head {
    grid-template-columns: 1fr;
  }

  .quality-search {
    width: 100%;
  }

  .quality-table-meta,
  .quality-detail-actions {
    align-items: flex-start;
    flex-direction: column;
  }

  .quality-closure-bar {
    grid-template-columns: 1fr;
  }

  .quality-rate-item,
  .quality-pareto-row {
    grid-template-columns: 1fr;
  }

  .quality-rate-item > b,
  .quality-pareto-row > b {
    text-align: left;
  }

}
</style>
