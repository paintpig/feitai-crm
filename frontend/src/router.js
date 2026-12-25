import { createRouter, createWebHistory } from 'vue-router'
import { auth, loadCurrentUser, logout } from './auth'
import { resolveFirstAuthorizedRoute } from './access'
import AdminLayout from './layout/AdminLayout.vue'

const routes = [
  {
    path: '/login',
    name: 'login',
    component: () => import('./views/LoginView.vue'),
    meta: { public: true },
  },
  {
    path: '/change-password',
    name: 'change-password',
    component: () => import('./views/ChangePasswordView.vue'),
  },
  {
    path: '/',
    component: AdminLayout,
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'dashboard',
        component: () => import('./views/DashboardView.vue'),
        meta: { title: '工作台', permission: 'dashboard:view' },
      },
      {
        path: 'profile',
        name: 'profile',
        component: () => import('./views/ProfileView.vue'),
        meta: { title: '个人中心', permission: 'profile:view' },
      },
      {
        path: 'employees',
        name: 'employees',
        component: () => import('./views/EmployeeView.vue'),
        meta: { title: '员工档案', permission: 'employee:view' },
      },
      {
        path: 'organizations',
        name: 'organizations',
        component: () => import('./views/OrganizationView.vue'),
        meta: { title: '组织架构', permission: 'organization:view' },
      },
      {
        path: 'positions',
        name: 'positions',
        component: () => import('./views/PositionView.vue'),
        meta: { title: '岗位管理', permission: 'position:view' },
      },
      {
        path: 'accounts',
        name: 'accounts',
        component: () => import('./views/AccountView.vue'),
        meta: { title: '账号管理', permission: 'account:view' },
      },
      {
        path: 'roles',
        name: 'roles',
        component: () => import('./views/RoleView.vue'),
        meta: { title: '角色管理', permission: 'role:view' },
      },
      {
        path: 'permissions',
        name: 'permissions',
        component: () => import('./views/PermissionView.vue'),
        meta: { title: '权限资源', permission: 'permission:view' },
      },
      {
        path: 'grants',
        name: 'grants',
        component: () => import('./views/GrantView.vue'),
        meta: { title: '人员授权', permission: 'grant:view' },
      },
      {
        path: 'master-data',
        name: 'master-data',
        component: () => import('./views/MasterDataView.vue'),
        meta: { title: '基础资料', permission: 'master:view' },
      },
      {
        path: 'inventory',
        name: 'inventory',
        component: () => import('./views/InventoryView.vue'),
        meta: { title: '库存中心', permission: 'inventory:view' },
      },
      {
        path: 'warehouse',
        name: 'warehouse',
        component: () => import('./views/WarehouseView.vue'),
        meta: { title: '仓库管理', permission: 'warehouse:view' },
      },
      {
        path: 'purchase',
        name: 'purchase',
        component: () => import('./views/PurchaseView.vue'),
        meta: { title: '采购管理', permission: 'purchase:view' },
      },
      {
        path: 'production',
        name: 'production',
        component: () => import('./views/ProductionView.vue'),
        meta: { title: '生产管理', permission: 'production:view' },
      },
      {
        path: 'equipment',
        name: 'equipment',
        component: () => import('./views/EquipmentView.vue'),
        meta: { title: '设备管理', permission: 'equipment:view' },
      },
      {
        path: 'quality',
        name: 'quality',
        component: () => import('./views/QualityView.vue'),
        meta: { title: '质检管理', permission: 'quality:view' },
      },
      {
        path: 'sales',
        name: 'sales',
        component: () => import('./views/SalesView.vue'),
        meta: { title: '销售管理', permission: 'sales:view' },
      },
      {
        path: 'no-access',
        name: 'no-access',
        component: () => import('./views/NoAccessView.vue'),
        meta: { title: '访问权限' },
      },
      {
        path: ':pathMatch(.*)*',
        name: 'not-found',
        component: () => import('./views/NotFoundView.vue'),
        meta: { title: '页面不存在' },
      },
    ],
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach(async (to) => {
  if (to.meta.public) {
    if (to.name === 'login' && auth.token) {
      try {
        const user = await loadCurrentUser(true)
        return resolveFirstAuthorizedRoute(user)
      } catch {
        logout()
        return true
      }
    }
    return true
  }
  if (!auth.token) return { name: 'login', query: { redirect: to.fullPath } }

  try {
    const user = await loadCurrentUser(true)
    if (user?.mustChangePassword && to.name !== 'change-password') {
      return '/change-password'
    }
    if (!user?.mustChangePassword && to.name === 'change-password') {
      return resolveFirstAuthorizedRoute(user)
    }
    const landingRoute = resolveFirstAuthorizedRoute(user)
    if (to.name === 'no-access' && landingRoute !== '/no-access') {
      return landingRoute
    }
    if (to.meta.permission && !user?.permissions?.includes(to.meta.permission)) {
      return landingRoute
    }
    return true
  } catch {
    logout()
    return { name: 'login' }
  }
})

export default router
