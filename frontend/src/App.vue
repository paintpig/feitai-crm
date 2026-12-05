<script setup>
import { onMounted, ref } from 'vue'

const backend = ref({
  state: 'checking',
  title: '正在检测后端服务',
  detail: '请确认 Spring Boot 已在 8080 端口启动。',
})

async function checkBackend() {
  backend.value = {
    state: 'checking',
    title: '正在检测后端服务',
    detail: '请稍候…',
  }

  try {
    const response = await fetch('/api/health')
    if (!response.ok) {
      throw new Error(`HTTP ${response.status}`)
    }

    const data = await response.json()
    backend.value = {
      state: 'online',
      title: '前后端连接正常',
      detail: `${data.service} · ${new Date(data.timestamp).toLocaleString()}`,
    }
  } catch (error) {
    backend.value = {
      state: 'offline',
      title: '后端服务未连接',
      detail: error.message,
    }
  }
}

onMounted(checkBackend)
</script>

<template>
  <main class="shell">
    <header class="topbar">
      <a class="brand" href="/" aria-label="Feitai CRM 首页">
        <span class="brand-mark">F</span>
        <span>Feitai CRM</span>
      </a>
      <span class="tag">项目初始版本</span>
    </header>

    <section class="hero">
      <p class="eyebrow">CUSTOMER RELATIONSHIP MANAGEMENT</p>
      <h1>客户关系，<br /><span>从清晰开始。</span></h1>
      <p class="intro">
        Spring Boot 与 Vue 3 已准备就绪。你可以在 backend 和 frontend
        目录中继续搭建业务功能。
      </p>

      <div class="actions">
        <button type="button" @click="checkBackend">重新检测</button>
        <a href="http://localhost:8080/api/health" target="_blank" rel="noreferrer">
          查看接口
        </a>
      </div>
    </section>

    <section class="status-panel" aria-live="polite">
      <div class="status-heading">
        <span class="pulse" :class="backend.state"></span>
        <div>
          <p class="status-label">SYSTEM STATUS</p>
          <h2>{{ backend.title }}</h2>
        </div>
      </div>
      <p class="status-detail">{{ backend.detail }}</p>
    </section>

    <footer>
      <span>Java + Vue</span>
      <span>feitai-crm</span>
    </footer>
  </main>
</template>

