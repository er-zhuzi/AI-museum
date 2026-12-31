import { reactive, watch } from 'vue'
import { api } from './api'

// 数据结构有变化时换个名字，浏览器里的旧数据自动作废
const KEY = 'museum-demo-v4'

// 业务数据都在后端，这里只保存登录状态
// token、user 是游客端的登录；adminToken、admin 是管理端的
const empty = { token: '', user: null, adminToken: '', admin: '' }

function load() {
  try {
    return JSON.parse(localStorage.getItem(KEY)) ?? {}
  } catch {
    return {}
  }
}

export const store = reactive({ ...empty, ...load() })

watch(
  store,
  value => {
    try {
      localStorage.setItem(KEY, JSON.stringify(value))
    } catch {
      // 存不下只影响刷新后保持登录
    }
  },
  { deep: true },
)

const sync = () => Object.assign(store, { ...empty, ...load() })

// 同一浏览器开多个标签页时，登录状态保持一致
window.addEventListener('storage', event => {
  if (event.key !== KEY) return
  // 被删掉说明重置了演示数据，页面上的旧内容要整页刷新
  if (event.newValue) sync()
  else window.location.reload()
})
// 从前进后退缓存恢复的页面收不到上面的事件
window.addEventListener('pageshow', event => event.persisted && sync())

export const logoutVisitor = () => Object.assign(store, { token: '', user: null })
export const logoutAdmin = () => Object.assign(store, { adminToken: '', admin: '' })

// 重置后原来的账号都不在了，两端一起退出
export async function resetDemo() {
  await api('/api/admin/demo/reset', { as: 'admin', method: 'POST' })
  localStorage.removeItem(KEY)
  window.location.reload()
}
