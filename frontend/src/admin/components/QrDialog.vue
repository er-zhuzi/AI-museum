<script setup>
import { computed, ref, watch } from 'vue'
import QRCode from 'qrcode'

const open = defineModel({ type: Boolean })
const props = defineProps({ item: { type: Object, default: null } })

// 手机访问不了 localhost 和本地文件，这两种情况换成电脑的局域网地址
function baseUrl() {
  const { protocol, hostname, port, origin, pathname } = window.location
  const isWeb = protocol.startsWith('http')
  if (isWeb && !['localhost', '127.0.0.1'].includes(hostname)) return origin + pathname
  return `http://${__LAN_IP__ || 'localhost'}:${isWeb ? port : 5173}/`
}

const image = ref('')
// scan 标记让藏品页知道是扫码进来的，记一次点击量
const url = computed(() => (props.item ? `${baseUrl()}#/exhibit/${props.item.id}?scan=1` : ''))

watch(url, async value => {
  image.value = value ? await QRCode.toDataURL(value, { width: 480, margin: 1 }) : ''
})
</script>

<template>
  <el-dialog v-model="open" :title="`${item?.name ?? ''} · 二维码`" width="420px">
    <div class="code">
      <img v-if="image" :src="image" alt="藏品二维码" />
      <small>{{ url }}</small>
    </div>
    <p>
      手机扫码前：电脑启动后端并运行 npm run dev，手机和电脑连同一个 Wi-Fi。
    </p>
    <template #footer>
      <el-button @click="open = false">关闭</el-button>
      <el-button type="primary" tag="a" :href="image" :download="`${item?.name}-二维码.png`">下载二维码</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.code {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  margin-bottom: 16px;
}

img {
  width: 220px;
  height: 220px;
}

small {
  color: #909399;
  word-break: break-all;
}

p {
  margin: 12px 0 0;
  color: #909399;
  font-size: 12px;
  line-height: 1.8;
}
</style>
