<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'
import { can } from '../auth'

const loading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const editingId = ref(null)
const rows = ref([])
const formRef = ref()
const form = reactive(defaultForm())

const rules = {
  positionCode: [{ required: true, message: '请输入岗位编码', trigger: 'blur' }],
  positionName: [{ required: true, message: '请输入岗位名称', trigger: 'blur' }],
}

function defaultForm() {
  return {
    positionCode: '',
    positionName: '',
    jobLevel: '',
    sortNo: 0,
    status: 1,
  }
}

async function load() {
  loading.value = true
  try {
    rows.value = await api.get('/positions')
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingId.value = null
  Object.assign(form, defaultForm())
  dialogVisible.value = true
}

function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, row)
  dialogVisible.value = true
}

async function submit() {
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  saving.value = true
  try {
    if (editingId.value) {
      await api.put(`/positions/${editingId.value}`, form)
    } else {
      await api.post('/positions', form)
    }
    ElMessage.success(editingId.value ? '岗位已更新' : '岗位已创建')
    dialogVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(`确定删除岗位“${row.positionName}”吗？`, '删除确认', {
      type: 'warning',
    })
    await api.delete(`/positions/${row.id}`)
    ElMessage.success('岗位已删除')
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message)
  }
}

onMounted(load)
</script>

<template>
  <section class="panel page-panel" v-loading="loading">
    <div class="panel-title">
      <div>
        <p class="page-kicker">POSITION CATALOG</p>
        <h3>岗位字典</h3>
        <p class="muted">岗位用于员工任职记录，不与角色权限直接绑定。</p>
      </div>
      <el-button v-if="can('position:edit')" type="primary" @click="openCreate">新增岗位</el-button>
    </div>

    <el-table :data="rows">
      <el-table-column prop="positionCode" label="岗位编码" width="150" />
      <el-table-column prop="positionName" label="岗位名称" min-width="180" />
      <el-table-column prop="jobLevel" label="职级" width="120" />
      <el-table-column prop="sortNo" label="排序" width="90" align="center" />
      <el-table-column label="状态" width="100" align="center">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">
            {{ row.status === 1 ? '启用' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column v-if="can('position:edit')" label="操作" width="150" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
  </section>

  <el-dialog v-model="dialogVisible" :title="editingId ? '编辑岗位' : '新增岗位'" width="520px">
    <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
      <div class="form-grid">
        <el-form-item label="岗位编码" prop="positionCode">
          <el-input v-model="form.positionCode" />
        </el-form-item>
        <el-form-item label="岗位名称" prop="positionName">
          <el-input v-model="form.positionName" />
        </el-form-item>
        <el-form-item label="职级">
          <el-input v-model="form.jobLevel" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sortNo" :min="0" style="width: 100%" />
        </el-form-item>
      </div>
      <el-form-item label="状态">
        <el-radio-group v-model="form.status">
          <el-radio :label="1">启用</el-radio>
          <el-radio :label="0">停用</el-radio>
        </el-radio-group>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="dialogVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
    </template>
  </el-dialog>
</template>
