export const authorizedRoutes = [
  { path: '/dashboard', permission: 'dashboard:view' },
  { path: '/profile', permission: 'profile:view' },
  { path: '/master-data', permission: 'master:view' },
  { path: '/inventory', permission: 'inventory:view' },
  { path: '/warehouse', permission: 'warehouse:view' },
  { path: '/purchase', permission: 'purchase:view' },
  { path: '/production', permission: 'production:view' },
  { path: '/equipment', permission: 'equipment:view' },
  { path: '/quality', permission: 'quality:view' },
  { path: '/sales', permission: 'sales:view' },
  { path: '/employees', permission: 'employee:view' },
  { path: '/organizations', permission: 'organization:view' },
  { path: '/positions', permission: 'position:view' },
  { path: '/accounts', permission: 'account:view' },
  { path: '/roles', permission: 'role:view' },
  { path: '/permissions', permission: 'permission:view' },
  { path: '/grants', permission: 'grant:view' },
]

export function resolveFirstAuthorizedRoute(user, preferredPath) {
  if (user?.mustChangePassword) return '/change-password'
  const permissions = new Set(user?.permissions || [])
  const preferred = authorizedRoutes.find((route) => route.path === preferredPath)
  if (preferred && permissions.has(preferred.permission)) return preferred.path
  return authorizedRoutes.find((route) => permissions.has(route.permission))?.path || '/no-access'
}
