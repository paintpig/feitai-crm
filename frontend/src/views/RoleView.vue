<script setup>
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'
import { can, loadCurrentUser } from '../auth'
import { buildTree } from '../utils/tree'

const loading = ref(false)
const saving = ref(false)
const roleRows = ref([])
const permissions = ref([])
const selectedRole = ref(null)
const permissionTreeRef = ref()
const dialogVisible = ref(false)
const editingId = ref(null)
const formRef = ref()
const form = reactive(defaultForm())

const superAdminProtected = computed(() => selectedRole.value?.roleCode === 'SUPER_ADMIN')
const permissionTree = computed(() => {
  const markDisabled = (nodes) =>
    nodes.map((node) => ({
      ...node,
      disabled: superAdminProtected.value,
      children: node.children?.length ? markDisabled(node.children) : undefined,
    }))
  return markDisabled(buildTree(permissions.value))
})
const permissionCount = computed(() => permissions.value.length)

const rules = {
  roleCode: [{ required: true, message: '请输入角色编码', trigger: 'blur' }],
  roleName: [{ required: true, message: '请输入角色名称', trigger: 'blur' }],
}

function defaultForm() {
  return {
    roleCode: '',
    roleName: '',
    builtIn: false,
    status: 1,
    remark: '',
  }
}

