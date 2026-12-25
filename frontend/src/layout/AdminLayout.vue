<script setup>
import { computed, nextTick, onMounted, reactive, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { auth, can, logout } from '../auth'

const route = useRoute()
const router = useRouter()

const navItems = [
  { path: '/dashboard', label: '工作台', mark: '台', permission: 'dashboard:view' },
  { path: '/profile', label: '个人中心', mark: '我', permission: 'profile:view' },
  { path: '/master-data', label: '基础资料', mark: '资', permission: 'master:view' },
  {
    key: 'inventory-management',
    label: '库存管理',
    mark: '库',
    children: [
      { path: '/inventory', label: '库存中心', mark: '存', permission: 'inventory:view' },
      { path: '/warehouse', label: '仓库作业', mark: '作', permission: 'warehouse:view' },
    ],
  },
  { path: '/purchase', label: '采购管理', mark: '采', permission: 'purchase:view' },
  { path: '/production', label: '生产管理', mark: '产', permission: 'production:view' },
  { path: '/equipment', label: '设备管理', mark: '设', permission: 'equipment:view' },
  { path: '/quality', label: '质检管理', mark: '质', permission: 'quality:view' },
  { path: '/sales', label: '销售管理', mark: '销', permission: 'sales:view' },
  {
    key: 'personnel-access',
    label: '人员权限',
    mark: '权',
    children: [
      { path: '/employees', label: '员工档案', mark: '员', permission: 'employee:view' },
      { path: '/organizations', label: '组织架构', mark: '组', permission: 'organization:view' },
      { path: '/positions', label: '岗位管理', mark: '岗', permission: 'position:view' },
      { path: '/accounts', label: '账号管理', mark: '号', permission: 'account:view' },
      { path: '/roles', label: '角色管理', mark: '角', permission: 'role:view' },
      { path: '/permissions', label: '权限资源', mark: '权', permission: 'permission:view' },
      { path: '/grants', label: '人员授权', mark: '授', permission: 'grant:view' },
    ],
  },
]

const expandedGroups = reactive({
  'inventory-management': true,
  'personnel-access': true,
})

const visibleNavItems = computed(() => {
  const permissions = auth.user?.permissions || []
  return navItems
    .map((item) => ({
      ...item,
      children: item.children?.filter((child) => permissions.includes(child.permission)),
    }))
    .filter((item) =>
      item.children ? item.children.length : permissions.includes(item.permission),
    )
})

function toggleGroup(key) {
  expandedGroups[key] = !expandedGroups[key]
}

function signOut() {
  logout()
  router.replace('/login')
}

function openProfile() {
  router.push('/profile')
}

function openChangePassword() {
  router.push('/change-password')
}

async function revealActiveNavigation() {
  await nextTick()
  const nav = document.querySelector('.nav-list')
  const active = document.querySelector('.nav-list .nav-child.active, .nav-list .nav-item.active')
  if (!nav || !active) return
  const navRect = nav.getBoundingClientRect()
  const activeRect = active.getBoundingClientRect()
  if (activeRect.bottom > navRect.bottom) {
    nav.scrollTop += activeRect.bottom - navRect.bottom + 8
  } else if (activeRect.top < navRect.top) {
    nav.scrollTop -= navRect.top - activeRect.top + 8
  }
}

watch(() => route.path, revealActiveNavigation)
onMounted(revealActiveNavigation)
</script>

<template>
  <div class="admin-shell">
    <aside class="sidebar">
      <div class="brand">
        <span class="brand-symbol">F</span>
        <div>
          <strong>南通飞泰科技</strong>
          <small>电容器智造 · 企业资源计划</small>
        </div>
      </div>

      <nav class="nav-list">
        <template v-for="item in visibleNavItems" :key="item.key || item.path">
          <router-link
            v-if="!item.children"
            :to="item.path"
            class="nav-item"
            :class="{ active: route.path === item.path }"
          >
            <span class="nav-mark">{{ item.mark }}</span>
            <span>{{ item.label }}</span>
          </router-link>

          <section v-else class="nav-group">
            <button
              type="button"
              class="nav-group-head"
              :class="{ active: item.children.some((child) => child.path === route.path) }"
              @click="toggleGroup(item.key)"
            >
              <span class="nav-mark primary">{{ item.mark }}</span>
              <span class="nav-group-label">{{ item.label }}</span>
              <span
                class="group-chevron"
                :class="{ expanded: expandedGroups[item.key] }"
                aria-hidden="true"
              >
                ›
              </span>
            </button>

            <div v-show="expandedGroups[item.key]" class="nav-children">
              <router-link
                v-for="child in item.children"
                :key="child.path"
                :to="child.path"
                class="nav-child"
                :class="{ active: route.path === child.path }"
              >
                <span class="nav-child-mark">{{ child.mark }}</span>
                <span>{{ child.label }}</span>
              </router-link>
            </div>
          </section>
        </template>
      </nav>

      <div class="sidebar-foot">
        <span class="online-dot"></span>
        <span>CAPACITOR MANUFACTURING</span>
      </div>
    </aside>

    <section class="workspace">
      <header class="app-header">
        <div>
          <p class="page-kicker">NANTONG FEITAI · MANUFACTURING ERP</p>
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
              <el-dropdown-item v-if="can('profile:view')" @click="openProfile">
                个人中心
              </el-dropdown-item>
              <el-dropdown-item divided @click="openChangePassword">
                修改密码
              </el-dropdown-item>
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
