import { reactive, watch } from 'vue'
import { askGuide } from '@/shared/ai'
import { searchExhibits } from '@/shared/catalog'
import { store } from '@/shared/store'

export const chat = reactive({ open: false, busy: false, messages: [], draft: '', exhibits: [] })
let request

// 对话只属于当前账号：退出登录或换账号（包括在别的标签页里）立即清空
watch(
  () => store.token,
  () => {
    request?.abort()
    Object.assign(chat, { open: false, busy: false, messages: [], draft: '' })
  },
)

function show() {
  chat.open = true
  // 常问问题按钮按对话里提到的藏品切换
  searchExhibits('')
    .then(items => (chat.exhibits = items))
    .catch(() => {})
}

export function openChat() {
  if (!chat.messages.length) chat.messages.push({ role: 'ai', text: '你好，我是 AI 讲解员。想了解哪件藏品？' })
  show()
}

export function openExhibitChat(exhibit) {
  const text = `我看到你正在看「${exhibit.name}」，想了解些什么？`
  if (chat.messages.at(-1)?.text !== text) chat.messages.push({ role: 'ai', text })
  show()
}

export async function send(question) {
  if (!question.trim() || chat.busy) return
  const { messages } = chat
  // 失败提示不是 AI 说过的话，不带给模型
  const history = messages.filter(m => !m.failed).map(({ role, text }) => ({ role, text }))
  const reply = reactive({ role: 'ai', text: '', failed: false })
  messages.push({ role: 'user', text: question }, reply)
  chat.busy = true
  request = new AbortController()
  try {
    for await (const piece of askGuide(question, history, request.signal)) reply.text += piece
  } catch (error) {
    const hint = error.code === 'POINTS_NOT_ENOUGH' ? '。可以到「积分管理」签到或兑换邀请码。' : ''
    reply.text += (reply.text ? '\n\n' : '') + error.message + hint
    reply.failed = true
  } finally {
    // 换账号后对话已经换成新的，不要改它的状态
    if (chat.messages === messages) chat.busy = false
  }
}
