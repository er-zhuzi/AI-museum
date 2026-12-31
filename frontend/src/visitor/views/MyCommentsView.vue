<script setup>
import { watch } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '@/shared/api'
import { store } from '@/shared/store'
import { currentUser as user } from '@/shared/users'
import { useRemote } from '@/shared/utils'
import { useLongPressDelete } from '../comments'
import { fail, goBack } from '../nav'

const router = useRouter()
if (!user.value) router.replace('/me')

// 接口 21 返回的都是自己的评论
const {
  data: mine,
  loading,
  reload,
} = useRemote(
  async () => {
    if (!store.token) return []
    const { items } = await api('/api/me/comments', { as: 'visitor' })
    return items.map(comment => ({ ...comment, mine: true }))
  },
  [],
  fail,
)
watch(
  () => store.token,
  token => (token ? reload() : router.replace('/me')),
)
const pressEvents = useLongPressDelete(removed => (mine.value = mine.value.filter(c => c.id !== removed.id)))
</script>

<template>
  <div class="view">
    <van-nav-bar title="我的评论" left-arrow @click-left="goBack(router, '/me')" />
    <div class="scroll">
      <button v-for="comment in mine" :key="comment.id" v-on="pressEvents(comment, () => router.push(`/exhibit/${comment.exhibitId}`))">
        <strong>{{ comment.exhibitName }}</strong>
        <span>{{ comment.content }}</span>
        <time>{{ comment.createdAt }}</time>
      </button>
      <van-empty v-if="!loading && !mine.length" description="还没有发表过评论" />
    </div>
  </div>
</template>

<style scoped>
button {
  display: flex;
  flex-direction: column;
  gap: 8px;
  width: 100%;
  margin-top: 12px;
  padding: 14px;
  border: 1px solid var(--line);
  border-radius: 14px;
  text-align: left;
  background: var(--card);
  user-select: none;
  -webkit-touch-callout: none;
}

strong {
  font-family: var(--serif);
}

span {
  font-size: 14px;
  line-height: 1.6;
}

time {
  color: var(--muted);
  font-size: 11px;
}
</style>
