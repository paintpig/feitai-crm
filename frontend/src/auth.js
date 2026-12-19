import { reactive } from 'vue'
import { api, clearToken, getToken, setToken, setUnauthorizedHandler } from './api'

export const auth = reactive({
  token: getToken(),
  user: null,
  loading: false,
})

setUnauthorizedHandler(() => {
  auth.token = null
  auth.user = null
})

export async function login(username, password) {
  const result = await api.post('/auth/login', { username, password })
  setToken(result.token)
  auth.token = result.token
  auth.user = result.user
  return result.user
}

export async function loadCurrentUser(force = false) {
  if (!auth.token) return null
  if (auth.user && !force) return auth.user
  auth.loading = true
  try {
    auth.user = await api.get('/auth/me')
    return auth.user
  } finally {
    auth.loading = false
  }
}

export function logout() {
  clearToken()
  auth.token = null
  auth.user = null
}

export function can(permission) {
  return auth.user?.permissions?.includes(permission)
}
