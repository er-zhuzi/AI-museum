<script setup>
import { useRouter } from 'vue-router'
import { closeToast, showLoadingToast, showToast } from 'vant'
import { fail, openExhibit } from '../nav'
import { inWechat, prepareScan, scanQrCode } from '../wechat'

const keyword = defineModel({ type: String, default: '' })
defineProps({
  placeholder: { type: String, default: '搜索' },
  scan: { type: Boolean, default: true },
})

const router = useRouter()

async function startScan() {
  if (!inWechat()) return showToast('请在微信中打开本页面后扫码')
  try {
    showLoadingToast({ forbidClick: true, duration: 0 })
    await prepareScan()
    closeToast()
    const text = await scanQrCode()
    if (text === null) return
    // 只取二维码里的藏品编号，换过访问地址的旧二维码也能识别
    const id = text.match(/#\/exhibit\/([^/?]+)/)?.[1]
    if (id) openExhibit(router, id)
    else showToast('这不是本馆的藏品二维码')
  } catch (error) {
    fail(error)
  }
}
</script>

<template>
  <div class="bar">
    <van-search v-model="keyword" shape="round" :placeholder="placeholder" />
    <button v-if="scan" class="scan" aria-label="扫二维码" @click="startScan">
      <van-icon name="scan" />
    </button>
  </div>
</template>

<style scoped>
.bar {
  display: flex;
  align-items: center;
  padding: 0 14px 0 4px;
}

.van-search {
  flex: 1;
  background: transparent;
}

.scan {
  flex: none;
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  border: 1px solid var(--gold);
  border-radius: 50%;
  color: var(--red);
  font-size: 20px;
  background: var(--card);
}

.bar:not(:has(.scan)) {
  padding-right: 4px;
}
</style>
