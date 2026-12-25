<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'
import { can } from '../auth'
import BomRecipeEditor from '../components/BomRecipeEditor.vue'
import { listFrom } from '../utils/erp'

const loading = ref(false)
const saving = ref(false)
const ruleLoading = ref(false)
const activeTab = ref('materials')
const dialogVisible = ref(false)
const editingId = ref(null)
const formRef = ref()
const ruleProfile = ref(null)
const previewingCode = ref(false)
const previewCodeError = ref('')
let previewCodeTimer = null
let previewCodeRequestId = 0
const master = reactive({
  materials: [],
  categories: [],
  suppliers: [],
  customers: [],
  customerMaterials: [],
  warehouses: [],
  boms: [],
  units: [],
})
const form = reactive(defaultForm())

const tabConfig = {
  materials: { endpoint: 'materials', title: '物料主档', action: '新增物料' },
  categories: { endpoint: 'categories', title: '物料分类', action: '新增分类' },
  suppliers: { endpoint: 'suppliers', title: '供应商档案', action: '新增供应商' },
  customers: { endpoint: 'customers', title: '客户档案', action: '新增客户' },
  customerMaterials: {
    endpoint: 'customer-materials',
    title: '客户料号映射',
    action: '新增客户料号',
  },
  warehouses: { endpoint: 'warehouses', title: '仓库与库位', action: '新增仓库' },
  boms: { endpoint: 'boms', title: '电容器配方 BOM', action: '新增配方 BOM' },
}

const currentConfig = computed(() => tabConfig[activeTab.value])
const currentRows = computed(() => master[activeTab.value] || [])
const materialOptions = computed(() => master.materials || [])
const productOptions = computed(
  () =>
    master.materials.filter(
      (material) => Number(material.materialKind) === 2 || material.materialType === 'FINISHED',
    ),
)
const customerOptions = computed(() => master.customers || [])
const supplierOptions = computed(() => master.suppliers || [])
const activeSupplierOptions = computed(() =>
  supplierOptions.value.filter((supplier) => Number(supplier.status) === 1),
)
const materialSupplierOptions = computed(() =>
  activeSupplierOptions.value.filter((supplier) => /^[A-Z0-9]{2}$/.test(supplier.materialCode || '')),
)
const dialogWidth = computed(() => {
  if (activeTab.value === 'boms') return '1180px'
  if (activeTab.value === 'categories') return '860px'
  if (activeTab.value === 'materials') return '960px'
  return '760px'
})

const visibleCategories = computed(() =>
  (master.categories || []).filter((category) => Number(category.isDeleted) !== 1),
)

const activeCategories = computed(() =>
  visibleCategories.value.filter((category) => Number(category.status) === 1),
)

const categoryParentOptions = computed(() =>
  visibleCategories.value
    .filter((category) => Number(category.levelNo) < 3 && (editingId.value || Number(category.status) === 1))
    .slice()
    .sort((left, right) => String(left.categoryPath || left.categoryCode).localeCompare(String(right.categoryPath || right.categoryCode), 'zh-CN')),
)

function buildCategoryTree(categories) {
  const nodes = categories.map((category) => ({
    ...category,
    children: [],
    disabled: Number(category.levelNo) === 1 || Number(category.status) !== 1,
  }))
  const nodeById = new Map(nodes.map((node) => [Number(node.id), node]))
  const roots = []

  for (const node of nodes) {
    const parent = nodeById.get(Number(node.parentId))
    if (parent && Number(node.levelNo) > 1) {
      parent.children.push(node)
    } else if (Number(node.levelNo) === 1) {
      roots.push(node)
    }
  }

  const sortNodes = (items) => {
    items.sort((left, right) => String(left.categoryCode).localeCompare(String(right.categoryCode), 'zh-CN'))
    items.forEach((item) => sortNodes(item.children))
    return items
  }

  return sortNodes(roots)
}

const allCategoryTree = computed(() => buildCategoryTree(visibleCategories.value))
const activeCategoryTree = computed(() => buildCategoryTree(activeCategories.value))

const materialCategoryTree = computed(() => activeCategoryTree.value)

const materialCodePreview = computed(() => {
  if (editingId.value) return '现有物料编码已锁定'
  if (!form.categoryId) return '选择分类并填写规格详情后自动生成'
  if (previewCodeError.value) return previewCodeError.value
  if (ruleLoading.value) return '正在加载规格详情...'
  if (!ruleProfile.value) return '规格详情暂不可用'
  if (previewingCode.value) return '正在按规格生成物料编码...'
  const inputError = materialRuleInputError()
  if (inputError) return inputError
  return form.partNo ? `系统已生成：${form.partNo}` : '等待生成'
})

const materialSpecDescription = computed(() => {
  if (!ruleProfile.value) return ''
  if (editingId.value) {
    return '以下为该物料已保存的规格参数；分类、名称和物料编码创建后不可修改。'
  }
  return ruleProfile.value.officialRule
    ? '以下字段为工厂正式规格参数，用于核对物料规格并生成物料编码。'
    : '以下字段为系统通用规格参数，填写后用于生成物料编码。'
})

const categoryFormLevel = computed(() => {
  if (activeTab.value !== 'categories') return 1
  if (editingId.value) return Number(form.categoryLevel || 1)
  const parent = master.categories.find((category) => Number(category.id) === Number(form.categoryParentId))
  return parent ? Number(parent.levelNo) + 1 : 1
})

const levelText = (level) => ({ 1: '一级', 2: '二级', 3: '三级' })[level] || `${level || '—'}级`
const materialKindText = { 1: '原材料', 2: '成品', 3: '半成品' }
const materialTypeByKind = { 1: 'RAW', 2: 'FINISHED', 3: 'SEMI_FINISHED' }

