<script setup>
import { computed } from 'vue'

const props = defineProps({
  page: { type: Number, default: 1 },
  pageSize: { type: Number, default: 20 },
  total: { type: Number, default: 0 },
})

const emit = defineEmits(['change'])

const currentPage = computed({
  get: () => props.page,
  set: (value) => emit('change', { page: value, pageSize: props.pageSize }),
})

const currentPageSize = computed({
  get: () => props.pageSize,
  set: (value) => emit('change', { page: 1, pageSize: value }),
})
</script>

<template>
  <div v-if="total > 0" class="table-pagination">
    <el-pagination
      v-model:current-page="currentPage"
      v-model:page-size="currentPageSize"
      :page-sizes="[10, 20, 50, 100]"
      :total="total"
      background
      layout="total, sizes, prev, pager, next, jumper"
    />
  </div>
</template>

<style scoped>
.table-pagination {
  display: flex;
  justify-content: flex-end;
  padding-top: 16px;
}
</style>
