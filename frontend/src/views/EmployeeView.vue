<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api'
import { auth, can, loadCurrentUser } from '../auth'
import TablePagination from '../components/TablePagination.vue'
import { pageFrom } from '../utils/erp'
import { buildTree } from '../utils/tree'

const loading = ref(false)
const saving = ref(false)
const keyword = ref('')
const rows = ref([])
const page = ref(1)
const pageSize = ref(20)
const total = ref(0)
const organizations = ref([])
const positions = ref([])
const dialogVisible = ref(false)
const editingId = ref(null)
const formRef = ref()
const form = reactive(defaultForm())

const orgTree = computed(() => buildTree(organizations.value))

const statusMap = {
  ACTIVE: { text: '在职', type: 'success' },
  PROBATION: { text: '试用期', type: 'warning' },
  LEAVE: { text: '休假', type: 'info' },
  TERMINATED: { text: '离职', type: 'danger' },
}

const rules = {
  employeeNo: [{ required: true, message: '请输入员工工号', trigger: 'blur' }],
  fullName: [{ required: true, message: '请输入员工姓名', trigger: 'blur' }],
  orgId: [{ required: true, message: '请选择所属组织', trigger: 'change' }],
  username: [
    {
      validator(_rule, value, callback) {
        if (value && !/^[a-zA-Z][a-zA-Z0-9_.-]{2,63}$/.test(value)) {
          callback(new Error('账号需以字母开头，至少 3 位'))
        } else {
          callback()
        }
      },
      trigger: 'blur',
    },
  ],
}

function defaultForm() {
  return {
    employeeNo: '',
    fullName: '',
    gender: 'U',
    birthDate: '',
    mobile: '',
    email: '',
    hireDate: new Date().toISOString().slice(0, 10),
    employmentStatus: 'ACTIVE',
    orgId: null,
    positionId: null,
    managerEmployeeId: null,
    accountStatus: 1,
    username: '',
    initialPassword: '',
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
    const result = pageFrom(await api.get(`/employees?${params}`))
    rows.value = result.items
    total.value = result.total
    if (!rows.value.length && total.value > 0 && page.value > 1) {
      page.value = 1
      await load()
    }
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

async function openCreate() {
  editingId.value = null
  Object.assign(form, defaultForm())
  await ensureOptions()
  dialogVisible.value = true
}

async function openEdit(row) {
  editingId.value = row.id
  await ensureOptions()
  Object.assign(form, defaultForm(), {
    employeeNo: row.employeeNo,
    fullName: row.fullName,
    gender: row.gender || 'U',
    birthDate: row.birthDate || '',
    mobile: row.mobile || '',
    email: row.email || '',
    hireDate: row.hireDate || '',
    employmentStatus: row.employmentStatus || 'ACTIVE',
    orgId: row.orgId,
    positionId: row.positionId,
    username: row.username || '',
    initialPassword: '',
    accountStatus: row.accountStatus ?? 1,
  })
  dialogVisible.value = true
}

async function ensureOptions() {
  if (!organizations.value.length) organizations.value = await api.get('/org-units')
  if (!positions.value.length) positions.value = await api.get('/positions')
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
      await api.put(`/employees/${editingId.value}`, form)
    } else {
      await api.post('/employees', form)
    }
    ElMessage.success(editingId.value ? '员工档案已更新' : '员工及账号已创建')
    dialogVisible.value = false
    await loadCurrentUser(true)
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
      `确定删除员工“${row.fullName}”吗？其登录账号会同步停用。`,
      '删除员工',
      { type: 'warning' },
    )
    await api.delete(`/employees/${row.id}`)
    ElMessage.success('员工已删除')
    await loadCurrentUser(true)
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error.message)
  }
}

function isCurrentUser(row) {
  return (
    row.id === auth.user?.employeeId ||
    (row.username && row.username === auth.user?.username)
  )
}

onMounted(load)
</script>

