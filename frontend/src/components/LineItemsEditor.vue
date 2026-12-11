<script setup>
const props = defineProps({
  modelValue: { type: Array, default: () => [] },
  materials: { type: Array, default: () => [] },
  showPrice: { type: Boolean, default: false },
  showBatch: { type: Boolean, default: false },
  showRemark: { type: Boolean, default: false },
  quantityLabel: { type: String, default: '数量' },
})

const emit = defineEmits(['update:modelValue'])

function update(index, key, value) {
  const next = props.modelValue.map((item) => ({ ...item }))
  next[index][key] = value
  emit('update:modelValue', next)
}

function add() {
  emit('update:modelValue', [
    ...props.modelValue,
    { materialId: null, quantity: 1, unitPrice: 0, batchNo: '', remark: '' },
  ])
}

function remove(index) {
  emit(
    'update:modelValue',
    props.modelValue.filter((_, itemIndex) => itemIndex !== index),
  )
}
</script>

<template>
  <div class="line-items">
    <div class="line-items-head">
      <span>单据明细</span>
      <el-button size="small" @click="add">添加一行</el-button>
    </div>
    <el-table :data="modelValue" size="small" empty-text="请添加物料明细">
      <el-table-column label="物料" min-width="210">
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
              :label="`${material.code || material.materialCode} · ${material.name || material.materialName}`"
              :value="material.id"
            />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column :label="quantityLabel" width="130">
        <template #default="{ row, $index }">
          <el-input-number
            :model-value="row.quantity"
            :min="0.001"
            :precision="3"
            controls-position="right"
            style="width: 100%"
            @update:model-value="update($index, 'quantity', $event)"
          />
        </template>
      </el-table-column>
      <el-table-column v-if="showPrice" label="单价" width="135">
        <template #default="{ row, $index }">
          <el-input-number
            :model-value="row.unitPrice"
            :min="0"
            :precision="2"
            controls-position="right"
            style="width: 100%"
            @update:model-value="update($index, 'unitPrice', $event)"
          />
        </template>
      </el-table-column>
      <el-table-column v-if="showBatch" label="批次号" width="150">
        <template #default="{ row, $index }">
          <el-input
            :model-value="row.batchNo"
            placeholder="可选"
            @update:model-value="update($index, 'batchNo', $event)"
          />
        </template>
      </el-table-column>
      <el-table-column v-if="showRemark" label="备注" min-width="130">
        <template #default="{ row, $index }">
          <el-input
            :model-value="row.remark"
            placeholder="可选"
            @update:model-value="update($index, 'remark', $event)"
          />
        </template>
      </el-table-column>
      <el-table-column label="" width="58" fixed="right">
        <template #default="{ $index }">
          <el-button link type="danger" @click="remove($index)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>
