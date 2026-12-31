// 长按评论删除：普通游客只能删自己的，管理者能删任何人的
import { onBeforeUnmount } from 'vue'
import { showConfirmDialog, showToast } from 'vant'
import { api } from '@/shared/api'
import { currentUser } from '@/shared/users'
import { fail } from './nav'

const canDelete = comment => {
  const user = currentUser.value
  return !!user && (user.isManager || comment.mine)
}

async function remove(comment, onRemoved) {
  try {
    await showConfirmDialog({
      title: '删除评论',
      message: comment.mine ? '确定删除这条评论吗？' : `确定删除 ${comment.userName} 的这条评论吗？`,
      confirmButtonText: '删除',
    })
  } catch {
    return
  }
  try {
    await api(`/api/comments/${comment.id}`, { as: 'visitor', method: 'DELETE' })
  } catch (error) {
    return fail(error)
  }
  onRemoved(comment)
  showToast('已删除')
}

// onRemoved 负责把评论从页面列表里去掉。
// 返回的函数生成评论元素要绑定的事件，长按后紧接着的那次点击会被忽略
export function useLongPressDelete(onRemoved) {
  let timer
  let pressed = false
  const cancel = () => clearTimeout(timer)
  onBeforeUnmount(cancel)

  return (comment, onClick) => ({
    pointerdown: () => {
      cancel()
      pressed = false
      if (!canDelete(comment)) return
      timer = setTimeout(() => {
        pressed = true
        remove(comment, onRemoved)
      }, 600)
    },
    pointerup: cancel,
    pointerleave: cancel,
    pointercancel: cancel,
    // 手机长按默认弹出系统菜单
    contextmenu: event => canDelete(comment) && event.preventDefault(),
    click: () => !pressed && onClick?.(),
  })
}
