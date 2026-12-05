<script setup>
import { computed, reactive } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { auth, logout } from '../auth'

const route = useRoute()
const router = useRouter()

const navGroups = [
  {
    key: 'personnel-access',
    label: '人员权限',
    mark: '权',
    children: [
      { path: '/dashboard', label: '权限工作台', mark: '台', permission: 'dashboard:view' },
      { path: '/employees', label: '员工档案', mark: '员', permission: 'employee:view' },
      { path: '/organizations', label: '组织架构', mark: '组', permission: 'organization:view' },
      { path: '/positions', label: '岗位管理', mark: '岗', permission: 'position:view' },
      { path: '/roles', label: '角色管理', mark: '角', permission: 'role:view' },
      { path: '/permissions', label: '权限资源', mark: '权', permission: 'permission:view' },
      { path: '/grants', label: '人员授权', mark: '授', permission: 'grant:view' },
    ],
  },
]

const expandedGroups = reactive({
  'personnel-access': true,
})

const visibleGroups = computed(() => {
  const permissions = auth.user?.permissions || []
  return navGroups
    .map((group) => ({
      ...group,
      children: group.children.filter((item) => permissions.includes(item.permission)),
    }))
    .filter((group) => group.children.length)
})

function toggleGroup(key) {
  expandedGroups[key] = !expandedGroups[key]
}

function signOut() {
  logout()
  router.replace('/login')
}
</script>

<template>
  <div class="admin-shell">
    <aside class="sidebar">
      <div class="brand">
        <span class="brand-symbol">F</span>
        <div>
          <strong>南通飞泰科技</strong>
          <small>电容器智造 · 权限中心</small>
        </div>
      </div>

      <nav class="nav-list">
        <section v-for="group in visibleGroups" :key="group.key" class="nav-group">
          <button
            type="button"
            class="nav-group-head"
            :class="{ active: route.path && group.children.some((item) => item.path === route.path) }"
            @click="toggleGroup(group.key)"
          >
            <span class="nav-mark primary">{{ group.mark }}</span>
            <span class="nav-group-label">{{ group.label }}</span>
            <span
              class="group-chevron"
              :class="{ expanded: expandedGroups[group.key] }"
              aria-hidden="true"
            >
              ›
            </span>
          </button>

          <div v-show="expandedGroups[group.key]" class="nav-children">
            <router-link
              v-for="item in group.children"
              :key="item.path"
              :to="item.path"
              class="nav-child"
              :class="{ active: route.path === item.path }"
            >
              <span class="nav-child-mark">{{ item.mark }}</span>
              <span>{{ item.label }}</span>
            </router-link>
          </div>
        </section>
      </nav>

      <div class="sidebar-foot">
        <span class="online-dot"></span>
        <span>CAPACITOR MANUFACTURING</span>
      </div>
    </aside>

    <section class="workspace">
      <header class="app-header">
        <div>
          <p class="page-kicker">NANTONG FEITAI · PERSONNEL & ACCESS</p>
          <h1>{{ route.meta.title }}</h1>
        </div>
        <el-dropdown trigger="click">
          <button class="user-chip" type="button">
            <span class="avatar">{{ auth.user?.fullName?.slice(0, 1) || 'U' }}</span>
            <span>
              <strong>{{ auth.user?.fullName || auth.user?.username }}</strong>
              <small>{{ auth.user?.username }}</small>
            </span>
          </button>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item @click="signOut">退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </header>

      <main class="content">
        <router-view />
      </main>
    </section>
  </div>
</template>