async function load() {
  loading.value = true
  try {
    const [roles, resources] = await Promise.all([
      api.get('/roles'),
      api.get('/permissions'),
    ])
    roleRows.value = roles
    permissions.value = resources
    if (!selectedRole.value && roles.length) {
      await selectRole(roles[0])
    } else if (selectedRole.value) {
      const refreshed = roles.find((role) => role.id === selectedRole.value.id)
      if (refreshed) await selectRole(refreshed)
    }
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

async function selectRole(role) {
  selectedRole.value = role
  try {
    const checked = await api.get(`/roles/${role.id}/permissions`)
    await nextTick()
    permissionTreeRef.value?.setCheckedKeys(checked)
  } catch (error) {
    ElMessage.error(error.message)
  }
}

function openCreate() {
  editingId.value = null
  Object.assign(form, defaultForm())
  dialogVisible.value = true
}

function openEdit(role) {
  editingId.value = role.id
  Object.assign(form, {
    roleCode: role.roleCode,
    roleName: role.roleName,
    builtIn: role.builtIn === 1,
    status: role.status,
    remark: role.remark || '',
  })
  dialogVisible.value = true
}

async function submitRole() {
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  saving.value = true
  try {
    if (editingId.value) {
      await api.put(`/roles/${editingId.value}`, form)
    } else {
      await api.post('/roles', form)
    }
    ElMessage.success(editingId.value ? '角色已更新' : '角色已创建')
    dialogVisible.value = false
    await loadCurrentUser(true)
    await load()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

async function savePermissions() {
  if (!selectedRole.value) return
  if (superAdminProtected.value) {
    ElMessage.warning('超级管理员权限由系统保护，不能修改')
    return
  }
  const checked = permissionTreeRef.value.getCheckedKeys(false)
  const halfChecked = permissionTreeRef.value.getHalfCheckedKeys()
  saving.value = true
  try {
    await api.put(`/roles/${selectedRole.value.id}/permissions`, {
      ids: [...new Set([...checked, ...halfChecked])],
    })
    ElMessage.success('角色权限已保存')
    await loadCurrentUser(true)
    await load()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

async function removeRole(role) {
  try {
    await ElMessageBox.confirm(`确定删除角色“${role.roleName}”吗？`, '删除角色', {
      type: 'warning',
    })
    await api.delete(`/roles/${role.id}`)
    if (selectedRole.value?.id === role.id) selectedRole.value = null
    ElMessage.success('角色已删除')
    await loadCurrentUser(true)
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message)
  }
}

function permissionTag(type) {
  return {
    CATALOG: '目录',
    MENU: '菜单',
    ACTION: '操作',
    API: '接口',
    FIELD: '字段',
  }[type] || type
}

onMounted(load)
</script>

<template>
  <div v-loading="loading" class="split-page">
    <section class="panel page-panel role-list-panel">
      <div class="panel-title">
        <div>
          <p class="page-kicker">RBAC ROLES</p>
          <h3>角色</h3>
        </div>
        <el-button v-if="can('role:edit')" type="primary" size="small" @click="openCreate">
          新增
        </el-button>
      </div>

      <button
        v-for="role in roleRows"
        :key="role.id"
        type="button"
        class="role-card"
        :class="{ selected: selectedRole?.id === role.id }"
        @click="selectRole(role)"
      >
        <span class="role-main">
          <strong>{{ role.roleName }}</strong>
          <small>{{ role.roleCode }}</small>
        </span>
        <span class="role-meta">
          <el-tag v-if="role.builtIn === 1" size="small" effect="plain">内置</el-tag>
          <span>{{ role.userCount }} 人</span>
        </span>
        <span v-if="can('role:edit')" class="role-actions" @click.stop>
          <el-button link size="small" @click="openEdit(role)">编辑</el-button>
          <el-button
            v-if="role.builtIn !== 1"
            link
            size="small"
            type="danger"
            @click="removeRole(role)"
          >
            删除
          </el-button>
        </span>
      </button>
    </section>

    <section class="panel page-panel permission-panel">
      <div class="panel-title">
        <div>
          <p class="page-kicker">PERMISSION MATRIX</p>
          <h3>{{ selectedRole?.roleName || '选择角色' }}</h3>
          <p class="muted">
            {{
              superAdminProtected
                ? `共 ${permissionCount} 个权限资源；超级管理员默认拥有全部权限，不能取消或停用。`
                : `共 ${permissionCount} 个权限资源，勾选后保存到角色。`
            }}
          </p>
        </div>
        <el-tag v-if="superAdminProtected" effect="plain" type="info">系统保护</el-tag>
        <el-button
          v-else-if="selectedRole && can('role:edit')"
          type="primary"
          :loading="saving"
          @click="savePermissions"
        >
          保存权限
        </el-button>
      </div>

      <el-empty v-if="!selectedRole" description="请选择一个角色" />
      <el-tree
        v-else
        ref="permissionTreeRef"
        :data="permissionTree"
        node-key="id"
        show-checkbox
        default-expand-all
        :props="{ label: 'permissionName', children: 'children', disabled: 'disabled' }"
        class="permission-tree"
      >
        <template #default="{ data }">
          <span class="tree-node">
            <span>{{ data.permissionName }}</span>
            <el-tag size="small" effect="plain">{{ permissionTag(data.permissionType) }}</el-tag>
            <code>{{ data.permissionCode }}</code>
          </span>
        </template>
      </el-tree>
    </section>
  </div>

  <el-dialog v-model="dialogVisible" :title="editingId ? '编辑角色' : '新增角色'" width="520px">
    <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
      <div class="form-grid">
        <el-form-item label="角色编码" prop="roleCode">
          <el-input v-model="form.roleCode" :disabled="form.builtIn" />
        </el-form-item>
        <el-form-item label="角色名称" prop="roleName">
          <el-input v-model="form.roleName" />
        </el-form-item>
      </div>
      <el-form-item label="说明">
        <el-input v-model="form.remark" type="textarea" :rows="3" />
      </el-form-item>
      <el-form-item label="状态">
        <el-radio-group
          v-model="form.status"
          :disabled="Boolean(editingId) && form.roleCode === 'SUPER_ADMIN'"
        >
          <el-radio :label="1">启用</el-radio>
          <el-radio :label="0">停用</el-radio>
        </el-radio-group>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="dialogVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submitRole">保存</el-button>
    </template>
  </el-dialog>
</template>
