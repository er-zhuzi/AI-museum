// 网页在微信里调起扫一扫（微信 JS-SDK）
import { api } from '@/shared/api'

const SDK = 'https://res.wx.qq.com/open/js/jweixin-1.6.0.js'

export const inWechat = () => /MicroMessenger/i.test(navigator.userAgent)

let ready

function loadSdk() {
  if (window.wx) return Promise.resolve()
  return new Promise((resolve, reject) => {
    const script = document.createElement('script')
    script.src = SDK
    script.onload = resolve
    script.onerror = () => {
      script.remove()
      reject(new Error('微信扫码组件加载失败，请检查网络'))
    }
    document.head.append(script)
  })
}

async function configure() {
  // 签名用的网址不含 # 和后面的部分
  const url = location.href.split('#')[0]
  const [signature] = await Promise.all([api('/api/wechat/signature', { query: { url } }), loadSdk()])
  await new Promise((resolve, reject) => {
    window.wx.config({ ...signature, jsApiList: ['scanQRCode'] })
    window.wx.error(error => reject(new Error(`微信验证失败：${error.errMsg}`)))
    window.wx.ready(resolve)
  })
}

// 向微信验证本页面，打开一次网页只需验证一次
export function prepareScan() {
  ready ??= configure().catch(error => {
    ready = undefined
    throw error
  })
  return ready
}

// 返回扫到的内容，用户取消时返回 null
export function scanQrCode() {
  return new Promise((resolve, reject) => {
    window.wx.scanQRCode({
      needResult: 1,
      scanType: ['qrCode'],
      success: result => resolve(result.resultStr),
      cancel: () => resolve(null),
      fail: error => reject(new Error(`扫码失败：${error.errMsg}`)),
    })
  })
}
