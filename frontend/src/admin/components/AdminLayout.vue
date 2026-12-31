<script setup>
import { reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import { ArrowDown, ChatDotRound, Collection, DataLine, Promotion, TopRight, Wallet } from '@element-plus/icons-vue'
import { api } from '@/shared/api'
import { logoutAdmin, resetDemo, store } from '@/shared/store'
import { confirmAction, fail } from '../confirm'
import ManagerDialog from './ManagerDialog.vue'
import PointsDialog from './PointsDialog.vue'

const route = useRoute()
const router = useRouter()

// 令牌过期、退出登录（包括在别的标签页里）时回到登录页
watch(
  () => store.adminToken,
  token => token || router.replace('/admin/login'),
)

const menu = [
  { path: '/admin/dashboard', label: '数据板', icon: DataLine },
  { path: '/admin/exhibits', label: '展品管理', icon: Collection },
  { path: '/admin/news', label: '宣传内容管理', icon: Promotion },
  { path: '/admin/comments', label: '评论管理', icon: ChatDotRound },
  { path: '/admin/wallet', label: '钱包', icon: Wallet },
]

const passwordOpen = ref(false)
const form = reactive({ oldPassword: '', password: '', confirm: '' })
const managerOpen = ref(false)
const pointsOpen = ref(false)

async function onCommand(command) {
  if (command === 'logout') return logoutAdmin()
  if (command === 'reset') {
    const message = '游客、评论、反馈、账单等数据会全部恢复到初始状态，游客端和管理端都要重新登录。'
    const ok = await confirmAction(message, '重置演示数据', { type: 'warning', confirmButtonText: '重置' })
    return ok && resetDemo().catch(fail)
  }
  if (command === 'manager') return (managerOpen.value = true)
  if (command === 'points') return (pointsOpen.value = true)
  Object.assign(form, { oldPassword: '', password: '', confirm: '' })
  passwordOpen.value = true
}

async function submit() {
  if (form.password.length < 6) return ElMessage.warning('密码至少 6 位')
  if (form.password !== form.confirm) return ElMessage.warning('两次输入的密码不一致')

  try {
    await api('/api/admin/password', {
      as: 'admin',
      method: 'PUT',
      body: { oldPassword: form.oldPassword, newPassword: form.password },
    })
  } catch (error) {
    return fail(error)
  }
  ElMessage.success('密码已修改')
  passwordOpen.value = false
}
</script>

<template>
  <el-config-provider :locale="zhCn">
    <div class="admin">
      <aside>
        <div class="logo">
          <span class="seal">博</span>
          <div>
            <strong>中国国家博物馆</strong>
            <small>听得见的博物馆</small>
          </div>
        </div>
        <el-menu :default-active="route.path" router>
          <el-menu-item v-for="entry in menu" :key="entry.path" :index="entry.path">
            <el-icon><component :is="entry.icon" /></el-icon>
            <span>{{ entry.label }}</span>
          </el-menu-item>
        </el-menu>
        <a href="#/" target="_blank">
          打开游客端
          <el-icon><TopRight /></el-icon>
        </a>
      </aside>

      <div class="main">
        <header>
          <h1>{{ route.meta.title }}</h1>
          <el-dropdown trigger="click" @command="onCommand">
            <button class="account">
              <span>{{ store.admin.slice(0, 1).toUpperCase() }}</span>
              {{ store.admin }}
              <el-icon><ArrowDown /></el-icon>
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <li class="who">用户名：{{ store.admin }}</li>
                <el-dropdown-item command="password" divided>修改密码</el-dropdown-item>
                <el-dropdown-item command="manager">创建游客端管理者</el-dropdown-item>
                <el-dropdown-item command="points">添加积分</el-dropdown-item>
                <el-dropdown-item command="reset" divided>重置演示数据</el-dropdown-item>
                <el-dropdown-item command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </header>
        <main>
          <router-view />
        </main>
      </div>
    </div>

    <el-dialog v-model="passwordOpen" title="修改密码" width="420px">
      <el-form label-width="80px" @submit.prevent>
        <el-form-item label="原密码">
          <el-input v-model="form.oldPassword" type="password" show-password />
        </el-form-item>
        <el-form-item label="新密码">
          <el-input v-model="form.password" type="password" show-password placeholder="至少 6 位" />
        </el-form-item>
        <el-form-item label="确认密码">
          <el-input v-model="form.confirm" type="password" show-password @keyup.enter="submit" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="passwordOpen = false">取消</el-button>
        <el-button type="primary" @click="submit">确定</el-button>
      </template>
    </el-dialog>
    <ManagerDialog v-model="managerOpen" />
    <PointsDialog v-model="pointsOpen" />
  </el-config-provider>
</template>

<style scoped>
.admin {
  display: flex;
  height: 100%;
  color: #2c2a28;
  background: #f4f3f1;
}

aside {
  flex: none;
  display: flex;
  flex-direction: column;
  width: 210px;
  color: #cbbfae;
  background: #231b16;
}

.logo {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 18px 16px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
}

.logo div {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.logo strong {
  color: #fff6e3;
  font-family: var(--serif);
  font-size: 14px;
}

.logo small {
  font-size: 12px;
  opacity: 0.7;
}

.el-menu {
  --el-menu-bg-color: transparent;
  --el-menu-text-color: #cbbfae;
  --el-menu-hover-bg-color: rgba(255, 255, 255, 0.06);
  --el-menu-active-color: #f1d9a7;
  flex: 1;
  border-right: 0;
}

.el-menu-item.is-active {
  background: rgba(241, 217, 167, 0.12);
  box-shadow: inset 3px 0 0 #f1d9a7;
}

aside > a {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 16px 20px;
  color: inherit;
  font-size: 13px;
  text-decoration: none;
}

.main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 0 24px;
  height: 60px;
  flex: none;
  background: #fff;
  box-shadow: 0 1px 4px rgba(31, 23, 18, 0.08);
}

h1 {
  margin: 0;
  font-size: 18px;
}

.account {
  display: flex;
  align-items: center;
  gap: 8px;
  border: 0;
  background: none;
}

.account span {
  display: grid;
  place-items: center;
  width: 30px;
  height: 30px;
  border-radius: 50%;
  color: #fff6e3;
  font-size: 13px;
  background: var(--el-color-primary);
}

.who {
  padding: 6px 16px;
  color: #909399;
  font-size: 13px;
  list-style: none;
}

main {
  flex: 1;
  min-height: 0;
  overflow: auto;
  padding: 20px 24px;
}
</style>
