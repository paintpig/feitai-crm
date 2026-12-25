<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'
import { auth, can } from '../auth'
import TablePagination from '../components/TablePagination.vue'
import { pageFrom } from '../utils/erp'

const loading = ref(false)
const saving = ref(false)
const keyword = ref('')
const rows = ref([])
const page = ref(1)
const pageSize = ref(20)
const total = ref(0)
const employees = ref([])
const employeeLoading = ref(false)
const dialogVisible = ref(false)
const editingId = ref(null)
const formRef = ref()
const form = reactive(defaultForm())
const temporaryPassword = ref('')
const resetTarget = ref(null)
const resetDialogVisible = ref(false)

const availableEmployees = computed(() => employees.value.filter((employee) => !employee.hasAccount))

const rules = {
  employeeId: [{ required: true, message: '请选择员工', trigger: 'change' }],
  username: [
    { required: true, message: '请输入登录账号', trigger: 'blur' },
    {
      pattern: /^[a-zA-Z][a-zA-Z0-9_.-]{2,63}$/,
      message: '账号需以字母开头，至少 3 位',
      trigger: 'blur',
    },
  ],
  initialPassword: [
    {
      validator(_rule, value, callback) {
        if (!editingId.value && (!value || value.length < 12 || value.length > 72)) {
          callback(new Error('初始密码长度必须为 12-72 位'))
          return
        }
        callback()
      },
      trigger: 'blur',
    },
  ],
}

function defaultForm() {
  return {
    employeeId: null,
    username: '',
    initialPassword: '',
    status: 1,
  }
}

