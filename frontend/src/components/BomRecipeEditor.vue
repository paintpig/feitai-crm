<script setup>
const props = defineProps({
  modelValue: { type: Array, default: () => [] },
  materials: { type: Array, default: () => [] },
})

const emit = defineEmits(['update:modelValue'])

const roleOptions = [
  { value: 'ANODE_FOIL', label: '阳极箔' },
  { value: 'CATHODE_FOIL', label: '阴极箔' },
  { value: 'PAPER_1', label: '电解纸 1' },
  { value: 'PAPER_2', label: '电解纸 2' },
  { value: 'LEAD_POSITIVE', label: '正极引线' },
  { value: 'LEAD_NEGATIVE', label: '负极引线' },
  { value: 'ELECTROLYTE', label: '电解液' },
  { value: 'RUBBER', label: '胶塞' },
  { value: 'COVER', label: '盖板' },
  { value: 'CASE', label: '铝壳' },
  { value: 'SLEEVE', label: '套管' },
  { value: 'SPACER', label: '垫片' },
  { value: 'PROCESS_AUXILIARY', label: '工艺辅料' },
  { value: 'COMPONENT', label: '其他物料' },
]

function update(index, key, value) {
  const next = props.modelValue.map((item) => ({ ...item }))
  next[index][key] = value
  emit('update:modelValue', next)
}

function add() {
  emit('update:modelValue', [
    ...props.modelValue,
    {
      materialId: null,
      itemRole: 'COMPONENT',
      substituteGroup: '',
      primaryFlag: true,
      materialSpecConstraint: '',
      processParams: '',
      quantity: 1,
      lossRate: 0,
      remark: '',
    },
  ])
}

function remove(index) {
  emit(
    'update:modelValue',
    props.modelValue.filter((_, itemIndex) => itemIndex !== index),
  )
}

function materialLabel(material) {
  const code = material.materialCode || material.code || ''
  const name = material.materialName || material.name || ''
  return `${code} · ${name}`
}
</script>

<template>
  <div class="line-items bom-recipe-editor">
    <div class="line-items-head">
      <div>
        <span>电容器配方明细</span>
        <small>同一替代组必须且只能指定一个主选物料</small>
      </div>
      <el-button size="small" type="primary" plain @click="add">添加配方行</el-button>
    </div>
    <el-table :data="modelValue" size="small" border empty-text="请添加电容器配方物料">
      <el-table-column label="物料角色" width="140" fixed="left">
        <template #default="{ row, $index }">
          <el-select
            :model-value="row.itemRole || 'COMPONENT'"
            filterable
            allow-create
            style="width: 100%"
            @update:model-value="update($index, 'itemRole', $event)"
          >
            <el-option
              v-for="option in roleOptions"
              :key="option.value"
              :label="option.label"
              :value="option.value"
            />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="物料" min-width="220">
        <template #default="{ row, $index }">
          <el-select
            :model-value="row.materialId"
            filterable
            placeholder="选择物料"
            style="width: 100%"
            @update:model-value="update($index, 'materialId', $event)"
          >
            <el-option
              v-for="material in materials"
              :key="material.id"
              :label="materialLabel(material)"
              :value="material.id"
            />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="基准量" width="120">
        <template #default="{ row, $index }">
          <el-input-number
            :model-value="row.quantity"
            :min="0.0001"
            :precision="4"
            controls-position="right"
            style="width: 100%"
            @update:model-value="update($index, 'quantity', $event)"
          />
        </template>
      </el-table-column>
      <el-table-column label="损耗率%" width="105">
        <template #default="{ row, $index }">
          <el-input-number
            :model-value="row.lossRate"
            :min="0"
            :precision="2"
            controls-position="right"
            style="width: 100%"
            @update:model-value="update($index, 'lossRate', $event)"
          />
        </template>
      </el-table-column>
      <el-table-column label="替代组" width="140">
        <template #default="{ row, $index }">
          <el-input
            :model-value="row.substituteGroup"
            placeholder="如 PAPER-1"
            @update:model-value="update($index, 'substituteGroup', $event)"
          />
        </template>
      </el-table-column>
      <el-table-column label="主选" width="70" align="center">
        <template #default="{ row, $index }">
          <el-checkbox
            :model-value="row.primaryFlag"
            @update:model-value="update($index, 'primaryFlag', $event)"
          />
        </template>
      </el-table-column>
      <el-table-column label="规格约束" min-width="180">
        <template #default="{ row, $index }">
          <el-input
            :model-value="row.materialSpecConstraint"
            placeholder="如 215VF 1.6"
            @update:model-value="update($index, 'materialSpecConstraint', $event)"
          />
        </template>
      </el-table-column>
      <el-table-column label="工艺参数" min-width="180">
        <template #default="{ row, $index }">
          <el-input
            :model-value="row.processParams"
            placeholder="如 老练 185/170"
            @update:model-value="update($index, 'processParams', $event)"
          />
        </template>
      </el-table-column>
      <el-table-column label="备注" min-width="140">
        <template #default="{ row, $index }">
          <el-input
            :model-value="row.remark"
            placeholder="可选"
            @update:model-value="update($index, 'remark', $event)"
          />
        </template>
      </el-table-column>
      <el-table-column label="" width="60" fixed="right">
        <template #default="{ $index }">
          <el-button link type="danger" @click="remove($index)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<style scoped>
.bom-recipe-editor .line-items-head > div {
  display: grid;
  gap: 3px;
}

.bom-recipe-editor .line-items-head small {
  color: var(--el-text-color-secondary);
  font-weight: 400;
}
</style>
