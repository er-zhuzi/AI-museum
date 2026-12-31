<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { Lock, User } from '@element-plus/icons-vue'
import { api } from '@/shared/api'
import { store } from '@/shared/store'
import { fail } from '../confirm'

const router = useRouter()
const username = ref('')
const password = ref('')
const loading = ref(false)

if (store.adminToken) router.replace('/admin/dashboard')

async function login() {
  if (loading.value) return
  loading.value = true
  try {
    const result = await api('/api/admin/login', {
      method: 'POST',
      body: { username: username.value.trim(), password: password.value },
    })
    Object.assign(store, { adminToken: result.token, admin: result.username })
    router.replace('/admin/dashboard')
  } catch (error) {
    fail(error)
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="page">
    <div class="box">
      <span class="seal large">博</span>
      <h1>听得见的博物馆</h1>
      <p>管理后台 · 中国国家博物馆</p>
      <el-input v-model="username" size="large" placeholder="用户名" :prefix-icon="User" @keyup.enter="login" />
      <el-input
        v-model="password"
        size="large"
        type="password"
        show-password
        placeholder="密码"
        :prefix-icon="Lock"
        @keyup.enter="login"
      />
      <el-button type="primary" size="large" :loading="loading" @click="login">登录</el-button>
      <small>演示账号：admin　密码：123456</small>
      <a href="#/">返回游客端</a>
    </div>
  </div>
</template>

<style scoped>
.page {
  height: 100%;
  overflow: auto;
  display: grid;
  place-items: center;
  background: radial-gradient(circle at 30% 20%, #5b463a, #241b16 70%);
}

.box {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 16px;
  width: 380px;
  max-width: calc(100% - 32px);
  margin: 24px 0;
  padding: 36px 40px 28px;
  border-radius: 16px;
  background: #fff;
  box-shadow: 0 30px 80px rgba(0, 0, 0, 0.4);
}

h1 {
  margin: 0;
  font-size: 22px;
  letter-spacing: 3px;
}

p {
  margin: -8px 0 8px;
  color: #909399;
  font-size: 13px;
}

.el-button {
  width: 100%;
}

small,
a {
  color: #909399;
  font-size: 12px;
}
</style>
