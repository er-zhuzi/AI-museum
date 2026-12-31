import { ElMessage, ElMessageBox } from 'element-plus'

export const fail = error => ElMessage.error(error.message)

// 确认弹窗：点确定返回 true，取消或关闭返回 false
export const confirmAction = (message, title, options) =>
  ElMessageBox.confirm(message, title, { cancelButtonText: '取消', ...options }).then(
    () => true,
    () => false,
  )
