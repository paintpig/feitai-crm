<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api'

const loading = ref(false)
const profile = ref(defaultProfile())

const actionPermissions = computed(() =>
  (profile.value.permissions || []).filter((item) => item.permissionType === 'ACTION'),
)
const menuPermissions = computed(() =>
  (profile.value.permissions || []).filter((item) => item.permissionType !== 'ACTION'),
)

function defaultProfile() {
  return {
    roles: [],
    permissions: [],
  }
}

async function load() {
  loading.value = true
  try {
    profile.value = await api.get('/me/profile')
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

function formatTime(value) {
  return value ? String(value).replace('T', ' ').slice(0, 19) : '—'
}

function genderLabel(value) {
  return { M: '男', F: '女', U: '未说明' }[value] || '—'
}

function employmentLabel(value) {
  return {
    ACTIVE: '在职',
    PROBATION: '试用期',
    LEAVE: '休假',
    TERMINATED: '离职',
  }[value] || value || '—'
}

onMounted(load)
</script>

<template>
  <div v-loading="loading">
    <section class="profile-hero">
      <div class="profile-avatar">{{ profile.fullName?.slice(0, 1) || 'U' }}</div>
      <div>
        <p class="page-kicker">MY PROFILE</p>
        <h2>{{ profile.fullName || profile.username }}</h2>
        <p class="muted">
          {{ profile.username }}
          <span v-if="profile.orgName"> · {{ profile.orgName }}</span>
          <span v-if="profile.positionName"> · {{ profile.positionName }}</span>
        </p>
      </div>
    </section>

    <section class="panel page-panel" style="margin-top: 18px">
      <div class="panel-title">
        <div>
          <h3>我的档案</h3>
          <p class="muted">档案由人事维护，如信息有误请联系人事管理员更新。</p>
        </div>
      </div>
      <el-descriptions :column="3" border>
        <el-descriptions-item label="工号">{{ profile.employeeNo || '—' }}</el-descriptions-item>
        <el-descriptions-item label="姓名">{{ profile.fullName || '—' }}</el-descriptions-item>
        <el-descriptions-item label="性别">{{ genderLabel(profile.gender) }}</el-descriptions-item>
        <el-descriptions-item label="所属组织">{{ profile.orgName || '—' }}</el-descriptions-item>
        <el-descriptions-item label="岗位">{{ profile.positionName || '—' }}</el-descriptions-item>
        <el-descriptions-item label="员工状态">
          {{ employmentLabel(profile.employmentStatus) }}
        </el-descriptions-item>
        <el-descriptions-item label="入职日期">{{ profile.hireDate || '—' }}</el-descriptions-item>
        <el-descriptions-item label="手机号">{{ profile.mobile || '—' }}</el-descriptions-item>
        <el-descriptions-item label="邮箱">{{ profile.email || '—' }}</el-descriptions-item>
      </el-descriptions>
    </section>

    <section class="panel page-panel" style="margin-top: 18px">
      <div class="panel-title">
        <div>
          <h3>我的角色与数据范围</h3>
          <p class="muted">角色决定可执行的操作，数据范围决定可以查看哪些组织的数据。</p>
        </div>
      </div>
      <el-table :data="profile.roles">
        <el-table-column prop="roleName" label="角色" min-width="140" />
        <el-table-column prop="roleCode" label="角色编码" min-width="140" />
        <el-table-column prop="dataScopeName" label="数据范围" min-width="150" />
        <el-table-column label="授权组织" min-width="140">
          <template #default="{ row }">{{ row.grantOrgName || '—' }}</template>
        </el-table-column>
        <el-table-column label="生效时间" min-width="170">
          <template #default="{ row }">{{ formatTime(row.effectiveFrom) }}</template>
        </el-table-column>
        <el-table-column label="失效时间" min-width="170">
          <template #default="{ row }">{{ formatTime(row.effectiveTo) }}</template>
        </el-table-column>
      </el-table>
      <el-empty
        v-if="!profile.roles?.length"
        description="当前账号尚未分配生效中的角色"
        :image-size="72"
      />
    </section>

    <section class="panel page-panel" style="margin-top: 18px">
      <div class="panel-title">
        <div>
          <h3>我的权限</h3>
          <p class="muted">下列权限为当前生效角色的合并结果。</p>
        </div>
      </div>
      <div class="section-label">可访问页面</div>
      <div class="permission-tag-list">
        <el-tag v-for="item in menuPermissions" :key="item.permissionCode" effect="plain">
          {{ item.permissionName }}
        </el-tag>
      </div>
      <template v-if="actionPermissions.length">
        <div class="section-label" style="margin-top: 18px">可执行操作</div>
        <div class="permission-tag-list">
          <el-tag
            v-for="item in actionPermissions"
            :key="item.permissionCode"
            type="success"
            effect="plain"
          >
            {{ item.permissionName }}
          </el-tag>
        </div>
      </template>
    </section>
  </div>
</template>

<style scoped>
.profile-hero {
  display: flex;
  align-items: center;
  gap: 20px;
  padding: 28px 30px;
  border: 1px solid #dbe7fb;
  border-radius: 18px;
  background: linear-gradient(135deg, #f4f8ff 0%, #e8f1ff 55%, #f9fbff 100%);
}

.profile-avatar {
  display: grid;
  width: 72px;
  height: 72px;
  place-items: center;
  border-radius: 20px;
  background: #1f5fbf;
  color: #fff;
  font-size: 30px;
  font-weight: 700;
  box-shadow: 0 14px 30px rgba(31, 95, 191, 0.24);
}

.profile-hero h2 {
  margin: 2px 0 6px;
  font-size: 26px;
}

.permission-tag-list {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}
</style>
