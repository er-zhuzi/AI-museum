import { networkInterfaces } from 'node:os'
import { fileURLToPath } from 'node:url'
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { viteSingleFile } from 'vite-plugin-singlefile'

// 开发时把接口和图片请求转给 Java 后端
const BACKEND = 'http://127.0.0.1:8080'

// 二维码要用局域网地址，手机才能扫开。优先取无线网卡，跳过虚拟网卡和代理网卡
function lanIp() {
  const found = Object.entries(networkInterfaces())
    .filter(([name]) => !/vmware|virtual|vethernet|wsl|loopback|tun|tap/i.test(name))
    .flatMap(([name, list]) => list.map(item => ({ name, ...item })))
    .filter(item => item.family === 'IPv4' && !item.internal && /^(10|172|192\.168)\./.test(item.address))
  return (found.find(item => /wlan|wi-?fi|无线/i.test(item.name)) ?? found[0])?.address ?? ''
}

export default defineConfig({
  plugins: [vue(), viteSingleFile()],
  resolve: { alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) } },
  define: { __LAN_IP__: JSON.stringify(lanIp()) },
  // xfwd：把访问者的 IP 传给后端，发短信按它限制条数
  server: { proxy: { '/api': { target: BACKEND, changeOrigin: true, xfwd: true }, '/images': BACKEND, '/uploads': BACKEND } },
})
