<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'
import { can } from '../auth'
import { buildTree } from '../utils/tree'

const loading = ref(false)
const saving = ref(false)
const rows = ref([])
const dialogVisible = ref(false)
const editingId = ref(null)
const formRef = ref()
const form = reactive(defaultForm())

const treeData = computed(() => buildTree(rows.value))
const typeMap = {
  CATALOG: '目录',
  MENU: '菜单',
  ACTION: '操作',
  API: '接口',
  FIELD: '字段',
}

const rules = {
  permissionCode: [{ required: true, message: '请输入权限编码', trigger: 'blur' }],
  permissionName: [{ required: true, message: '请输入权限名称', trigger: 'blur' }],
  permissionType: [{ required: true, message: '请选择权限类型', trigger: 'change' }],
}

function defaultForm() {
  return {
    parentId: 0,
    permissionCode: '',
    permissionName: '',
    permissionType: 'ACTION',
    routePath: '',
    componentPath: '',
    icon: '',
    httpMethod: '',
    apiPattern: '',
    sortNo: 0,
    visible: 1,
    status: 1,
  }
}

async function load() {
  loading.value = true
  try {
    rows.value = await api.get('/permissions')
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
  Object.assign(form, defaultForm(), {
    parentId: row.parentId,
    permissionCode: row.permissionCode,
    permissionName: row.permissionName,
    permissionType: row.permissionType,
    routePath: row.routePath || '',
    componentPath: row.componentPath || '',
    icon: row.icon || '',
    httpMethod: row.httpMethod || '',
    apiPattern: row.apiPattern || '',
    sortNo: row.sortNo,
    visible: row.visible,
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
      await api.put(`/permissions/${editingId.value}`, form)
    } else {
      await api.post('/permissions', form)
    }
    ElMessage.success(editingId.value ? '权限资源已更新' : '权限资源已创建')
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
    await ElMessageBox.confirm(
      `确定删除权限“${row.permissionName}”吗？关联角色将同步失去该权限。`,
      '删除权限',
      { type: 'warning' },
    )
    await api.delete(`/permissions/${row.id}`)
    ElMessage.success('权限资源已删除')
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
        <p class="page-kicker">PERMISSION CATALOG</p>
        <h3>按业务模块组织权限资源</h3>
        <p class="muted">每个一级节点对应一个业务模块，下级维护菜单、操作和接口权限。</p>
      </div>
      <el-button v-if="can('permission:edit')" type="primary" @click="openCreate(0)">
        新增权限
      </el-button>
    </div>

    <el-table
      :data="treeData"
      row-key="id"
      default-expand-all
      :tree-props="{ children: 'children' }"
    >
      <el-table-column prop="permissionName" label="权限名称" min-width="210" />
      <el-table-column prop="permissionCode" label="权限编码" min-width="210">
        <template #default="{ row }">
          <code class="code-chip">{{ row.permissionCode }}</code>
        </template>
      </el-table-column>
      <el-table-column label="类型" width="90">
        <template #default="{ row }">
          <el-tag effect="plain">{{ typeMap[row.permissionType] }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="routePath" label="路由" min-width="120" />
      <el-table-column prop="apiPattern" label="接口" min-width="160" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">
            {{ row.status === 1 ? '启用' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column v-if="can('permission:edit')" label="操作" width="210" fixed="right">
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
    :title="editingId ? '编辑权限资源' : '新增权限资源'"
    width="680px"
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
      <div class="form-grid">
        <el-form-item label="上级资源">
          <el-tree-select
            v-model="form.parentId"
            :data="[{ id: 0, permissionName: '根资源', children: treeData }]"
            node-key="id"
            :props="{ label: 'permissionName', children: 'children' }"
            check-strictly
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="权限类型" prop="permissionType">
          <el-select v-model="form.permissionType" style="width: 100%">
            <el-option v-for="(label, value) in typeMap" :key="value" :label="label" :value="value" />
          </el-select>
        </el-form-item>
        <el-form-item label="权限名称" prop="permissionName">
          <el-input v-model="form.permissionName" />
        </el-form-item>
        <el-form-item label="权限编码" prop="permissionCode">
          <el-input v-model="form.permissionCode" placeholder="例如 employee:salary:view" />
        </el-form-item>
        <el-form-item label="前端路由">
          <el-input v-model="form.routePath" placeholder="/employees" />
        </el-form-item>
        <el-form-item label="Vue 组件路径">
          <el-input v-model="form.componentPath" />
        </el-form-item>
        <el-form-item label="HTTP 方法">
          <el-select v-model="form.httpMethod" clearable style="width: 100%">
            <el-option label="GET" value="GET" />
            <el-option label="POST" value="POST" />
            <el-option label="PUT" value="PUT" />
            <el-option label="DELETE" value="DELETE" />
          </el-select>
        </el-form-item>
        <el-form-item label="接口模式">
          <el-input v-model="form.apiPattern" placeholder="/api/employees/**" />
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
