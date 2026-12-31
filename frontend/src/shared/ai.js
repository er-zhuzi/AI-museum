// AI 功能。对话和生成讲解都由后端调用云端大模型
import { api, apiFetch } from './api'
import { store } from './store'

const FAILED = 'AI 暂时无法回答，本次不扣积分'

// 常问问题按钮要知道对话里提到过哪件藏品，从最近的消息往前找
export function contextExhibit(messages, exhibits) {
  for (const { text } of [...messages].reverse()) {
    const item = exhibits.find(e => text.includes(e.name))
    if (item) return item
  }
  return null
}

// 向 AI 讲解员提问（接口 12），逐段返回回答。回答完整后更新积分，失败时抛出原因
export async function* askGuide(question, history, signal) {
  const { token } = store
  const response = await apiFetch('/api/ai/chat', {
    as: 'visitor',
    method: 'POST',
    body: { question, history },
    signal,
  })
  const reader = response.body.pipeThrough(new TextDecoderStream()).getReader()
  let buffer = ''
  let event = ''
  for (;;) {
    const { value, done } = await reader.read().catch(error => {
      throw error.name === 'AbortError' ? error : new Error(FAILED)
    })
    if (done) break
    const lines = (buffer + value).split('\n')
    buffer = lines.pop()
    for (const line of lines) {
      if (line.startsWith('event:')) event = line.slice(6).trim()
      if (!line.startsWith('data:')) continue
      const data = JSON.parse(line.slice(5))
      if (event === 'delta') yield data.text
      if (event === 'error') throw new Error(data.message)
      if (event === 'done') {
        if (store.token === token) store.user.points = data.points
        return
      }
    }
  }
  // 没收到结束事件，连接中途断了
  throw new Error(FAILED)
}

// 根据普通讲解生成一段讲解（接口 30），style 是 'kids'（少儿）或 'en'（英语）
export async function generateGuide(style, { name, guideNormal }) {
  const { guide } = await api('/api/admin/exhibits/ai-guides', {
    as: 'admin',
    method: 'POST',
    body: { name, guideNormal, style },
  })
  return guide
}
