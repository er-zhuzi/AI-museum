import { showConfirmDialog, showToast } from 'vant'
import { currentUser } from '@/shared/users'

export const fail = error => showToast(error.message)

export function goBack(router, fallback = '/') {
  if (window.history.state?.back) router.back()
  else router.replace(fallback)
}

// 只有点藏品卡片或扫码进入才算一次点击量，返回和刷新不算
let clicked = ''

export function openExhibit(router, id) {
  clicked = id
  router.push(`/exhibit/${id}`)
}

export function takeClick(id) {
  const hit = clicked === id
  clicked = ''
  return hit
}

export async function requireLogin(router) {
  if (currentUser.value) return true
  try {
    await showConfirmDialog({ title: '请先登录', message: '该功能需要登录后使用', confirmButtonText: '去登录' })
    router.push('/login')
  } catch {
    // 用户取消
  }
  return false
}
