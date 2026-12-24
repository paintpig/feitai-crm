<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { login } from '../auth'
import { resolveFirstAuthorizedRoute } from '../access'

const router = useRouter()
const route = useRoute()
const formRef = ref()
const submitting = ref(false)
const form = reactive({
  username: '',
  password: '',
})

const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

async function submit() {
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  submitting.value = true
  try {
    const user = await login(form.username, form.password)
    ElMessage.success('登录成功')
    const requestedPath =
      typeof route.query.redirect === 'string' ? route.query.redirect.split('?')[0] : null
    router.replace(resolveFirstAuthorizedRoute(user, requestedPath))
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <main class="login-page">
    <section class="login-story">
      <p class="page-kicker">NANTONG FEITAI TECHNOLOGY</p>
      <h1>以制造精度<br /><span>管理每一次访问。</span></h1>
      <p>
        南通飞泰科技专注于电容器研发与生产。平台将人员、组织、岗位与权限边界统一连接，
        为制造协同提供稳定、清晰、可追溯的管理底座。
      </p>
      <div class="story-grid">
        <div><strong>CAP</strong><span>电容器制造</span></div>
        <div><strong>TEAM</strong><span>组织协同</span></div>
        <div><strong>RBAC</strong><span>权限边界</span></div>
      </div>
      <div class="capacitor-mark" aria-hidden="true">
        <span></span><i></i><span></span>
      </div>
    </section>

    <section class="login-card">
      <div class="brand login-brand">
        <span class="brand-symbol">F</span>
        <div>
          <strong>南通飞泰科技</strong>
          <small>Capacitor Manufacturing Platform</small>
        </div>
      </div>

      <h2>飞泰管理平台</h2>
      <p class="muted">登录人员权限与组织协同中心</p>

      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @keyup.enter="submit">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="form.username" size="large" autocomplete="username" />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            size="large"
            show-password
            autocomplete="current-password"
          />
        </el-form-item>
        <el-button class="login-button" type="primary" size="large" :loading="submitting" @click="submit">
          进入飞泰管理平台
        </el-button>
      </el-form>
    </section>
  </main>
</template>
