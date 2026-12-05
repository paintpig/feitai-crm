<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api'

const loading = ref(true)
const data = ref({
  employees: 0,
  organizations: 0,
  roles: 0,
  permissions: 0,
  activeAccounts: 0,
  organizationDistributionTree: [],
  recentEmployees: [],
})

const maxDirectCount = computed(() =>
  Math.max(1, ...data.value.organizationDistributionTree.map((item) => Number(item.directCount))),
)

const organizationTypeLabel = {
  COMPANY: '公司',
  DEPARTMENT: '部门',
  TEAM: '小组',
}

onMounted(async () => {
  try {
    data.value = await api.get('/dashboard/summary')
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <div v-loading="loading" class="dashboard-grid">
    <section class="welcome-panel">
      <div>
        <p class="page-kicker">FEITAI OPERATIONS CENTER</p>
        <h2>飞泰智造 · 人员权限中枢</h2>
        <p>服务电容器研发、生产与组织协同，让人员权限与制造业务保持同一节奏。</p>
      </div>
      <div class="capacitor-visual" aria-hidden="true">
        <span></span><i></i><span></span>
      </div>
      <div class="welcome-badge">
        <strong>{{ data.activeAccounts }}</strong>
        <span>个有效账号</span>
      </div>
    </section>

    <section class="metric-grid">
      <article class="metric-card">
        <span>员工总数</span>
        <strong>{{ data.employees }}</strong>
        <small>在职员工档案</small>
      </article>
      <article class="metric-card">
        <span>组织单元</span>
        <strong>{{ data.organizations }}</strong>
        <small>公司、部门与小组</small>
      </article>
      <article class="metric-card">
        <span>启用角色</span>
        <strong>{{ data.roles }}</strong>
        <small>可组合授权</small>
      </article>
      <article class="metric-card">
        <span>权限资源</span>
        <strong>{{ data.permissions }}</strong>
        <small>菜单、操作与接口</small>
      </article>
    </section>

    <section class="panel">
      <div class="panel-title">
        <div>
          <p class="page-kicker">ORGANIZATION HIERARCHY</p>
          <h3>人员组织层级分布</h3>
          <p class="muted">按组织树展示直属人数与含下级总人数。</p>
        </div>
      </div>
      <div v-if="data.organizationDistributionTree.length" class="org-distribution-tree">
        <div
          v-for="item in data.organizationDistributionTree"
          :key="item.id"
          class="org-distribution-row"
          :class="[`depth-${item.depth}`, `type-${item.orgType.toLowerCase()}`]"
        >
          <div class="org-node-name" :style="{ paddingLeft: `${item.depth * 24}px` }">
            <span class="org-node-branch" v-if="item.depth"></span>
            <span class="org-type-mark">
              {{ organizationTypeLabel[item.orgType]?.slice(0, 1) || '组' }}
            </span>
            <span class="org-node-text">
              <strong>{{ item.name }}</strong>
              <small>
                {{ organizationTypeLabel[item.orgType] }}
                <template v-if="item.childrenCount">· {{ item.childrenCount }} 个下级</template>
              </small>
            </span>
          </div>
          <div class="org-node-headcount">
            <strong>{{ item.totalCount }}</strong>
            <span>含下级</span>
          </div>
          <div class="org-node-direct">
            <div class="distribution-track">
              <i
                :style="{
                  width: item.directCount
                    ? `${(Number(item.directCount) / maxDirectCount) * 100}%`
                    : '0%',
                }"
              ></i>
            </div>
            <span>{{ item.directCount }} 人直属</span>
          </div>
        </div>
      </div>
      <el-empty v-else description="暂无员工组织数据" :image-size="72" />
    </section>

    <section class="panel">
      <div class="panel-title">
        <div>
          <p class="page-kicker">RECENT PEOPLE</p>
          <h3>最近加入</h3>
        </div>
        <router-link to="/employees" class="text-link">查看全部</router-link>
      </div>
      <el-table :data="data.recentEmployees" size="small">
        <el-table-column prop="full_name" label="姓名" min-width="100" />
        <el-table-column prop="employee_no" label="工号" width="100" />
        <el-table-column prop="org_name" label="组织" min-width="120" />
        <el-table-column prop="position_name" label="岗位" min-width="110" />
      </el-table>
    </section>
  </div>
</template>
