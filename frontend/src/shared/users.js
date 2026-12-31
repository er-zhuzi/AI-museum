// 游客账号、积分和邀请码。规则和扣费都在后端
import { computed } from 'vue'
import { api } from './api'
import { store } from './store'
import { POINTS_PER_YUAN, walletChanged } from './wallet'

// 只用于界面文字，实际数值以后端为准
export const REWARDS = { register: 10, signIn: 5, invite: 5 }
export const QUESTION_COST = 5
export const RECHARGE_AMOUNTS = [0.1, 0.5, 1]

export const currentUser = computed(() => (store.token ? store.user : null))

// 请求当前游客的接口，返回的字段并入个人信息。等待期间换了账号就不并入
async function updateMe(path, options) {
  const { token } = store
  const result = await api(path, { as: 'visitor', ...options })
  if (store.token === token) store.user = { ...store.user, ...result }
  return result
}

export async function loadProfile() {
  if (store.token) await updateMe('/api/me')
}

// 首次登录即注册，返回提示文字
export async function login(phone, code) {
  const { token, name, points, isManager, registered } = await api('/api/auth/login', {
    method: 'POST',
    body: { phone, code },
  })
  Object.assign(store, { token, user: { name, points, isManager } })
  // 这次取不到的话，个人中心会再取一次
  await loadProfile().catch(() => {})
  if (!registered) return '登录成功'
  return points ? `注册成功，积分 +${points}` : '注册成功'
}

export async function signIn() {
  await loadProfile()
  const before = store.user.points
  const { points } = await updateMe('/api/me/sign-in', { method: 'POST' })
  store.user.signedToday = true
  // 钱包余额不足时记了签到，但不发积分
  return points > before ? `签到成功，积分 +${REWARDS.signIn}` : '签到成功，积分暂时无法发放'
}

export const redeemCode = code => updateMe('/api/me/invite/redeem', { method: 'POST', body: { code } })

export const rename = name => updateMe('/api/me/name', { method: 'PUT', body: { name } })

export function uploadAvatar(image) {
  const body = new FormData()
  body.append('file', image, 'avatar.jpg')
  return updateMe('/api/me/avatar', { method: 'POST', body })
}

// 游客自己花钱买积分，和博物馆钱包无关。返回到账的积分
export async function buyPoints(amount, channel) {
  await updateMe('/api/me/points/recharge', { method: 'POST', body: { amount, channel } })
  return Math.round(amount * POINTS_PER_YUAN)
}

// 管理员给游客添加积分，从钱包扣相应金额。返回扣款后的余额和游客名字
export async function grantPoints(phone, points) {
  const result = await api('/api/admin/points/grant', { as: 'admin', method: 'POST', body: { phone, points } })
  walletChanged.value++
  return result
}
