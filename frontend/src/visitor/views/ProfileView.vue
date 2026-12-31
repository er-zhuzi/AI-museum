<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { showConfirmDialog, showToast } from 'vant'
import { logoutVisitor } from '@/shared/store'
import { currentUser as user, loadProfile, rename, uploadAvatar } from '@/shared/users'
import { readImage } from '@/shared/utils'
import { fail, requireLogin } from '../nav'

// 门票预约由外部系统负责，这里只做跳转
const BOOKING_URL = 'https://www.chnmuseum.cn/'

const router = useRouter()
loadProfile().catch(fail)

const editing = ref(false)
const draft = ref('')

function editName() {
  draft.value = user.value.name
  editing.value = true
}

// 名字为空或保存失败时不关闭弹窗
async function beforeClose(action) {
  if (action !== 'confirm') return true
  const name = draft.value.trim()
  if (!name) {
    showToast('用户名不能为空')
    return false
  }
  try {
    await rename(name)
    return true
  } catch (error) {
    fail(error)
    return false
  }
}

async function pickAvatar(event) {
  const [file] = event.target.files
  event.target.value = ''
  if (!file) return
  let image
  try {
    image = await readImage(file, 240)
  } catch {
    return showToast('无法读取这张图片')
  }
  await uploadAvatar(image).catch(fail)
}

async function book() {
  try {
    await showConfirmDialog({ title: '门票预约', message: '即将跳转到中国国家博物馆官方网站预约门票', confirmButtonText: '前往' })
    window.open(BOOKING_URL, '_blank')
  } catch {
    // 用户取消
  }
}

async function openPrivate(path) {
  if (await requireLogin(router)) router.push(path)
}

function logout() {
  logoutVisitor()
  showToast('已退出登录')
}
</script>

<template>
  <div class="view">
    <div class="scroll">
      <header @click="!user && router.push('/login')">
        <label v-if="user" class="avatar" aria-label="更换头像">
          <img v-if="user.avatarUrl" :src="user.avatarUrl" alt="头像" />
          <span v-else>{{ user.name.slice(-4) }}</span>
          <i><van-icon name="photograph" /></i>
          <input type="file" accept="image/*" hidden @change="pickAvatar" />
        </label>
        <div v-else class="avatar">
          <van-icon name="user-o" />
        </div>
        <div>
          <h2 v-if="user">
            <button aria-label="修改用户名" @click="editName">{{ user.name }} <van-icon name="edit" /></button>
            <em v-if="user.isManager">管理员</em>
          </h2>
          <h2 v-else>点击登录</h2>
          <p v-if="user">{{ user.maskedPhone }} · 积分 {{ user.points }}</p>
          <p v-else>登录后可评论、使用 AI 讲解</p>
        </div>
      </header>

      <van-cell-group inset>
        <van-cell title="门票预约" icon="coupon-o" size="large" is-link @click="book" />
        <van-cell title="我的评论" icon="comment-o" size="large" is-link @click="openPrivate('/me/comments')" />
        <van-cell title="积分管理" icon="gift-o" size="large" is-link @click="openPrivate('/me/promote')" />
        <van-cell title="我要反馈" icon="edit" size="large" is-link @click="router.push('/me/feedback')" />
      </van-cell-group>

      <van-button v-if="user" class="logout" block round plain type="primary" @click="logout">退出登录</van-button>
    </div>

    <van-dialog v-model:show="editing" title="修改用户名" show-cancel-button :before-close="beforeClose">
      <van-field v-model="draft" maxlength="12" placeholder="请输入用户名" />
    </van-dialog>
  </div>
</template>

<style scoped>
header {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 26px 8px;
}

.avatar {
  position: relative;
  flex: none;
  display: grid;
  place-items: center;
  width: 68px;
  height: 68px;
  overflow: hidden;
  border: 2px solid #f1d9a7;
  border-radius: 50%;
  color: #fff6e3;
  font-size: 26px;
  background: linear-gradient(145deg, #b4362d, #7d1d19);
}

.avatar span {
  font-size: 16px;
}

.avatar img {
  width: 100%;
  height: 100%;
  border-radius: 50%;
  object-fit: cover;
}

.avatar i {
  position: absolute;
  right: 0;
  bottom: 0;
  left: 0;
  display: grid;
  place-items: center;
  height: 22px;
  color: #fff6e3;
  font-size: 13px;
  background: rgba(40, 8, 6, 0.42);
}

label.avatar {
  cursor: pointer;
}

h2 {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 0 0 6px;
  font-size: 20px;
}

h2 button {
  padding: 0;
  border: 0;
  font-weight: inherit;
  background: none;
}

h2 button .van-icon {
  color: var(--muted);
  font-size: 15px;
}

h2 em {
  padding: 2px 8px;
  border-radius: 10px;
  color: var(--red);
  font-size: 12px;
  font-style: normal;
  white-space: nowrap;
  background: rgba(158, 43, 37, 0.09);
}

header p {
  margin: 0;
  color: var(--muted);
  font-size: 13px;
}

.van-cell-group {
  margin: 0;
}

.logout {
  margin-top: 28px;
}
</style>
