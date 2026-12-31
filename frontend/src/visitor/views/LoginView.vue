<script setup>
import { onBeforeUnmount, ref } from 'vue'
import { useRouter } from 'vue-router'
import { showDialog, showToast } from 'vant'
import { api } from '@/shared/api'
import { login } from '@/shared/users'
import BackButton from '../components/BackButton.vue'
import { fail, goBack } from '../nav'

const AGREE_FIRST = '请先阅读并同意《隐私说明》'
const PRIVACY = `本应用会收集和使用：

1. 手机号：用于登录；发验证码短信时会提供给阿里云。页面和账单里只显示 138****3721 这样的号码。默认昵称带手机号后 4 位，可以修改。
2. 你填写或上传的内容：昵称、头像、评论、反馈和联系方式。
3. 使用记录：浏览的藏品、签到、积分和邀请记录。
4. 向 AI 讲解员提的问题：发给 DeepSeek 生成回答。

这些信息只用于提供本应用的功能。需要更正或删除，请在“我要反馈”里告诉我们。`

const router = useRouter()
const phone = ref('')
const code = ref('')
const agreed = ref(false)
const countdown = ref(0)
const sending = ref(false)
const submitting = ref(false)
let timer

const validPhone = () => /^1\d{10}$/.test(phone.value)

const showPrivacy = () => showDialog({ title: '隐私说明', message: PRIVACY, messageAlign: 'left' })

async function sendCode() {
  if (!validPhone()) return showToast('请输入正确的手机号')
  if (!agreed.value) return showToast(AGREE_FIRST)
  sending.value = true
  let result
  try {
    result = await api('/api/auth/send-code', { method: 'POST', body: { phone: phone.value } })
  } catch (error) {
    return fail(error)
  } finally {
    sending.value = false
  }
  countdown.value = 60
  clearInterval(timer)
  timer = setInterval(() => --countdown.value || clearInterval(timer), 1000)
  // 只有演示模式的后端会返回验证码
  if (!result.demoCode) return showToast('验证码已发送')
  code.value = result.demoCode
  showToast('演示环境：验证码已自动填入')
}

async function submit() {
  if (!validPhone()) return showToast('请输入正确的手机号')
  if (!agreed.value) return showToast(AGREE_FIRST)
  if (!/^\d{6}$/.test(code.value)) return showToast('请输入 6 位验证码')
  if (submitting.value) return
  submitting.value = true
  try {
    showToast(await login(phone.value, code.value))
    goBack(router, '/me')
  } catch (error) {
    fail(error)
  } finally {
    submitting.value = false
  }
}

onBeforeUnmount(() => clearInterval(timer))
</script>

<template>
  <div class="view">
    <BackButton />
    <div class="scroll">
      <h1>欢迎来到<br />听得见的博物馆</h1>
      <p>未注册的手机号验证后自动创建账号</p>
      <van-field v-model="phone" type="tel" maxlength="11" placeholder="手机号" left-icon="phone-o" />
      <van-field v-model="code" type="digit" maxlength="6" placeholder="验证码" left-icon="shield-o" @keydown.enter="submit">
        <template #button>
          <van-button size="small" type="primary" plain :disabled="sending || countdown > 0" @click="sendCode">
            {{ countdown ? `${countdown}s 后重发` : '获取验证码' }}
          </van-button>
        </template>
      </van-field>
      <van-checkbox v-model="agreed" class="agree" shape="square" icon-size="16px">
        我已阅读并同意<a @click.stop="showPrivacy">《隐私说明》</a>
      </van-checkbox>
      <van-button class="submit" type="primary" block round :loading="submitting" @click="submit">登录</van-button>
    </div>
  </div>
</template>

<style scoped>
.scroll {
  padding: 80px 24px;
}

h1 {
  font-size: 26px;
  line-height: 1.5;
}

p {
  color: var(--muted);
  font-size: 13px;
}

.van-field {
  align-items: center;
  margin-top: 14px;
  border: 1px solid var(--line);
  border-radius: 12px;
}

.van-field::after {
  display: none;
}

.agree {
  margin-top: 18px;
  font-size: 13px;
}

.agree a {
  color: var(--red);
}

.submit {
  margin-top: 18px;
}
</style>
