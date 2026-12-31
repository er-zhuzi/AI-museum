<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { grantPoints } from '@/shared/users'
import { getWallet, POINTS_PER_YUAN } from '@/shared/wallet'
import { fail } from '../confirm'

const open = defineModel({ type: Boolean })
const form = reactive({ phone: '', points: 100 })
const balance = ref(null)
const submitting = ref(false)
const cost = computed(() => (form.points ?? 0) / POINTS_PER_YUAN)

watch(open, value => {
  if (!value) return
  Object.assign(form, { phone: '', points: 100 })
  balance.value = null
  getWallet()
    .then(wallet => (balance.value = wallet.balance))
    .catch(fail)
})

async function submit() {
  const phone = form.phone.trim()
  if (!/^1\d{10}$/.test(phone)) return ElMessage.warning('请输入正确的手机号')
  if (!form.points) return ElMessage.warning('请输入积分数')
  if (submitting.value) return
  submitting.value = true
  try {
    const { name } = await grantPoints(phone, form.points)
    open.value = false
    ElMessage.success(`已给「${name}」添加 ${form.points} 积分`)
  } catch (error) {
    if (error.code === 'BALANCE_NOT_ENOUGH') ElMessage.warning('余额不足，请先到钱包充值')
    else fail(error)
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <el-dialog v-model="open" title="添加积分" width="min(440px, 94vw)">
    <el-form label-width="80px" @submit.prevent>
      <el-form-item label="手机号">
        <el-input v-model="form.phone" maxlength="11" placeholder="游客登录用的手机号" />
      </el-form-item>
      <el-form-item label="积分数">
        <el-input-number v-model="form.points" :min="5" :step="5" step-strictly />
      </el-form-item>
    </el-form>
    <p>将从钱包扣 ¥{{ cost.toFixed(2) }}（当前余额 ¥{{ balance?.toFixed(2) ?? '-' }}）</p>
    <template #footer>
      <el-button @click="open = false">取消</el-button>
      <el-button type="primary" :loading="submitting" @click="submit">添加</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
p {
  margin: 0;
  color: #909399;
  font-size: 13px;
}
</style>
