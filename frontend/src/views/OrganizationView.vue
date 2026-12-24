<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'
import { can } from '../auth'
import { buildTree } from '../utils/tree'

const loading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const editingId = ref(null)
const rows = ref([])
const formRef = ref()

const form = reactive(defaultForm())
const treeData = computed(() => buildTree(rows.value))

const rules = {
  orgCode: [{ required: true, message: '请输入组织编码', trigger: 'blur' }],
  orgName: [{ required: true, message: '请输入组织名称', trigger: 'blur' }],
  orgType: [{ required: true, message: '请选择组织类型', trigger: 'change' }],
}

function defaultForm() {
  return {
    parentId: 0,
    orgCode: '',
    orgName: '',
    orgType: 'DEPARTMENT',
    leaderEmployeeId: null,
    sortNo: 0,
    status: 1,
  }
}

async function load() {
  loading.value = true
  try {
    rows.value = await api.get('/org-units')
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

function openCreate(parentId = 0) {
  editingId.value = null
  Object.assign(form, defaultForm(), { parentId })
  dialogVisible.value = true
}

function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, {
    parentId: row.parentId,
    orgCode: row.orgCode,
    orgName: row.orgName,
    orgType: row.orgType,
    leaderEmployeeId: row.leaderEmployeeId,
    sortNo: row.sortNo,
    status: row.status,
  })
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
      await api.put(`/org-units/${editingId.value}`, form)
    } else {
      await api.post('/org-units', form)
    }
    ElMessage.success(editingId.value ? '组织已更新' : '组织已创建')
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
    await ElMessageBox.confirm(`确定删除组织“${row.orgName}”吗？`, '删除确认', {
      type: 'warning',
    })
    await api.delete(`/org-units/${row.id}`)
    ElMessage.success('组织已删除')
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
        <p class="page-kicker">ORGANIZATION TREE</p>
        <h3>公司、部门与小组</h3>
        <p class="muted">组织路径用于部门权限和组织树数据范围计算。</p>
      </div>
      <el-button v-if="can('organization:edit')" type="primary" @click="openCreate(0)">
        新增一级组织
      </el-button>
    </div>

    <el-table :data="treeData" row-key="id" default-expand-all :tree-props="{ children: 'children' }">
      <el-table-column prop="orgName" label="组织名称" min-width="220" />
      <el-table-column prop="orgCode" label="编码" width="140" />
      <el-table-column prop="orgType" label="类型" width="130">
        <template #default="{ row }">
          <el-tag effect="plain">{{ row.orgType }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="leaderName" label="负责人" width="120" />
      <el-table-column prop="levelNo" label="层级" width="80" align="center" />
      <el-table-column label="状态" width="90" align="center">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">
            {{ row.status === 1 ? '启用' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column v-if="can('organization:edit')" label="操作" width="220" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openCreate(row.id)">新增下级</el-button>
          <el-button link @click="openEdit(row)">编辑</el-button>
          <el-button link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
  </section>

  <el-dialog
    v-model="dialogVisible"
    :title="editingId ? '编辑组织' : '新增组织'"
    width="560px"
    destroy-on-close
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
      <div class="form-grid">
        <el-form-item label="上级组织">
          <el-tree-select
            v-model="form.parentId"
            :data="[{ id: 0, orgName: '根组织', children: treeData }]"
            node-key="id"
            :props="{ label: 'orgName', children: 'children' }"
            check-strictly
            clearable
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="组织类型" prop="orgType">
          <el-select v-model="form.orgType" style="width: 100%">
            <el-option label="公司" value="COMPANY" />
            <el-option label="部门" value="DEPARTMENT" />
            <el-option label="小组" value="TEAM" />
          </el-select>
        </el-form-item>
        <el-form-item label="组织编码" prop="orgCode">
          <el-input v-model="form.orgCode" />
        </el-form-item>
        <el-form-item label="组织名称" prop="orgName">
          <el-input v-model="form.orgName" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sortNo" :min="0" style="width: 100%" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :label="1">启用</el-radio>
            <el-radio :label="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </div>
    </el-form>
    <template #footer>
      <el-button @click="dialogVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
    </template>
  </el-dialog>
</template>