const rules = {
  code: [{ required: true, message: '请输入编码', trigger: 'blur' }],
  name: [{ required: true, message: '请输入名称', trigger: 'blur' }],
  materialKind: [{ required: true, message: '请选择物料种类', trigger: 'change' }],
  categoryId: [{ required: true, message: '请选择二级或三级物料分类', trigger: 'change' }],
  unitId: [{ required: true, message: '请选择计量单位', trigger: 'change' }],
  customerId: [{ required: true, message: '请选择客户', trigger: 'change' }],
  parentMaterialId: [{ required: true, message: '请选择内部成品', trigger: 'change' }],
  customerPartNo: [{ required: true, message: '请输入客户料号', trigger: 'blur' }],
}

function defaultForm() {
  return {
    code: '',
    name: '',
    partNo: '',
    partName: '',
    materialKind: 1,
    categoryId: null,
    categoryParentId: 0,
    categoryLevel: 1,
    defaultWarehouseZone: '',
    matFlag: '',
    specText: '',
    unitId: null,
    safeStock: 0,
    supplierCode: '',
    supplierMaterialCode: '',
    isBomUse: true,
    isDanger: false,
    isValuable: false,
    parseJson: '',
    extJson: '{}',
    ruleInputs: {},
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
    baseOutputQuantity: 1,
    processSpec: '',
    specialRequirement: '',
    zoneCode: '',
    zoneType: 'GENERAL',
    storageMethod: '',
    allowedMaterials: '',
    temperatureMin: null,
    temperatureMax: null,
    humidityMin: null,
    humidityMax: null,
    controlLevel: 'NORMAL',
    dualLockFlag: false,
    isolationFlag: false,
    inventoryCycle: 'MONTHLY',
    fifoPolicy: 'FIFO',
    dailyLedgerFlag: false,
    managementRequirement: '',
    customerId: null,
    customerPartNo: '',
    customerProductName: '',
    customerSpec: '',
    remark: '',
    bomItems: [newBomItem()],
  }
}