async function load() {
  loading.value = true
  try {
    const params = new URLSearchParams({
      page: String(page.value),
      pageSize: String(pageSize.value),
    })
    if (keyword.value.trim()) params.set('keyword', keyword.value.trim())
    const result = pageFrom(await api.get(`/accounts?${params}`))
    rows.value = result.items
    total.value = result.total
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

function search() {
  page.value = 1
  load()
}

function changePage(next) {
  page.value = next.page
  pageSize.value = next.pageSize
  load()
}

async function loadEmployees(candidateKeyword = '') {
  employeeLoading.value = true
  try {
    const params = new URLSearchParams()
    if (candidateKeyword.trim()) params.set('keyword', candidateKeyword.trim())
    const query = params.toString()
    employees.value = await api.get(`/accounts/employees${query ? `?${query}` : ''}`)
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    employeeLoading.value = false
  }
}

async function openCreate() {
  editingId.value = null
  Object.assign(form, defaultForm())
  await loadEmployees()
  dialogVisible.value = true
}

function openEdit(row) {
  editingId.value = row.id
  Object.assign(form, defaultForm(), {
    employeeId: row.employeeId,
    username: row.username,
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
      await api.put(`/accounts/${editingId.value}`, {
        username: form.username,
        status: form.status,
      })
      ElMessage.success('登录账号已更新')
    } else {
      await api.post('/accounts', {
        employeeId: form.employeeId,
        username: form.username,
        initialPassword: form.initialPassword,
        status: form.status,
      })
      ElMessage.success('登录账号已开通')
    }
    dialogVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

async function resetPassword(row) {
  try {
    await ElMessageBox.confirm(
      `重置“${row.username}”的密码后，原密码和当前登录状态会立即失效，是否继续？`,
      '重置密码',
      { type: 'warning' },
    )
    const result = await api.post(`/accounts/${row.id}/reset-password`, {})
    temporaryPassword.value = result.temporaryPassword
    resetTarget.value = row
    resetDialogVisible.value = true
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message)
  }
}

async function forceLogout(row) {
  try {
    await ElMessageBox.confirm(
      `确定强制“${row.username}”退出所有已登录会话吗？`,
      '强制下线',
      { type: 'warning' },
    )
    await api.post(`/accounts/${row.id}/force-logout`, {})
    ElMessage.success('已强制下线')
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message)
  }
}

async function copyTemporaryPassword() {
  try {
    await navigator.clipboard.writeText(temporaryPassword.value)
    ElMessage.success('临时密码已复制')
  } catch {
    ElMessage.warning('浏览器不允许自动复制，请手动选择复制')
  }
}

function formatTime(value) {
  return value ? String(value).replace('T', ' ').slice(0, 19) : '—'
}

onMounted(load)
</script>

<template>
  <section class="panel page-panel" v-loading="loading">
    <div class="panel-title">
      <div>
        <p class="page-kicker">ACCOUNT SECURITY</p>
        <h3>登录账号管理</h3>
        <p class="muted">员工档案由人事维护；登录账号由系统管理员单独开通、停用和重置密码。</p>
      </div>
      <div class="toolbar">
        <el-input
          v-model="keyword"
          clearable
          placeholder="搜索账号、员工姓名或工号"
          style="width: 240px"
          @keyup.enter="search"
          @clear="search"
        />
        <el-button @click="search">查询</el-button>
        <el-button v-if="can('account:edit')" type="primary" @click="openCreate">开通账号</el-button>
      </div>
    </div>

    <el-table :data="rows">
      <el-table-column prop="username" label="登录账号" min-width="140" />
      <el-table-column prop="fullName" label="员工姓名" min-width="120" />
      <el-table-column prop="employeeNo" label="工号" width="120" />
      <el-table-column prop="orgName" label="所属组织" min-width="140" />
      <el-table-column label="账号状态" width="100" align="center">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">
            {{ row.status === 1 ? '启用' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="密码状态" width="120" align="center">
        <template #default="{ row }">
          <el-tag v-if="row.mustChangePassword" type="warning">需修改密码</el-tag>
          <span v-else class="muted">正常</span>
        </template>
      </el-table-column>
      <el-table-column label="最近登录" min-width="170">
        <template #default="{ row }">{{ formatTime(row.lastLoginAt) }}</template>
      </el-table-column>
      <el-table-column label="锁定至" min-width="170">
        <template #default="{ row }">{{ formatTime(row.lockedUntil) }}</template>
      </el-table-column>
      <el-table-column v-if="can('account:edit')" label="操作" width="230" fixed="right">
        <template #default="{ row }">
          <span v-if="row.id === auth.user?.userId" class="muted">当前账号</span>
          <template v-else>
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="primary" @click="resetPassword(row)">重置密码</el-button>
            <el-button link type="danger" @click="forceLogout(row)">强制下线</el-button>
          </template>
        </template>
      </el-table-column>
    </el-table>
    <TablePagination
      :page="page"
      :page-size="pageSize"
      :total="total"
      @change="changePage"
    />
  </section>

  <el-dialog
    v-model="dialogVisible"
    :title="editingId ? '编辑登录账号' : '开通登录账号'"
    width="620px"
    destroy-on-close
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
      <el-form-item v-if="!editingId" label="关联员工" prop="employeeId">
        <el-select
          v-model="form.employeeId"
          filterable
          remote
          :remote-method="loadEmployees"
          :loading="employeeLoading"
          style="width: 100%"
        >
          <el-option
            v-for="employee in availableEmployees"
            :key="employee.id"
            :label="`${employee.employeeNo} · ${employee.fullName} · ${employee.orgName || '未分配组织'}`"
            :value="employee.id"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="登录账号" prop="username">
        <el-input v-model="form.username" placeholder="以字母开头，至少 3 位" />
      </el-form-item>
      <el-form-item v-if="!editingId" label="初始密码" prop="initialPassword">
        <el-input
          v-model="form.initialPassword"
          type="password"
          show-password
          autocomplete="new-password"
          placeholder="12-72 位，首次登录后必须修改"
        />
      </el-form-item>
      <el-form-item label="账号状态">
        <el-radio-group v-model="form.status">
          <el-radio :label="1">启用</el-radio>
          <el-radio :label="0">停用</el-radio>
        </el-radio-group>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="dialogVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">保存账号</el-button>
    </template>
  </el-dialog>

  <el-dialog v-model="resetDialogVisible" title="临时密码已生成" width="560px">
    <el-alert
      type="warning"
      :closable="false"
      show-icon
      title="临时密码只显示一次，请立即通过安全渠道交给账号使用人。"
    />
    <div class="erp-quick-note" style="margin-top: 18px">
      账号：{{ resetTarget?.username }}（{{ resetTarget?.fullName || '未关联员工' }}）
    </div>
    <div
      style="
        margin-top: 12px;
        padding: 14px 16px;
        border-radius: 10px;
        background: #f2f7ff;
        font-family: Consolas, monospace;
        font-size: 18px;
        letter-spacing: 1px;
      "
    >
      {{ temporaryPassword }}
    </div>
    <p class="muted" style="margin-top: 12px">
      使用该密码登录后，系统会要求用户先设置自己的新密码。
    </p>
    <template #footer>
      <el-button @click="copyTemporaryPassword">复制临时密码</el-button>
      <el-button type="primary" @click="resetDialogVisible = false">我已妥善记录</el-button>
    </template>
  </el-dialog>
</template>
