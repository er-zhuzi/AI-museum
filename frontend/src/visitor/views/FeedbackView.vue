<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { showToast } from 'vant'
import { api } from '@/shared/api'
import { fail, goBack } from '../nav'

const router = useRouter()
const type = ref('建议')
const content = ref('')
const contact = ref('')
const submitting = ref(false)

async function submit() {
  if (!content.value.trim()) return showToast('请填写反馈内容')
  if (submitting.value) return
  submitting.value = true
  try {
    await api('/api/feedback', {
      method: 'POST',
      body: { type: type.value, content: content.value.trim(), contact: contact.value.trim() },
    })
    showToast('感谢你的反馈')
    goBack(router, '/me')
  } catch (error) {
    fail(error)
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="view">
    <van-nav-bar title="我要反馈" left-arrow @click-left="goBack(router, '/me')" />
    <div class="scroll">
      <van-cell-group inset>
        <van-field label="类型">
          <template #input>
            <van-radio-group v-model="type" direction="horizontal">
              <van-radio v-for="option in ['建议', '问题', '其他']" :key="option" :name="option">{{ option }}</van-radio>
            </van-radio-group>
          </template>
        </van-field>
        <van-field v-model="content" type="textarea" rows="6" maxlength="300" show-word-limit placeholder="请描述你的建议或遇到的问题" />
        <van-field v-model="contact" label="联系方式" maxlength="50" placeholder="选填" />
      </van-cell-group>
      <van-button type="primary" block round :loading="submitting" @click="submit">提交</van-button>
    </div>
  </div>
</template>

<style scoped>
.van-cell-group {
  margin: 14px 0 24px;
}
</style>