function newBomItem() {
  return {
    materialId: null,
    itemRole: 'COMPONENT',
    substituteGroup: '',
    primaryFlag: true,
    materialSpecConstraint: '',
    processParams: '',
    quantity: 1,
    lossRate: 0,
    remark: '',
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

function flagEnabled(value, fallback = false) {
  if (value == null) return fallback
  return Number(value) === 1 || value === true
}

function unitValue(unit) {
  return unit?.id ?? unit?.unitCode ?? null
}

function rowMaterialKind(row) {
  return (
    Number(row.materialKind) ||
    (row.materialType === 'FINISHED' ? 2 : row.materialType === 'SEMI_FINISHED' ? 3 : 1)
  )
}

function materialUnitLabel(row) {
  const unit =
    master.units.find(
      (item) =>
        (item.id != null && row.unitId != null && String(item.id) === String(row.unitId)) ||
        (item.unitCode && item.unitCode === row.unitCode),
    ) || null
  if (row.unitName || unit?.unitName) {
    return `${row.unitName || unit.unitName}${row.unitCode || unit?.unitCode ? ` (${row.unitCode || unit.unitCode})` : ''}`
  }
  return row.unitCode || '—'
}

function supplierLabel(supplierCode) {
  if (!supplierCode) return '—'
  const supplier = master.suppliers.find((item) => item.supplierCode === supplierCode)
  return supplier?.supplierName || supplierCode
}

function syncRuleSupplierFromDefault() {
  if (editingId.value || !ruleProfile.value) return
  const supplier = activeSupplierOptions.value.find(
    (item) => item.supplierCode === form.supplierCode,
  )
  if (!supplier?.materialCode) return
  const hasSupplierField = (ruleProfile.value.fields || []).some(
    (field) => field.type === 'supplier' && field.key === 'supplierCode',
  )
  if (hasSupplierField) {
    form.ruleInputs.supplierCode = supplier.materialCode
  }
}

function onRuleSupplierChange(supplierMaterialCode) {
  const supplier = materialSupplierOptions.value.find(
    (item) => item.materialCode === supplierMaterialCode,
  )
  if (supplier) {
    form.supplierCode = supplier.supplierCode
  }
}

function parseRuleInputs(extJson) {
  try {
    const ext = JSON.parse(String(extJson || '{}'))
    return ext && typeof ext.material_rule_inputs === 'object' && ext.material_rule_inputs
      ? Object.fromEntries(
          Object.entries(ext.material_rule_inputs).map(([key, value]) => [
            key,
            value == null ? '' : String(value),
          ]),
        )
      : {}
  } catch {
    return {}
  }
}

async function loadMaterialCodeProfile(categoryId, existingInputs = {}) {
  resetMaterialCodePreview()
  ruleProfile.value = null
  form.ruleInputs = {}
  if (!categoryId) return
  ruleLoading.value = true
  try {
    ruleProfile.value = await api.get(
      `/erp/master/material-code-profiles?categoryId=${encodeURIComponent(categoryId)}`,
    )
    form.ruleInputs = { ...existingInputs }
    form.materialKind = Number(ruleProfile.value.materialKind || 1)
    if (!editingId.value) {
      form.partName = ruleProfile.value.categoryName || ''
      syncRuleSupplierFromDefault()
    }
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    ruleLoading.value = false
  }
}

function onMaterialCategoryChange(categoryId) {
  if (editingId.value) return
  const category = master.categories.find((item) => Number(item.id) === Number(categoryId))
  resetMaterialCodePreview(true)
  form.partName = category?.categoryName || ''
  form.matFlag = ''
  loadMaterialCodeProfile(categoryId)
}

function materialRuleInputError() {
  if (!ruleProfile.value) {
    return '请先选择物料分类，等待系统加载规格详情'
  }
  for (const field of ruleProfile.value.fields || []) {
    if (!field.required) continue
    const value = String(form.ruleInputs[field.key] ?? '').trim()
    if (!value) {
      return `请填写${field.label}`
    }
  }
  if (!ruleProfile.value.officialRule) {
    const identifier = String(form.ruleInputs.genericIdentifier || '').trim().toUpperCase()
    if (!/^[A-Z0-9]{2,16}$/.test(identifier)) {
      return '用户自填标识必须为 2-16 位大写字母或数字'
    }
  }
  return ''
}

function validateMaterialRuleInputs() {
  const inputError = materialRuleInputError()
  if (inputError) {
    ElMessage.warning(inputError)
    return false
  }
  return true
}

function resetMaterialCodePreview(clearCode = false) {
  previewCodeRequestId += 1
  window.clearTimeout(previewCodeTimer)
  previewCodeTimer = null
  previewingCode.value = false
  previewCodeError.value = ''
  if (clearCode) {
    form.partNo = ''
    form.matFlag = ''
  }
}

function scheduleMaterialCodePreview() {
  const requestId = ++previewCodeRequestId
  window.clearTimeout(previewCodeTimer)
  previewCodeTimer = null
  previewingCode.value = false
  previewCodeError.value = ''
  if (editingId.value || activeTab.value !== 'materials' || !dialogVisible.value) return
  if (ruleLoading.value || !ruleProfile.value) {
    form.partNo = ''
    return
  }
  if (materialRuleInputError()) {
    form.partNo = ''
    return
  }

  form.partNo = ''
  previewingCode.value = true
  previewCodeTimer = window.setTimeout(() => {
    previewCodeTimer = null
    requestMaterialCodePreview(requestId)
  }, 250)
}

async function requestMaterialCodePreview(requestId) {
  const categoryId = form.categoryId
  const ruleInputs = { ...form.ruleInputs }
  try {
    const result = await api.post('/erp/master/material-code-preview', {
      categoryId,
      ruleInputs,
    })
    if (
      requestId !== previewCodeRequestId ||
      editingId.value ||
      String(form.categoryId) !== String(categoryId)
    ) {
      return
    }
    form.partNo = result.materialCode || ''
    form.partName = result.materialName || form.partName
    form.matFlag = result.matFlag || ''
    form.materialKind = Number(result.materialKind || form.materialKind)
  } catch (error) {
    if (requestId !== previewCodeRequestId) return
    form.partNo = ''
    previewCodeError.value = error.message
  } finally {
    if (requestId === previewCodeRequestId) {
      previewingCode.value = false
    }
  }
}

function ruleFieldOptions(field) {
  const options = field.options || []
  if (!field.dependsOn) return options
  const parentValue = String(form.ruleInputs[field.dependsOn] || '')
  return options.filter((option) => !option.parentValue || option.parentValue === parentValue)
}

function onRuleFieldChange(field) {
  if (!ruleProfile.value) return
  for (const dependent of ruleProfile.value.fields || []) {
    if (dependent.dependsOn !== field.key) continue
    const current = String(form.ruleInputs[dependent.key] || '')
    if (!ruleFieldOptions(dependent).some((option) => option.value === current)) {
      form.ruleInputs[dependent.key] = ''
    }
  }
}

watch(() => form.ruleInputs, scheduleMaterialCodePreview, { deep: true })
watch(() => form.supplierCode, syncRuleSupplierFromDefault)
onBeforeUnmount(() => resetMaterialCodePreview())

function validateMaterialExtJson() {
  const raw = String(form.extJson || '').trim()
  if (!raw) return true
  try {
    const parsed = JSON.parse(raw)
    if (!parsed || Array.isArray(parsed) || typeof parsed !== 'object') {
      ElMessage.warning('扩展 JSON 必须是合法对象，例如 {"key":"value"}')
      return false
    }
    return true
  } catch {
    ElMessage.warning('扩展 JSON 格式不正确')
    return false
  }
}

function openCreate() {
  editingId.value = null
  resetMaterialCodePreview(true)
  ruleProfile.value = null
  Object.assign(form, defaultForm())
  dialogVisible.value = true
}

async function openEdit(row) {
  editingId.value = row.id
  resetMaterialCodePreview()
  const existingRuleInputs = parseRuleInputs(row.extJson)
  const rowUnit =
    master.units.find(
      (unit) =>
        (unit.id != null && row.unitId != null && String(unit.id) === String(row.unitId)) ||
        (unit.unitCode && unit.unitCode === row.unitCode),
    ) || null
  const rowMaterialKind =
    Number(row.materialKind) ||
    (row.materialType === 'FINISHED' ? 2 : row.materialType === 'SEMI_FINISHED' ? 3 : 1)
  Object.assign(form, defaultForm(), {
    code:
      row.code ||
      row.materialCode ||
      row.categoryCode ||
      row.supplierCode ||
      row.customerCode ||
      row.warehouseCode ||
      row.bomCode ||
      '',
    name:
      row.name ||
      row.materialName ||
      row.categoryName ||
      row.supplierName ||
      row.customerName ||
      row.warehouseName ||
      '',
    partNo: row.partNo || row.materialCode || row.code || '',
    partName: row.partName || row.materialName || row.name || '',
    materialKind: rowMaterialKind,
    categoryId: row.categoryId || null,
    categoryParentId: row.parentId || 0,
    categoryLevel: row.levelNo || 1,
    defaultWarehouseZone: row.defaultWarehouseZone || '',
    matFlag: row.matFlag || '',
    specText: row.specText || row.specification || '',
    unitId: rowUnit ? unitValue(rowUnit) : row.unitId || row.unitCode || null,
    safeStock: Number(row.safeStock ?? row.safetyStock ?? 0),
    supplierCode: row.supplierCode || '',
    supplierMaterialCode: row.materialCode || '',
    isBomUse: flagEnabled(row.isBomUse, row.materialType !== 'AUXILIARY'),
    isDanger: flagEnabled(row.isDanger),
    isValuable: flagEnabled(row.isValuable),
    parseJson: row.parseJson || '',
    extJson: row.extJson || '{}',
    ruleInputs: existingRuleInputs,
    contactName: row.contactName || row.contact || '',
    phone: row.mobile || row.phone || '',
    address: row.address || '',
    location: row.address || row.location || row.locationCode || '',
    enabled:
      typeof row.status === 'string'
        ? row.status === 'ACTIVE'
        : row.status == null
          ? isEnabled(row)
          : row.status === 1,
    parentMaterialId: row.materialId || null,
    bomCode: row.bomCode || '',
    productId: row.productId || null,
    versionNo: row.versionNo || 'V1.0',
    effectiveDate: row.effectiveDate || new Date().toISOString().slice(0, 10),
    baseOutputQuantity: Number(row.baseOutputQuantity || 1),
    processSpec: row.processSpec || '',
    specialRequirement: row.specialRequirement || '',
    zoneCode: row.zoneCode || '',
    zoneType: row.zoneType || 'GENERAL',
    storageMethod: row.storageMethod || '',
    allowedMaterials: row.allowedMaterials || '',
    temperatureMin: row.temperatureMin == null ? null : Number(row.temperatureMin),
    temperatureMax: row.temperatureMax == null ? null : Number(row.temperatureMax),
    humidityMin: row.humidityMin == null ? null : Number(row.humidityMin),
    humidityMax: row.humidityMax == null ? null : Number(row.humidityMax),
    controlLevel: row.controlLevel || 'NORMAL',
    dualLockFlag: Number(row.dualLockFlag) === 1 || row.dualLockFlag === true,
    isolationFlag: Number(row.isolationFlag) === 1 || row.isolationFlag === true,
    inventoryCycle: row.inventoryCycle || 'MONTHLY',
    fifoPolicy: row.fifoPolicy || 'FIFO',
    dailyLedgerFlag: Number(row.dailyLedgerFlag) === 1 || row.dailyLedgerFlag === true,
    managementRequirement: row.managementRequirement || '',
    customerId: row.customerId || null,
    customerPartNo: row.customerPartNo || '',
    customerProductName: row.customerProductName || '',
    customerSpec: row.customerSpec || '',
    remark: row.remark || '',
    bomItems: [newBomItem()],
  })
  if (activeTab.value === 'boms') {
    try {
      const detail = await api.get(`/erp/master/boms/${row.id}`)
      form.bomItems = (detail.items || []).map((item) => ({
        materialId: item.materialId,
        itemRole: item.itemRole || 'COMPONENT',
        substituteGroup: item.substituteGroup || '',
        primaryFlag: item.primaryFlag !== false,
        materialSpecConstraint: item.materialSpecConstraint || '',
        processParams: item.processParams || '',
        quantity: Number(item.quantity || 1),
        lossRate: Number(item.lossRate || 0),
        sortNo: item.sortNo || 0,
        remark: item.remark || '',
      }))
    } catch (error) {
      ElMessage.error(error.message)
      return
    }
  }
  if (activeTab.value === 'materials') {
    await loadMaterialCodeProfile(form.categoryId, existingRuleInputs)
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
      status: form.enabled ? 'ACTIVE' : 'DISABLED',
      effectiveDate: form.effectiveDate,
      baseOutputQuantity: form.baseOutputQuantity,
      processSpec: form.processSpec,
      specialRequirement: form.specialRequirement,
      remark: form.remark,
      items: form.bomItems.map((item, index) => ({
        materialId: item.materialId,
        itemRole: item.itemRole || 'COMPONENT',
        substituteGroup: item.substituteGroup || null,
        primaryFlag: item.primaryFlag !== false,
        materialSpecConstraint: item.materialSpecConstraint || null,
        processParams: item.processParams || null,
        quantity: item.quantity,
        lossRate: item.lossRate || 0,
        sortNo: index,
        remark: item.remark || null,
      })),
    }
  } else {
    try {
      await formRef.value.validate()
    } catch {
      return
    }
    if (
      activeTab.value === 'materials' &&
      (!validateMaterialRuleInputs() || !validateMaterialExtJson())
    ) {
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
    const materialKind = Number(form.materialKind)
    const selectedUnit = master.units.find(
      (unit) => String(unitValue(unit)) === String(form.unitId),
    )
    const unitCode = selectedUnit?.unitCode || (typeof form.unitId === 'string' ? form.unitId : null)
    const category = master.categories.find(
      (item) => Number(item.id) === Number(form.categoryId),
    )
    const partNo = String(form.partNo || '').trim().toUpperCase()
    const partName = String(form.partName || '').trim()
    const specText = form.specText.trim() || null
    const safeStock = Number(form.safeStock || 0)
    const ruleInputs = Object.fromEntries(
      Object.entries(form.ruleInputs || {}).map(([key, value]) => [
        key,
        value == null ? '' : String(value).trim(),
      ]),
    )
    return {
      partNo,
      partName,
      materialCode: partNo,
      materialName: partName,
      matFlag: form.matFlag.trim().toUpperCase() || null,
      materialKind,
      materialType: materialTypeByKind[materialKind] || 'RAW',
      categoryId: form.categoryId,
      catCode: category?.catCode || null,
      subId: category?.subId || null,
      thirdCode: category?.thirdCode || null,
      specText,
      specification: specText,
      unitId: selectedUnit?.id ?? null,
      unitCode,
      safeStock,
      safetyStock: safeStock,
      parseJson: form.parseJson || null,
      extJson: form.extJson.trim() || null,
      ruleInputs,
      supplierCode: form.supplierCode || null,
      isBomUse: form.isBomUse ? 1 : 0,
      isDanger: form.isDanger ? 1 : 0,
      isValuable: form.isValuable ? 1 : 0,
      isValid: status,
      status,
      remark: form.remark.trim() || null,
    }
  }
  if (type === 'categories') {
    return {
      parentId: form.categoryParentId || 0,
      categoryCode: form.code.trim(),
      categoryName: form.name.trim(),
      defaultWarehouseZone: form.defaultWarehouseZone.trim() || null,
      matFlag: form.matFlag.trim() || null,
      status,
      remark: form.remark.trim() || null,
    }
  }
  if (type === 'suppliers') {
    return {
      supplierCode: form.code.trim(),
      supplierName: form.name.trim(),
      materialCode: form.supplierMaterialCode.trim().toUpperCase() || null,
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
  if (type === 'customerMaterials') {
    return {
      customerId: form.customerId,
      materialId: form.parentMaterialId,
      customerPartNo: form.customerPartNo.trim(),
      customerProductName: form.customerProductName,
      customerSpec: form.customerSpec,
      status,
      remark: form.remark,
    }
  }
  return {
    warehouseCode: form.code.trim(),
    warehouseName: form.name.trim(),
    managerName: '',
    address: form.location,
    zoneCode: form.zoneCode.trim(),
    zoneType: form.zoneType,
    storageMethod: form.storageMethod.trim(),
    allowedMaterials: form.allowedMaterials.trim(),
    temperatureMin: form.temperatureMin,
    temperatureMax: form.temperatureMax,
    humidityMin: form.humidityMin,
    humidityMax: form.humidityMax,
    controlLevel: form.controlLevel,
    dualLockFlag: form.dualLockFlag,
    isolationFlag: form.isolationFlag,
    inventoryCycle: form.inventoryCycle,
    fifoPolicy: form.fifoPolicy,
    dailyLedgerFlag: form.dailyLedgerFlag,
    managementRequirement: form.managementRequirement.trim(),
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
        <small>{{ master.customerMaterials.length }} 条客户料号映射</small>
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
        <el-tab-pane label="物料分类" name="categories" />
        <el-tab-pane label="供应商" name="suppliers" />
        <el-tab-pane label="客户" name="customers" />
        <el-tab-pane label="客户料号映射" name="customerMaterials" />
        <el-tab-pane label="仓库库位" name="warehouses" />
        <el-tab-pane label="电容器配方 BOM" name="boms" />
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
          <el-table-column label="物料编码" min-width="145">
            <template #default="{ row }">
              <code class="code-chip">{{ row.partNo || row.materialCode || row.code }}</code>
            </template>
          </el-table-column>
          <el-table-column label="物料名称" min-width="150" show-overflow-tooltip>
            <template #default="{ row }">{{ row.partName || row.materialName || row.name }}</template>
          </el-table-column>
          <el-table-column label="三级分类" min-width="220" show-overflow-tooltip>
            <template #default="{ row }">
              {{ row.categoryPath || row.categoryName || '—' }}
            </template>
          </el-table-column>
          <el-table-column label="物料标识" width="90" align="center">
            <template #default="{ row }">
              {{ row.matFlag || String(row.partNo || row.materialCode || '').slice(0, 1) || '—' }}
            </template>
          </el-table-column>
          <el-table-column label="物料种类" width="95">
            <template #default="{ row }">
              {{ materialKindText[rowMaterialKind(row)] || '—' }}
            </template>
          </el-table-column>
          <el-table-column label="简要规格" min-width="170" show-overflow-tooltip>
            <template #default="{ row }">{{ row.specText || row.specification || '—' }}</template>
          </el-table-column>
          <el-table-column label="单位" width="105">
            <template #default="{ row }">{{ materialUnitLabel(row) }}</template>
          </el-table-column>
          <el-table-column label="安全库存" width="100" align="right">
            <template #default="{ row }">{{ row.safeStock ?? row.safetyStock ?? 0 }}</template>
          </el-table-column>
          <el-table-column label="默认供应商" min-width="150" show-overflow-tooltip>
            <template #default="{ row }">{{ supplierLabel(row.supplierCode) }}</template>
          </el-table-column>
          <el-table-column label="可用于 BOM" width="110" align="center">
            <template #default="{ row }">
              <el-tag
                :type="flagEnabled(row.isBomUse, row.materialType !== 'AUXILIARY') ? 'success' : 'info'"
                size="small"
              >
                {{ flagEnabled(row.isBomUse, row.materialType !== 'AUXILIARY') ? '是' : '否' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="危险品" width="85" align="center">
            <template #default="{ row }">
              <el-tag :type="flagEnabled(row.isDanger) ? 'danger' : 'info'" size="small">
                {{ flagEnabled(row.isDanger) ? '是' : '否' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="贵重物料" width="95" align="center">
            <template #default="{ row }">
              <el-tag :type="flagEnabled(row.isValuable) ? 'warning' : 'info'" size="small">
                {{ flagEnabled(row.isValuable) ? '是' : '否' }}
              </el-tag>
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

        <el-table
          v-else-if="activeTab === 'categories'"
          :data="allCategoryTree"
          row-key="id"
          :tree-props="{ children: 'children' }"
          default-expand-all
        >
          <el-table-column label="分类名称" min-width="250">
            <template #default="{ row }">
              <strong>{{ row.categoryName }}</strong>
            </template>
          </el-table-column>
          <el-table-column label="分类编码" min-width="150">
            <template #default="{ row }">
              <code class="code-chip">{{ row.categoryCode }}</code>
            </template>
          </el-table-column>
          <el-table-column label="层级" width="90">
            <template #default="{ row }">
              <el-tag :type="Number(row.levelNo) === 3 ? 'success' : 'primary'" size="small">
                {{ levelText(row.levelNo) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="完整路径" min-width="260">
            <template #default="{ row }">{{ row.categoryPath || row.categoryName }}</template>
          </el-table-column>
          <el-table-column label="默认库区" width="105" align="center">
            <template #default="{ row }">{{ row.defaultWarehouseZone || '—' }}</template>
          </el-table-column>
          <el-table-column label="物料标识" width="100" align="center">
            <template #default="{ row }">{{ row.matFlag || '—' }}</template>
          </el-table-column>
          <el-table-column label="物料引用" width="95" align="right">
            <template #default="{ row }">{{ row.materialCount || 0 }}</template>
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
          <el-table-column label="料号供货商别" width="130" align="center">
            <template #default="{ row }">
              <code class="code-chip">{{ row.materialCode || '未维护' }}</code>
            </template>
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

        <el-table v-else-if="activeTab === 'customerMaterials'" :data="master.customerMaterials">
          <el-table-column label="客户" min-width="180">
            <template #default="{ row }">
              <strong>{{ row.customerName }}</strong>
              <small class="muted" style="display: block">{{ row.customerCode }}</small>
            </template>
          </el-table-column>
          <el-table-column label="客户料号" min-width="150">
            <template #default="{ row }">
              <code class="code-chip">{{ row.customerPartNo }}</code>
            </template>
          </el-table-column>
          <el-table-column label="客户品名/规格" min-width="190">
            <template #default="{ row }">
              {{ row.customerProductName || '—' }}
              <small v-if="row.customerSpec" class="muted" style="display: block">
                {{ row.customerSpec }}
              </small>
            </template>
          </el-table-column>
          <el-table-column label="内部产品" min-width="200">
            <template #default="{ row }">
              <strong>{{ row.materialName }}</strong>
              <small class="muted" style="display: block">
                {{ row.materialCode }} · {{ row.materialSpecification || '—' }}
              </small>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="80">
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

        <el-table v-else-if="activeTab === 'warehouses'" :data="master.warehouses">
          <el-table-column label="仓库编码" min-width="130">
            <template #default="{ row }">
              <code class="code-chip">{{ row.code || row.warehouseCode }}</code>
            </template>
          </el-table-column>
          <el-table-column label="仓库名称" min-width="180">
            <template #default="{ row }">{{ row.name || row.warehouseName }}</template>
          </el-table-column>
          <el-table-column label="库区/类型" min-width="150">
            <template #default="{ row }">
              {{ row.zoneCode || '—' }} / {{ row.zoneType || 'GENERAL' }}
            </template>
          </el-table-column>
          <el-table-column label="温湿度" min-width="150">
            <template #default="{ row }">
              {{
                row.temperatureMin != null && row.temperatureMax != null
                  ? `${row.temperatureMin}~${row.temperatureMax}℃`
                  : '—'
              }}
              /
              {{
                row.humidityMin != null && row.humidityMax != null
                  ? `${row.humidityMin}~${row.humidityMax}%`
                  : '—'
              }}
            </template>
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
          <el-table-column label="基础产出" width="100" align="right">
            <template #default="{ row }">{{ row.baseOutputQuantity || 1 }}</template>
          </el-table-column>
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
    :width="dialogWidth"
    top="4vh"
    destroy-on-close
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
      <template v-if="activeTab === 'materials'">
        <div class="form-grid">
          <el-form-item label="第一步：选择物料分类" prop="categoryId">
            <el-cascader
              v-model="form.categoryId"
              :options="materialCategoryTree"
              :props="{
                value: 'id',
                label: 'categoryName',
                children: 'children',
                emitPath: false,
                checkStrictly: true,
              }"
              filterable
              clearable
              :disabled="Boolean(editingId)"
              @change="onMaterialCategoryChange"
              placeholder="请选择二级或三级分类"
              style="width: 100%"
            />
            <span class="muted" style="font-size: 12px">
              分类决定规格详情、物料名称及物料编码；创建后分类不可修改。
            </span>
          </el-form-item>
          <el-form-item label="物料种类（系统判断）">
            <el-input
              :model-value="materialKindText[Number(form.materialKind)] || '选择分类后自动确定'"
              disabled
            />
          </el-form-item>
          <el-form-item label="物料编码（系统生成）">
            <el-input
              v-model="form.partNo"
              disabled
              maxlength="64"
              placeholder="填写完整规格详情后自动生成"
            />
            <span class="muted" style="font-size: 12px">
              {{ materialCodePreview }}
            </span>
          </el-form-item>
          <el-form-item label="物料名称（取自分类）">
            <el-input
              v-model="form.partName"
              disabled
              maxlength="100"
              placeholder="选择分类后自动带入分类名称"
            />
          </el-form-item>
          <el-form-item label="简要规格">
            <el-input v-model="form.specText" maxlength="120" placeholder="例如 450V 25×50" />
          </el-form-item>
          <el-form-item label="计量单位" prop="unitId">
            <el-select v-model="form.unitId" filterable style="width: 100%">
              <el-option
                v-for="unit in master.units"
                :key="unitValue(unit)"
                :label="`${unit.unitName} (${unit.unitCode})`"
                :value="unitValue(unit)"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="安全库存">
            <el-input-number
              v-model="form.safeStock"
              :min="0"
              :precision="4"
              style="width: 100%"
            />
          </el-form-item>
          <el-form-item label="默认供应商">
            <el-select v-model="form.supplierCode" filterable clearable style="width: 100%">
              <el-option
                v-for="supplier in activeSupplierOptions"
                :key="supplier.supplierCode"
                :label="supplier.supplierName"
                :value="supplier.supplierCode"
              />
            </el-select>
            <span class="muted" style="font-size: 12px">
              数据来源：供应商档案；选择后会同步对应的料号供货商别。
            </span>
          </el-form-item>
        </div>

        <el-divider content-position="left">规格详情</el-divider>
        <div v-loading="ruleLoading" class="material-rule-panel">
          <div v-if="!form.categoryId" class="material-rule-empty">
            <strong>请先选择物料分类</strong>
            <span>系统将按照所选分类加载对应的规格详情。</span>
          </div>
          <template v-else-if="ruleProfile">
            <div class="material-rule-head">
              <div>
                <div class="material-rule-title">
                  <strong>规格详情</strong>
                  <el-tag :type="ruleProfile.officialRule ? 'primary' : 'warning'" size="small">
                    {{ ruleProfile.categoryName }}
                  </el-tag>
                </div>
                <p>{{ materialSpecDescription }}</p>
              </div>
              <div class="material-rule-code">
                <span>物料编码</span>
                <code>{{ materialCodePreview }}</code>
              </div>
            </div>
            <div class="material-rule-segments">
              <el-tag
                v-for="segment in ruleProfile.segments"
                :key="segment"
                effect="plain"
                size="small"
              >
                {{ segment }}
              </el-tag>
            </div>
            <div class="form-grid material-rule-form">
              <el-form-item
                v-for="field in ruleProfile.fields"
                :key="field.key"
                :label="field.label"
                :required="field.required"
              >
                <el-select
                  v-if="field.type === 'supplier'"
                  v-model="form.ruleInputs[field.key]"
                  filterable
                  :disabled="Boolean(editingId)"
                  :placeholder="field.placeholder"
                  style="width: 100%"
                  @change="onRuleSupplierChange"
                >
                  <el-option
                    v-for="supplier in materialSupplierOptions"
                    :key="supplier.supplierCode"
                    :label="supplier.supplierName"
                    :value="supplier.materialCode"
                  />
                </el-select>
                <el-select
                  v-else-if="field.type === 'select'"
                  v-model="form.ruleInputs[field.key]"
                  filterable
                  :disabled="Boolean(editingId)"
                  :placeholder="field.placeholder"
                  style="width: 100%"
                  @change="onRuleFieldChange(field)"
                >
                  <el-option
                    v-for="option in ruleFieldOptions(field)"
                    :key="option.value"
                    :label="`${option.value} · ${option.label}`"
                    :value="option.value"
                  />
                </el-select>
                <el-input
                  v-else
                  v-model="form.ruleInputs[field.key]"
                  :type="field.type === 'number' ? 'number' : 'text'"
                  :min="field.type === 'number' ? '0.01' : undefined"
                  :step="field.type === 'number' ? 'any' : undefined"
                  :maxlength="field.maxLength"
                  :disabled="Boolean(editingId)"
                  :placeholder="field.placeholder"
                >
                  <template v-if="field.unit" #append>{{ field.unit }}</template>
                </el-input>
                <span class="muted" style="font-size: 12px">{{ field.help }}</span>
              </el-form-item>
            </div>
            <div class="material-rule-foot">
              <span>规格版本：{{ ruleProfile.ruleVersion }}</span>
              <span>依据：{{ ruleProfile.sourceDocument }}</span>
              <span v-if="editingId">分类、名称和物料编码已锁定，仅可维护其他业务属性。</span>
            </div>
          </template>
        </div>

        <div class="form-grid">
          <el-form-item label="可用于 BOM">
            <el-switch v-model="form.isBomUse" />
          </el-form-item>
          <el-form-item label="危险品">
            <el-switch v-model="form.isDanger" />
          </el-form-item>
          <el-form-item label="贵重物料">
            <el-switch v-model="form.isValuable" />
          </el-form-item>
        </div>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="500" />
        </el-form-item>

        <el-divider content-position="left">扩展信息</el-divider>
        <el-form-item v-if="editingId" label="解析快照（只读）">
          <el-input
            v-model="form.parseJson"
            type="textarea"
            :rows="4"
            disabled
            placeholder="保存后由系统按物料编码生成"
          />
        </el-form-item>
        <el-form-item label="扩展 JSON">
          <el-input
            v-model="form.extJson"
            type="textarea"
            :rows="5"
            placeholder='例如 {"customer_spec":"定制要求"}'
          />
          <span class="muted" style="font-size: 12px">
            必须是 JSON 对象；系统字段会在保存时自动维护，其余键值会原样保留。
          </span>
        </el-form-item>
      </template>

      <template v-else-if="activeTab === 'categories'">
        <div class="form-grid">
          <el-form-item label="上级分类">
            <el-select
              v-model="form.categoryParentId"
              :disabled="Boolean(editingId)"
              filterable
              style="width: 100%"
            >
              <el-option label="根节点（创建一级分类）" :value="0" />
              <el-option
                v-for="category in categoryParentOptions"
                :key="category.id"
                :label="`${category.categoryPath || category.categoryName}（${levelText(category.levelNo)}）`"
                :value="category.id"
              />
            </el-select>
            <span class="muted" style="font-size: 12px">
              选择根节点创建一级分类，选择一级或二级分类可继续向下建立，最多三级；编辑时不可移动父级。
            </span>
          </el-form-item>
          <el-form-item label="分类编码" prop="code">
            <el-input v-model="form.code" placeholder="例如 01-01-01" />
          </el-form-item>
          <el-form-item label="分类名称" prop="name">
            <el-input v-model="form.name" placeholder="例如 高压阳极箔" />
          </el-form-item>
          <el-form-item v-if="editingId" label="当前层级">
            <el-input :model-value="levelText(form.categoryLevel)" disabled />
          </el-form-item>
          <el-form-item v-if="categoryFormLevel === 1" label="默认库区">
            <el-input v-model="form.defaultWarehouseZone" maxlength="10" placeholder="例如 A" />
          </el-form-item>
          <el-form-item v-if="categoryFormLevel === 2" label="物料标识">
            <el-input v-model="form.matFlag" maxlength="1" placeholder="例如 1" />
          </el-form-item>
          <el-form-item label="备注">
            <el-input v-model="form.remark" maxlength="200" />
          </el-form-item>
        </div>
        <div class="category-hint">
          <strong>三级分类规则</strong>
          <span>
            一级用于确定物料大类，二级用于区分中类，三级为可选细分。物料至少绑定二级分类；分类下存在子级或物料引用时不能删除，可将状态改为停用。
          </span>
        </div>
      </template>

      <template v-else-if="activeTab === 'suppliers' || activeTab === 'customers'">
        <div class="form-grid">
          <el-form-item
            :label="activeTab === 'suppliers' ? '供应商编码' : '客户编码'"
            prop="code"
          >
            <el-input v-model="form.code" />
          </el-form-item>
          <el-form-item
            :label="activeTab === 'suppliers' ? '供应商名称' : '客户名称'"
            prop="name"
          >
            <el-input v-model="form.name" />
          </el-form-item>
          <el-form-item v-if="activeTab === 'suppliers'" label="料号供货商别">
            <el-input
              v-model="form.supplierMaterialCode"
              maxlength="2"
              placeholder="例如 HX"
            />
            <span class="muted" style="font-size: 12px">
              用于材料料号中的 2 位供货商别；同一短码只能关联一个供应商。
            </span>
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

      <template v-else-if="activeTab === 'customerMaterials'">
        <div class="form-grid">
          <el-form-item label="客户" prop="customerId">
            <el-select v-model="form.customerId" filterable style="width: 100%">
              <el-option
                v-for="customer in customerOptions"
                :key="customer.id"
                :label="`${customer.customerCode} · ${customer.customerName}`"
                :value="customer.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="内部成品" prop="parentMaterialId">
            <el-select v-model="form.parentMaterialId" filterable style="width: 100%">
              <el-option
                v-for="material in productOptions"
                :key="material.id"
                :label="`${material.materialCode} · ${material.materialName}`"
                :value="material.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="客户料号" prop="customerPartNo">
            <el-input v-model="form.customerPartNo" placeholder="客户系统中的产品编码" />
          </el-form-item>
          <el-form-item label="客户产品名称">
            <el-input v-model="form.customerProductName" />
          </el-form-item>
        </div>
        <el-form-item label="客户规格">
          <el-input v-model="form.customerSpec" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item label="映射备注">
          <el-input v-model="form.remark" />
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
          <el-form-item label="库区代码">
            <el-input v-model="form.zoneCode" maxlength="16" placeholder="例如 A" />
          </el-form-item>
          <el-form-item label="仓库类型">
            <el-select v-model="form.zoneType" style="width: 100%">
              <el-option label="通用仓" value="GENERAL" />
              <el-option label="原材料仓" value="RAW_MATERIAL" />
              <el-option label="危化品仓" value="HAZARDOUS" />
              <el-option label="在制品仓" value="WIP" />
              <el-option label="成品仓" value="FINISHED_GOODS" />
              <el-option label="隔离仓" value="QUARANTINE" />
              <el-option label="备件仓" value="SPARE_PARTS" />
            </el-select>
          </el-form-item>
          <el-form-item label="管控等级">
            <el-select v-model="form.controlLevel" style="width: 100%">
              <el-option label="普通" value="NORMAL" />
              <el-option label="受控" value="CONTROLLED" />
              <el-option label="严格" value="STRICT" />
            </el-select>
          </el-form-item>
          <el-form-item label="出库规则">
            <el-select v-model="form.fifoPolicy" style="width: 100%">
              <el-option label="先进先出 FIFO" value="FIFO" />
              <el-option label="先到期先出 FEFO" value="FEFO" />
            </el-select>
          </el-form-item>
          <el-form-item label="温度下限（℃）">
            <el-input-number v-model="form.temperatureMin" :precision="2" style="width: 100%" />
          </el-form-item>
          <el-form-item label="温度上限（℃）">
            <el-input-number v-model="form.temperatureMax" :precision="2" style="width: 100%" />
          </el-form-item>
          <el-form-item label="湿度下限（%）">
            <el-input-number v-model="form.humidityMin" :min="0" :max="100" :precision="2" style="width: 100%" />
          </el-form-item>
          <el-form-item label="湿度上限（%）">
            <el-input-number v-model="form.humidityMax" :min="0" :max="100" :precision="2" style="width: 100%" />
          </el-form-item>
          <el-form-item label="盘点周期">
            <el-select v-model="form.inventoryCycle" style="width: 100%">
              <el-option label="每日" value="DAILY" />
              <el-option label="每周" value="WEEKLY" />
              <el-option label="每月" value="MONTHLY" />
              <el-option label="每季度" value="QUARTERLY" />
            </el-select>
          </el-form-item>
        </div>
        <el-form-item label="地址或库位说明">
          <el-input v-model="form.location" />
        </el-form-item>
        <div class="form-grid">
          <el-form-item label="存储方式">
            <el-input v-model="form.storageMethod" placeholder="例如：防潮货架、防泄漏托盘" />
          </el-form-item>
          <el-form-item label="允许存放物料">
            <el-input v-model="form.allowedMaterials" placeholder="例如：阳极箔、阴极箔、电解纸" />
          </el-form-item>
        </div>
        <div class="form-grid">
          <el-form-item label="双人双锁">
            <el-switch v-model="form.dualLockFlag" />
          </el-form-item>
          <el-form-item label="隔离区域">
            <el-switch v-model="form.isolationFlag" />
          </el-form-item>
          <el-form-item label="每日台账">
            <el-switch v-model="form.dailyLedgerFlag" />
          </el-form-item>
        </div>
        <el-form-item label="管理要求">
          <el-input
            v-model="form.managementRequirement"
            type="textarea"
            :rows="2"
            placeholder="例如：危化品限量领用、酸碱分区、每日核对台账"
          />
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
                v-for="material in productOptions"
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
          <el-form-item label="基础产出量">
            <el-input-number
              v-model="form.baseOutputQuantity"
              :min="0.0001"
              :precision="4"
              style="width: 100%"
            />
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="form.enabled" style="width: 100%">
              <el-option label="启用" :value="true" />
              <el-option label="停用" :value="false" />
            </el-select>
          </el-form-item>
        </div>
        <el-form-item label="工艺规格">
          <el-input
            v-model="form.processSpec"
            type="textarea"
            :rows="2"
            placeholder="如老练电压、容量上下限、工艺控制要求"
          />
        </el-form-item>
        <el-form-item label="特殊要求">
          <el-input
            v-model="form.specialRequirement"
            type="textarea"
            :rows="2"
            placeholder="如客户特殊性能、包装或质量要求"
          />
        </el-form-item>
        <BomRecipeEditor
          v-model="form.bomItems"
          :materials="materialOptions"
        />
      </template>

      <el-form-item v-if="activeTab !== 'boms'" label="状态">
        <el-switch v-model="form.enabled" active-text="启用" inactive-text="停用" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="dialogVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">保存资料</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.category-hint {
  display: grid;
  gap: 4px;
  padding: 12px 14px;
  border: 1px solid var(--el-border-color-light);
  border-radius: 8px;
  background: var(--el-fill-color-lighter);
  color: var(--el-text-color-secondary);
  font-size: 13px;
  line-height: 1.6;
}

.category-hint strong {
  color: var(--el-text-color-primary);
}
</style>
