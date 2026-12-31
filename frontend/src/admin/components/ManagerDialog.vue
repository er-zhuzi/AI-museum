<script setup>
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '@/shared/api'
import { fail } from '../confirm'

const open = defineModel({ type: Boolean })
const phone = ref('')
const managers = ref([])

const load = async () => (managers.value = (await api('/api/admin/managers', { as: 'admin' })).items)

watch(open, value => {
  if (!value) return
  phone.value = ''
  load().catch(fail)
})

async function submit() {
  const number = phone.value.trim()
  if (!/^1\d{10}$/.test(number)) return ElMessage.warning('请输入正确的手机号')
  const before = new Set(managers.value.map(user => user.visitorId))
  try {
    await api('/api/admin/managers', { as: 'admin', method: 'POST', body: { phone: number } })
    phone.value = ''
    await load()
  } catch (error) {
    return fail(error)
  }
  const added = managers.value.find(user => !before.has(user.visitorId))
  ElMessage.success(added ? `已将「${added.name}」设为管理者` : '已设为管理者')
}

async function remove(user) {
  try {
    await api(`/api/admin/managers/${user.visitorId}`, { as: 'admin', method: 'DELETE' })
    await load()
  } catch (error) {
    return fail(error)
  }
  ElMessage.success(`已取消「${user.name}」的管理者身份`)
}
</script>

<template>
  <el-dialog v-model="open" title="创建游客端管理者" width="min(440px, 94vw)">
    <el-form label-width="80px" @submit.prevent>
      <el-form-item label="手机号">
        <el-input v-model="phone" maxlength="11" placeholder="游客登录用的手机号" @keyup.enter="submit" />
      </el-form-item>
    </el-form>
    <p>管理者可以在游客端长按删除任何人的评论。</p>
    <ul>
      <li v-for="user in managers" :key="user.visitorId">
        <span>{{ user.name }}（{{ user.maskedPhone }}）</span>
        <el-button link type="danger" @click="remove(user)">取消</el-button>
      </li>
    </ul>
    <template #footer>
      <el-button @click="open = false">关闭</el-button>
      <el-button type="primary" @click="submit">设为管理者</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
p {
  margin: 0;
  color: #909399;
  font-size: 13px;
}

ul {
  margin: 12px 0 0;
  padding: 0;
  list-style: none;
}

li {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 8px 0;
  border-top: 1px solid #ebeef5;
}
</style>