<template>
  <section class="panel page-panel" v-loading="loading">
    <div class="panel-title">
      <div>
        <p class="page-kicker">EMPLOYEE DIRECTORY</p>
        <h3>员工与登录账号</h3>
        <p class="muted">员工档案与账号分离，主任职决定组织数据范围。</p>
      </div>
      <div class="toolbar">
        <el-input
          v-model="keyword"
          clearable
          placeholder="搜索姓名、工号或账号"
          style="width: 240px"
          @keyup.enter="search"
          @clear="search"
        />
        <el-button @click="search">查询</el-button>
        <el-button v-if="can('employee:edit')" type="primary" @click="openCreate">新增员工</el-button>
      </div>
    </div>

    <el-table :data="rows">
      <el-table-column prop="employeeNo" label="工号" width="110" />
      <el-table-column prop="fullName" label="姓名" min-width="110" />
      <el-table-column prop="orgName" label="所属组织" min-width="140" />
      <el-table-column prop="positionName" label="岗位" min-width="120" />
      <el-table-column prop="username" label="登录账号" min-width="130">
        <template #default="{ row }">
          <span :class="{ muted: !row.username }">{{ row.username || '未开通' }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="mobile" label="手机号" width="130" />
      <el-table-column label="员工状态" width="100" align="center">
        <template #default="{ row }">
          <el-tag :type="statusMap[row.employmentStatus]?.type || 'info'">
            {{ statusMap[row.employmentStatus]?.text || row.employmentStatus }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="账号状态" width="100" align="center">
        <template #default="{ row }">
          <span v-if="!row.username" class="muted">—</span>
          <el-tag v-else :type="row.accountStatus === 1 ? 'success' : 'info'">
            {{ row.accountStatus === 1 ? '正常' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column v-if="can('employee:edit')" label="操作" width="140" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <span v-if="isCurrentUser(row)" class="muted">当前账号</span>
          <el-button v-else link type="danger" @click="remove(row)">删除</el-button>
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
    :title="editingId ? '编辑员工档案' : '新增员工与账号'"
    width="760px"
    destroy-on-close
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
      <div class="section-label">员工信息</div>
      <div class="form-grid form-grid-3">
        <el-form-item label="员工工号" prop="employeeNo">
          <el-input v-model="form.employeeNo" />
        </el-form-item>
        <el-form-item label="姓名" prop="fullName">
          <el-input v-model="form.fullName" />
        </el-form-item>
        <el-form-item label="性别">
          <el-select v-model="form.gender" style="width: 100%">
            <el-option label="男" value="M" />
            <el-option label="女" value="F" />
            <el-option label="未说明" value="U" />
          </el-select>
        </el-form-item>
        <el-form-item label="出生日期">
          <el-date-picker v-model="form.birthDate" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="form.mobile" />
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="form.email" />
        </el-form-item>
        <el-form-item label="入职日期">
          <el-date-picker v-model="form.hireDate" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="员工状态">
          <el-select v-model="form.employmentStatus" style="width: 100%">
            <el-option label="在职" value="ACTIVE" />
            <el-option label="试用期" value="PROBATION" />
            <el-option label="休假" value="LEAVE" />
            <el-option label="离职" value="TERMINATED" />
          </el-select>
        </el-form-item>
      </div>

      <div class="section-label">主任职</div>
      <div class="form-grid">
        <el-form-item label="所属组织" prop="orgId">
          <el-tree-select
            v-model="form.orgId"
            :data="orgTree"
            node-key="id"
            :props="{ label: 'orgName', children: 'children' }"
            check-strictly
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="岗位">
          <el-select v-model="form.positionId" clearable style="width: 100%">
            <el-option
              v-for="position in positions"
              :key="position.id"
              :label="position.positionName"
              :value="position.id"
            />
          </el-select>
        </el-form-item>
      </div>

      <div class="section-label">登录账号</div>
      <div class="form-grid">
        <el-form-item label="登录名" prop="username">
          <el-input v-model="form.username" placeholder="留空则不创建账号" />
        </el-form-item>
        <el-form-item v-if="!editingId" label="初始密码">
          <el-input
            v-model="form.initialPassword"
            type="password"
            show-password
            placeholder="12-72 位，首次登录后必须修改"
          />
        </el-form-item>
        <el-form-item label="账号状态">
          <el-radio-group v-model="form.accountStatus">
            <el-radio :label="1">启用</el-radio>
            <el-radio :label="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </div>
    </el-form>
    <template #footer>
      <el-button @click="dialogVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">保存员工</el-button>
    </template>
  </el-dialog>
</template>
