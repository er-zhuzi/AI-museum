<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { contextExhibit } from '@/shared/ai'
import { QUESTION_COST } from '@/shared/users'
import { chat, send } from '../chat'
import InputBar from './InputBar.vue'

const list = ref(null)

const quickQuestions = computed(() =>
  contextExhibit(chat.messages, chat.exhibits)
    ? ['它是什么年代的？', '它是在哪里发现的？', '给小朋友讲个故事']
    : ['有什么必看的藏品？', '介绍一下四羊方尊'],
)

function submit() {
  if (chat.busy) return
  send(chat.draft)
  chat.draft = ''
}

watch(
  () => [chat.open, chat.messages.at(-1)?.text],
  () => nextTick(() => list.value && (list.value.scrollTop = list.value.scrollHeight)),
)
</script>

<template>
  <van-popup v-model:show="chat.open" position="bottom" round :style="{ height: '74%' }">
    <div class="chat">
      <header>
        <div>
          <strong>AI讲解员</strong>
          <small>每次提问消耗 {{ QUESTION_COST }} 积分</small>
        </div>
        <van-icon name="cross" @click="chat.open = false" />
      </header>

      <div ref="list" class="messages">
        <div v-for="(message, i) in chat.messages" :key="i" class="message" :class="message.role">
          <p>{{ message.text || '正在思考…' }}</p>
        </div>
      </div>

      <div class="quick">
        <button v-for="question in quickQuestions" :key="question" @click="chat.draft = question">{{ question }}</button>
      </div>

      <InputBar v-model="chat.draft" class="footer" placeholder="问点什么…" :disabled="chat.busy" @send="submit" />
    </div>
  </van-popup>
</template>

<style scoped>
.chat {
  display: flex;
  flex-direction: column;
  height: 100%;
  background: var(--paper);
}

header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 16px 18px;
  font-family: var(--serif);
  font-size: 17px;
  border-bottom: 1px solid var(--line);
}

header small {
  margin-left: 8px;
  color: var(--muted);
  font-size: 12px;
}

.messages {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 14px;
}

.message {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  margin-bottom: 12px;
}

.message p {
  max-width: 82%;
  margin: 0;
  padding: 10px 13px;
  border-radius: 4px 16px 16px 16px;
  background: var(--card);
  font-size: 14px;
  line-height: 1.7;
  white-space: pre-wrap;
}

.message.user {
  align-items: flex-end;
}

.message.user p {
  border-radius: 16px 4px 16px 16px;
  color: #fff;
  background: var(--red);
}

.quick {
  display: flex;
  gap: 8px;
  overflow-x: auto;
  padding: 0 14px 10px;
  scrollbar-width: none;
}

.quick button {
  flex: none;
  padding: 6px 12px;
  border: 1px solid var(--gold);
  border-radius: 16px;
  color: #7a5f34;
  font-size: 12px;
  background: transparent;
}

.footer {
  padding: 10px 14px 18px;
  border-top: 1px solid var(--line);
}
</style>
