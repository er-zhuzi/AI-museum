import { createApp } from 'vue'
// 样式顺序有要求：组件库在前，全局样式在后
import visitor from './visitor'
import admin from './admin'
import './shared/base.css'
import App from './App.vue'
import router from './router'

createApp(App).use(visitor).use(admin).use(router).mount('#app')
