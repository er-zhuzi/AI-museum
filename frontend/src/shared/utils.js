import { ref } from 'vue'

// 从后端加载数据。reload() 重新请求，同时有多个请求时只采用最后一次的结果
export function useRemote(fetcher, initial, onError) {
  const data = ref(initial)
  const loading = ref(false)
  let latest = 0

  async function reload() {
    const id = ++latest
    loading.value = true
    try {
      const result = await fetcher()
      if (id === latest) data.value = result
    } catch (error) {
      if (id === latest) onError(error)
    } finally {
      if (id === latest) loading.value = false
    }
  }

  reload()
  return { data, loading, reload }
}

// 上传前先缩小压缩
export async function readImage(file, max = 900) {
  const bitmap = await createImageBitmap(file)
  const scale = Math.min(1, max / Math.max(bitmap.width, bitmap.height))
  const canvas = document.createElement('canvas')
  canvas.width = Math.round(bitmap.width * scale)
  canvas.height = Math.round(bitmap.height * scale)
  const context = canvas.getContext('2d')
  context.fillStyle = '#fff'
  context.fillRect(0, 0, canvas.width, canvas.height)
  context.drawImage(bitmap, 0, 0, canvas.width, canvas.height)
  return new Promise((resolve, reject) =>
    canvas.toBlob(blob => (blob ? resolve(blob) : reject(new Error('图片压缩失败'))), 'image/jpeg', 0.82),
  )
}
