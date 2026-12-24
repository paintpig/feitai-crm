<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '../api'
import { logout } from '../auth'

const router = useRouter()
const formRef = ref()
const submitting = ref(false)
const form = reactive({
  currentPassword: '',
  newPassword: '',
  confirmPassword: '',
})

const validateConfirm = (_rule, value, callback) => {
  if (value !== form.newPassword) {
    callback(new Error('两次输入的新密码不一致'))
    return
  }
  callback()
}

const rules = {
  currentPassword: [{ required: true, message: '请输入当前密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 12, max: 72, message: '新密码长度必须为 12-72 位', trigger: 'blur' },
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    { validator: validateConfirm, trigger: 'blur' },
  ],
}

async function submit() {
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  submitting.value = true
  try {
    await api.post('/auth/change-password', {
      currentPassword: form.currentPassword,
      newPassword: form.newPassword,
    })
    logout()
    ElMessage.success('密码已更新，请使用新密码重新登录')
    router.replace('/login')
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    submitting.value = false
  }
}

function exitToLogin() {
  logout()
  router.replace('/login')
}
</script>

<template>
  <main class="login-page">
    <section class="login-story">
      <p class="page-kicker">ACCOUNT SECURITY</p>
      <h1>先更新密码<br /><span>再进入业务系统。</span></h1>
      <p>
        首次登录、管理员重置或检测到历史弱密码时，系统会要求先完成密码更新。
        修改成功后当前登录凭证会立即失效，需要使用新密码重新登录。
      </p>
      <div class="story-grid">
        <div><strong>12+</strong><span>最少密码长度</span></div>
        <div><strong>ONE</strong><span>一次性初始密码</span></div>
        <div><strong>SAFE</strong><span>旧凭证立即失效</span></div>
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
          <small>Account Security Center</small>
        </div>
      </div>

      <h2>更新登录密码</h2>
      <p class="muted">完成后系统会退出当前会话并要求重新登录</p>

      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-position="top"
        @keyup.enter="submit"
      >
        <el-form-item label="当前密码" prop="currentPassword">
          <el-input
            v-model="form.currentPassword"
            type="password"
            size="large"
            show-password
            autocomplete="current-password"
          />
        </el-form-item>
        <el-form-item label="新密码" prop="newPassword">
          <el-input
            v-model="form.newPassword"
            type="password"
            size="large"
            show-password
            autocomplete="new-password"
          />
        </el-form-item>
        <el-form-item label="确认新密码" prop="confirmPassword">
          <el-input
            v-model="form.confirmPassword"
            type="password"
            size="large"
            show-password
            autocomplete="new-password"
          />
        </el-form-item>
        <el-button class="login-button" type="primary" size="large" :loading="submitting" @click="submit">
          保存新密码
        </el-button>
        <el-button class="login-button secondary-action" size="large" @click="exitToLogin">
          退出并返回登录
        </el-button>
      </el-form>
    </section>
  </main>
</template>
