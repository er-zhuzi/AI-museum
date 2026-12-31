<script setup>
import { ElMessage } from 'element-plus'
import { api, ApiError } from '@/shared/api'
import { readImage } from '@/shared/utils'

const image = defineModel({ type: String, default: '' })
const uploading = defineModel('uploading', { type: Boolean })
defineProps({
  hint: { type: String, default: '点击上传图片' },
})

// 选好图片就压缩上传（接口 31），表单里只保存返回的地址
async function pick(event) {
  const [file] = event.target.files
  event.target.value = ''
  if (!file) return
  uploading.value = true
  try {
    const body = new FormData()
    body.append('file', await readImage(file), 'image.jpg')
    image.value = (await api('/api/admin/uploads', { as: 'admin', method: 'POST', body })).url
  } catch (error) {
    ElMessage.error(error instanceof ApiError ? error.message : '无法读取这张图片')
  } finally {
    uploading.value = false
  }
}
</script>

<template>
  <label class="picker">
    <span v-if="uploading">上传中…</span>
    <template v-else-if="image">
      <img :src="image" alt="" />
      <em>点击更换图片</em>
    </template>
    <span v-else>{{ hint }}</span>
    <input type="file" accept="image/*" hidden :disabled="uploading" @change="pick" />
  </label>
</template>

<style scoped>
.picker {
  position: relative;
  display: grid;
  place-items: center;
  width: 100%;
  height: 180px;
  margin-bottom: 18px;
  overflow: hidden;
  border: 1px dashed #c8c4bd;
  border-radius: 10px;
  color: #909399;
  font-size: 13px;
  background: #f7f5f1;
  cursor: pointer;
}

img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: contain;
}

em {
  position: absolute;
  inset: auto 0 0;
  padding: 4px;
  color: #fff;
  font-size: 12px;
  font-style: normal;
  text-align: center;
  background: rgba(35, 27, 22, 0.65);
}
</style>
