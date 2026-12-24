<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api'
import { can, loadCurrentUser } from '../auth'
import { buildTree } from '../utils/tree'

const loading = ref(false)
const saving = ref(false)
const users = ref([])
const roles = ref([])
const organizations = ref([])
const selectedUser = ref(null)
const grants = ref([])
const grantDialogVisible = ref(false)
const editingIndex = ref(-1)
const grantFormRef = ref()
const grantForm = reactive(defaultGrant())

const orgTree = computed(() => buildTree(organizations.value))
const scopeOptions = [
  { value: 'ALL', label: '全部数据' },
  { value: 'ORG', label: '指定组织' },
  { value: 'ORG_TREE', label: '组织及下级' },
  { value: 'SELF', label: '仅本人' },
  { value: 'CUSTOM', label: '自定义组织' },
]

const rules = {
  roleId: [{ required: true, message: '请选择角色', trigger: 'change' }],
  dataScopeType: [{ required: true, message: '请选择数据范围', trigger: 'change' }],
}

function defaultGrant() {
  return {
    roleId: null,
    grantOrgId: null,
    dataScopeType: 'ORG_TREE',
    customOrgIds: [],
    effectiveFrom: '',
    effectiveTo: '',
    status: 1,
  }
}

async function loadBase() {
  loading.value = true
  try {
    const [userRows, roleRows, orgRows] = await Promise.all([
      api.get('/grants/users'),
      api.get('/roles'),
      api.get('/org-units'),
    ])
    users.value = userRows
    roles.value = roleRows
    organizations.value = orgRows
    if (!selectedUser.value && users.value.length) {
      await selectUser(users.value[0])
    }
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

async function selectUser(user) {
  selectedUser.value = user
  try {
    grants.value = await api.get(`/grants/users/${user.id}`)
  } catch (error) {
    ElMessage.error(error.message)
  }
}

function openAddGrant() {
  editingIndex.value = -1
  Object.assign(grantForm, defaultGrant())
  grantDialogVisible.value = true
}

function openEditGrant(grant, index) {
  editingIndex.value = index
  Object.assign(grantForm, defaultGrant(), {
    roleId: grant.roleId,
    grantOrgId: grant.grantOrgId,
    dataScopeType: grant.dataScopeType,
    customOrgIds: [...(grant.customOrgIds || [])],
    effectiveFrom: normalizeDate(grant.effectiveFrom),
    effectiveTo: normalizeDate(grant.effectiveTo),
    status: grant.status,
  })
  grantDialogVisible.value = true
}

async function submitGrant() {
  try {
    await grantFormRef.value.validate()
  } catch {
    return
  }
  if (['ORG', 'ORG_TREE'].includes(grantForm.dataScopeType) && !grantForm.grantOrgId) {
    ElMessage.warning('请选择授权生效组织')
    return
  }
  if (grantForm.dataScopeType === 'CUSTOM' && !grantForm.customOrgIds.length) {
    ElMessage.warning('请选择至少一个自定义组织')
    return
  }
  const role = roles.value.find((item) => item.id === grantForm.roleId)
  const org = organizations.value.find((item) => item.id === grantForm.grantOrgId)
  const entry = {
    ...grantForm,
    id: grantForm.id || `local-${Date.now()}`,
    roleCode: role?.roleCode,
    roleName: role?.roleName,
    grantOrgName: org?.orgName,
  }
  if (editingIndex.value >= 0) {
    grants.value.splice(editingIndex.value, 1, entry)
  } else {
    grants.value.push(entry)
  }
  grantDialogVisible.value = false
}

function removeGrant(index) {
  grants.value.splice(index, 1)
}

async function saveGrants() {
  if (!selectedUser.value) return
  saving.value = true
  try {
    await api.put(`/grants/users/${selectedUser.value.id}`, {
      grants: grants.value.map(({ id, roleCode, roleName, grantOrgName, ...grant }) => ({
        ...grant,
        grantOrgId: grant.grantOrgId || null,
        customOrgIds: grant.dataScopeType === 'CUSTOM' ? grant.customOrgIds : [],
      })),
    })
    ElMessage.success('人员授权已保存')
    await loadCurrentUser(true)
    await selectUser(selectedUser.value)
    await loadBase()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

function normalizeDate(value) {
  if (!value) return ''
  return String(value).replace(' ', 'T').slice(0, 19)
}

function scopeLabel(value) {
  return scopeOptions.find((item) => item.value === value)?.label || value
}

onMounted(loadBase)
</script>

<template>
  <div v-loading="loading" class="grant-layout">
    <section class="panel page-panel user-list-panel">
      <div class="panel-title">
        <div>
          <p class="page-kicker">ACCOUNT DIRECTORY</p>
          <h3>人员账号</h3>
        </div>
      </div>
      <button
        v-for="user in users"
        :key="user.id"
        type="button"
        class="user-list-item"
        :class="{ selected: selectedUser?.id === user.id }"
        @click="selectUser(user)"
      >
        <span class="avatar small">{{ user.fullName?.slice(0, 1) || 'U' }}</span>
        <span class="user-list-main">
          <strong>{{ user.fullName || user.username }}</strong>
          <small>{{ user.username }} · {{ user.orgName || '未任职' }}</small>
        </span>
        <el-tag size="small" :type="user.status === 1 ? 'success' : 'info'">
          {{ user.status === 1 ? '正常' : '停用' }}
        </el-tag>
      </button>
    </section>

    <section class="panel page-panel grant-panel">
      <div class="panel-title">
        <div>
          <p class="page-kicker">DATA SCOPE GRANTS</p>
          <h3>{{ selectedUser?.fullName || '人员授权' }}</h3>
          <p class="muted">角色决定可执行的操作，数据范围决定能看哪些组织的数据。</p>
        </div>
        <div v-if="selectedUser" class="toolbar">
          <el-button v-if="can('grant:edit')" @click="openAddGrant">添加授权</el-button>
          <el-button v-if="can('grant:edit')" type="primary" :loading="saving" @click="saveGrants">
            保存授权
          </el-button>
        </div>
      </div>

      <el-table :data="grants">
        <el-table-column prop="roleName" label="角色" min-width="150" />
        <el-table-column label="数据范围" min-width="130">
          <template #default="{ row }">
            <el-tag effect="plain">{{ scopeLabel(row.dataScopeType) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="grantOrgName" label="授权组织" min-width="140">
          <template #default="{ row }">{{ row.grantOrgName || '—' }}</template>
        </el-table-column>
        <el-table-column label="自定义组织" min-width="180">
          <template #default="{ row }">
            <span v-if="row.dataScopeType !== 'CUSTOM'" class="muted">—</span>
            <span v-else>
              {{
                row.customOrgIds
                  ?.map((id) => organizations.find((org) => org.id === id)?.orgName)
                  .filter(Boolean)
                  .join('、')
              }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="有效期" min-width="200">
          <template #default="{ row }">
            <span>{{ row.effectiveFrom ? normalizeDate(row.effectiveFrom) : '长期有效' }}</span>
            <span v-if="row.effectiveTo"> 至 {{ normalizeDate(row.effectiveTo) }}</span>
          </template>
        </el-table-column>
        <el-table-column v-if="can('grant:edit')" label="操作" width="140">
          <template #default="{ row, $index }">
            <el-button link type="primary" @click="openEditGrant(row, $index)">编辑</el-button>
            <el-button link type="danger" @click="removeGrant($index)">移除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!grants.length" description="该账号尚未分配角色和数据范围" :image-size="72" />
    </section>
  </div>

  <el-dialog v-model="grantDialogVisible" title="角色与数据范围" width="620px">
    <el-form ref="grantFormRef" :model="grantForm" :rules="rules" label-position="top">
      <div class="form-grid">
        <el-form-item label="角色" prop="roleId">
          <el-select v-model="grantForm.roleId" style="width: 100%">
            <el-option
              v-for="role in roles"
              :key="role.id"
              :label="role.roleName"
              :value="role.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="数据范围" prop="dataScopeType">
          <el-select v-model="grantForm.dataScopeType" style="width: 100%">
            <el-option
              v-for="scope in scopeOptions"
              :key="scope.value"
              :label="scope.label"
              :value="scope.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item
          v-if="['ORG', 'ORG_TREE'].includes(grantForm.dataScopeType)"
          label="授权组织"
        >
          <el-tree-select
            v-model="grantForm.grantOrgId"
            :data="orgTree"
            node-key="id"
            :props="{ label: 'orgName', children: 'children' }"
            check-strictly
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item v-if="grantForm.dataScopeType === 'CUSTOM'" label="自定义组织">
          <el-tree-select
            v-model="grantForm.customOrgIds"
            :data="orgTree"
            node-key="id"
            :props="{ label: 'orgName', children: 'children' }"
            multiple
            show-checkbox
            check-strictly
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="生效时间">
          <el-date-picker
            v-model="grantForm.effectiveFrom"
            type="datetime"
            value-format="YYYY-MM-DDTHH:mm:ss"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="失效时间">
          <el-date-picker
            v-model="grantForm.effectiveTo"
            type="datetime"
            value-format="YYYY-MM-DDTHH:mm:ss"
            style="width: 100%"
          />
        </el-form-item>
      </div>
    </el-form>
    <template #footer>
      <el-button @click="grantDialogVisible = false">取消</el-button>
      <el-button type="primary" @click="submitGrant">加入授权清单</el-button>
    </template>
  </el-dialog>
</template>
