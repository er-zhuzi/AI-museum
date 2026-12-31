import { createRouter, createWebHashHistory } from 'vue-router'
import { store } from '@/shared/store'
import visitorRoutes from './visitor/routes'
import adminRoutes from './admin/routes'

const router = createRouter({
  history: createWebHashHistory(),
  routes: [...visitorRoutes, ...adminRoutes],
})

router.beforeEach(to => {
  if (to.meta.requiresAdmin && !store.adminToken) return '/admin/login'
})

router.afterEach(to => {
  document.title = to.path.startsWith('/admin') ? '听得见的博物馆 · 管理后台' : '听得见的博物馆'
})

export default router
