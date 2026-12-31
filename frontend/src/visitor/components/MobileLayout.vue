<script setup>
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { setDialogDefaultOptions, setToastDefaultOptions } from 'vant'
import { loadProfile } from '@/shared/users'
import AiChat from './AiChat.vue'
import { openChat } from '../chat'
import { fail, requireLogin } from '../nav'

const route = useRoute()
const router = useRouter()

// 弹窗挂到手机框内，避免铺满整个电脑屏幕。
// 要传元素而不是选择器，否则从管理端切回来后，弹窗还挂在旧的手机框上
const screen = ref(null)
onMounted(() => {
  setToastDefaultOptions({ teleport: screen.value })
  setDialogDefaultOptions({ teleport: screen.value })
  // 刷新积分和管理者身份，顺便发现过期的登录
  loadProfile().catch(fail)
})

const tabs = [
  { name: 'news', label: '宣传内容', icon: 'newspaper-o', path: '/news' },
  { name: 'home', label: '主页面', icon: 'wap-home-o', path: '/' },
  { name: 'me', label: '用户登录', icon: 'user-o', path: '/me' },
]

const time = new Date().toTimeString().slice(0, 5)

async function openAi() {
  if (await requireLogin(router)) openChat()
}
</script>

<template>
  <div class="stage">
    <div class="phone">
      <div id="screen" ref="screen">
        <div class="status-bar">
          <span>{{ time }}</span>
          <span class="island"></span>
          <span class="battery"></span>
        </div>
        <main class="app">
          <router-view :key="route.path" />
          <van-tabbar v-if="route.meta.tab" :model-value="route.meta.tab" :fixed="false">
            <van-tabbar-item v-for="tab in tabs" :key="tab.name" :name="tab.name" :icon="tab.icon" @click="router.push(tab.path)">
              {{ tab.label }}
            </van-tabbar-item>
          </van-tabbar>
          <button v-if="route.meta.ai" class="ai-fab" :class="{ 'with-tab': route.meta.tab }" @click="openAi">
            <van-icon name="service-o" />
            <span>AI讲解员</span>
          </button>
        </main>
        <AiChat />
      </div>
    </div>
    <a class="admin-link" href="#/admin" target="_blank">打开管理端 →</a>
  </div>
</template>

<style scoped>
.stage {
  height: 100%;
  display: grid;
  place-items: center;
  background: radial-gradient(circle at 30% 20%, #5b463a, #241b16 70%);
}

.phone {
  width: 410px;
  height: min(864px, calc(100vh - 24px));
  padding: 10px;
  border-radius: 52px;
  background: #120d0a;
  box-shadow: 0 30px 80px rgba(0, 0, 0, 0.45), inset 0 0 0 1px #4a3b31;
}

#screen {
  position: relative;
  display: flex;
  flex-direction: column;
  height: 100%;
  overflow: hidden;
  border-radius: 42px;
  background: var(--paper);
  /* 让内部 fixed 定位的弹层以手机屏幕为参照 */
  transform: translateZ(0);
}

.status-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 10px 28px 4px;
  font-size: 14px;
  font-weight: 600;
}

.island {
  width: 100px;
  height: 26px;
  border-radius: 20px;
  background: #120d0a;
}

.battery {
  width: 24px;
  height: 12px;
  border: 1.5px solid var(--ink);
  border-radius: 3px;
  background: linear-gradient(90deg, var(--ink) 75%, transparent 75%) content-box;
  padding: 1.5px;
}

.app {
  position: relative;
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.ai-fab {
  position: absolute;
  right: 14px;
  bottom: 18px;
  z-index: 10;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  width: 62px;
  height: 62px;
  border: 2px solid #f1d9a7;
  border-radius: 50%;
  color: #fff6e3;
  font-size: 10px;
  background: linear-gradient(145deg, #b4362d, #7d1d19);
  box-shadow: 0 8px 20px rgba(125, 29, 25, 0.4);
}

.ai-fab .van-icon {
  font-size: 24px;
}

.ai-fab.with-tab {
  bottom: 64px;
}

.admin-link {
  position: fixed;
  right: 20px;
  bottom: 16px;
  color: #d9c39a;
  font-size: 13px;
  text-decoration: none;
}

@media (max-width: 500px) {
  .stage {
    display: block;
  }

  .phone {
    width: 100%;
    height: 100%;
    padding: 0;
    border-radius: 0;
  }

  #screen {
    border-radius: 0;
  }

  .status-bar,
  .admin-link {
    display: none;
  }
}
</style>
