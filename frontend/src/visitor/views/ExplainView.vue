<script setup>
import { computed, onBeforeUnmount, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showToast } from 'vant'
import { getExhibit, imageOf, STYLES } from '@/shared/catalog'
import { useRemote } from '@/shared/utils'
import BackButton from '../components/BackButton.vue'
import { openExhibitChat } from '../chat'
import { fail, requireLogin } from '../nav'

const route = useRoute()
const router = useRouter()
const style = STYLES.find(s => s.key === route.params.style)
const { data: item } = useRemote(
  () => getExhibit(route.params.id),
  null,
  error => (error.status === 404 ? router.replace('/') : fail(error)),
)

// 按句朗读，方便高亮当前句子。分句规则要和后端 SpeechService 一致，语音按句子序号取
const sentences = computed(() => item.value?.[style.field].split(/(?<=[。！？])|(?<=[.!?]\s)/) ?? [])
const current = ref(-1)

// 语音由后端合成、用普通音频播放，因为安卓微信的内置浏览器没有网页自带的朗读功能。
// 全程用同一个播放器：点击时用它播过，手机浏览器才允许它接着自动播下一句
const player = new Audio()
const speechUrl = i => `/api/exhibits/${encodeURIComponent(route.params.id)}/speech/${style.key}/${i}`
// 从第 from 句起第一个有字可读的句子，没有时返回 -1
const readableFrom = from => sentences.value.findIndex((sentence, i) => i >= from && /[\p{L}\p{N}]/u.test(sentence))

function stop() {
  current.value = -1
  player.pause()
}

function readFailed() {
  if (current.value < 0) return
  stop()
  showToast('朗读失败，请稍后再试')
}

function play(from) {
  const i = readableFrom(from)
  if (i < 0) return stop()
  current.value = i
  player.src = speechUrl(i)
  // 还没出声就点了停止会报 AbortError，不算失败
  player.play().catch(error => error.name === 'AbortError' || readFailed())
}

// 播这一句时让后端先合成下一句，两句之间不用等
player.onplaying = () => {
  const next = readableFrom(current.value + 1)
  if (next >= 0) fetch(speechUrl(next), { method: 'HEAD' }).catch(() => {})
}
player.onended = () => current.value >= 0 && play(current.value + 1)
player.onerror = readFailed

function toggleRead() {
  if (current.value >= 0) return stop()
  play(0)
}

async function askAi() {
  if (!(await requireLogin(router))) return
  stop()
  openExhibitChat(item.value)
}

onBeforeUnmount(stop)
</script>

<template>
  <div v-if="item" class="view">
    <BackButton />
    <div class="scroll">
      <figure class="hero">
        <img :src="imageOf(item)" :alt="item.name" />
      </figure>
      <article>
        <h2>{{ item.name }}</h2>
        <span class="tag">{{ style.label }}</span>
        <p :lang="style.lang">
          <span v-for="(sentence, i) in sentences" :key="i" :class="{ on: i === current }">{{ sentence }}</span>
        </p>
        <div class="actions">
          <button :class="{ active: current >= 0 }" @click="toggleRead">
            <i><van-icon :name="current >= 0 ? 'stop-circle-o' : 'volume-o'" /></i>
            {{ current >= 0 ? '停止' : '朗读' }}
          </button>
          <button @click="askAi">
            <i><van-icon name="chat-o" /></i>
            一键问AI
          </button>
        </div>
      </article>
    </div>
  </div>
</template>

<style scoped>
.scroll {
  padding-top: 0;
}

.hero {
  height: 260px;
}

article {
  position: relative;
  margin-top: -18px;
  padding: 18px;
  border: 1px solid var(--line);
  border-radius: 18px;
  background: var(--card);
  box-shadow: 0 8px 24px rgba(92, 64, 32, 0.1);
}

h2 {
  margin: 0 0 8px;
  font-size: 20px;
}

.tag {
  display: inline-block;
  padding: 2px 10px;
  border-radius: 10px;
  color: var(--red);
  font-size: 12px;
  background: rgba(158, 43, 37, 0.09);
}

p {
  font-size: 15px;
  line-height: 2;
  text-align: justify;
}

p span.on {
  border-radius: 3px;
  background: #f6dfa6;
}

p:lang(en) {
  line-height: 1.75;
  text-align: left;
}

.actions {
  display: flex;
  justify-content: center;
  gap: 56px;
  padding-top: 12px;
  border-top: 1px dashed var(--line);
}

.actions button {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding: 0;
  border: 0;
  font-size: 12px;
  background: none;
}

.actions i {
  display: grid;
  place-items: center;
  width: 50px;
  height: 50px;
  border: 1px solid var(--gold);
  border-radius: 50%;
  color: var(--red);
  font-size: 24px;
}

.actions .active i {
  color: #fff;
  background: var(--red);
}
</style>
