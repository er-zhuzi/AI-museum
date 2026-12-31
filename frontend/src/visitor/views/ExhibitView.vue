<script setup>
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showToast } from 'vant'
import { api } from '@/shared/api'
import { getExhibit, imageOf, STYLES } from '@/shared/catalog'
import { store } from '@/shared/store'
import { currentUser as user, loadProfile } from '@/shared/users'
import { useRemote } from '@/shared/utils'
import BackButton from '../components/BackButton.vue'
import InputBar from '../components/InputBar.vue'
import { useLongPressDelete } from '../comments'
import { fail, requireLogin, takeClick } from '../nav'

const route = useRoute()
const router = useRouter()
const { id } = route.params

// 手机扫二维码打开时地址带 scan 标记，用掉后去掉，刷新就不会重复计数
const scanned = 'scan' in route.query
const visit = takeClick(id) || scanned
if (scanned) router.replace(`/exhibit/${id}`)
// 后台刚设置的管理者身份，进页面时就生效
loadProfile().catch(fail)

const { data: item } = useRemote(
  () => getExhibit(id, visit),
  null,
  error => (error.status === 404 ? router.replace('/') : fail(error)),
)

const commentsPath = `/api/exhibits/${encodeURIComponent(id)}/comments`
// 带上令牌，后端才能标出哪些评论是自己的
const { data: comments, reload } = useRemote(async () => (await api(commentsPath, { as: 'visitor' })).items, [], fail)
watch(() => store.token, reload)

const draft = ref('')
const posting = ref(false)
const pressEvents = useLongPressDelete(removed => (comments.value = comments.value.filter(c => c.id !== removed.id)))

async function post() {
  const content = draft.value.trim()
  if (!content) return showToast('请输入评论内容')
  if (posting.value) return
  posting.value = true
  try {
    comments.value.unshift(await api(commentsPath, { as: 'visitor', method: 'POST', body: { content } }))
    draft.value = ''
    showToast('评论已发布')
  } catch (error) {
    fail(error)
  } finally {
    posting.value = false
  }
}
</script>

<template>
  <div v-if="item" class="view">
    <BackButton />
    <div class="scroll">
      <figure class="hero">
        <img :src="imageOf(item)" :alt="item.name" />
      </figure>
      <h2>{{ item.name }}</h2>

      <div class="styles">
        <button v-for="style in STYLES" :key="style.key" @click="router.push(`/exhibit/${item.id}/${style.key}`)">
          <van-icon name="play-circle-o" />
          <span>{{ style.label }}</span>
          <van-icon name="arrow" class="more" />
        </button>
      </div>

      <section>
        <h3>评论区 <small>{{ comments.length }}</small></h3>
        <InputBar v-if="user" v-model="draft" :maxlength="200" :disabled="posting" placeholder="写下你的感受" @send="post" />
        <button v-else class="login-tip" @click="requireLogin(router)">登录后发表评论</button>
        <p v-if="!comments.length" class="none">还没有评论，来说两句吧</p>
        <ul>
          <li v-for="comment in comments" :key="comment.id" v-on="pressEvents(comment)">
            <div>
              <strong>{{ comment.userName }}</strong>
              <time>{{ comment.createdAt }}</time>
            </div>
            <p>{{ comment.content }}</p>
          </li>
        </ul>
      </section>
    </div>
  </div>
</template>

<style scoped>
.scroll {
  padding-top: 0;
}

h2 {
  margin: 14px 0 16px;
  font-size: 22px;
}

.styles {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.styles button {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 14px 16px;
  border: 1px solid var(--gold);
  border-radius: 14px;
  font-size: 16px;
  background: var(--card);
}

.styles .van-icon {
  color: var(--red);
  font-size: 22px;
}

.styles .more {
  margin-left: auto;
  color: var(--muted);
  font-size: 14px;
}

section {
  margin-top: 24px;
  border-top: 1px solid var(--line);
}

h3 small {
  color: var(--muted);
  font-weight: normal;
}

.login-tip {
  width: 100%;
  padding: 10px;
  border: 1px dashed var(--gold);
  border-radius: 20px;
  color: var(--muted);
  font-size: 13px;
  background: none;
}

.none {
  color: var(--muted);
  font-size: 13px;
  text-align: center;
}

ul {
  margin: 8px 0;
  padding: 0;
  list-style: none;
}

li {
  padding: 12px 0;
  border-bottom: 1px solid var(--line);
  user-select: none;
  -webkit-touch-callout: none;
}

li div {
  display: flex;
  justify-content: space-between;
  font-size: 13px;
}

time {
  color: var(--muted);
  font-size: 11px;
}

li p {
  margin: 6px 0 0;
  font-size: 14px;
  line-height: 1.6;
}
</style>
