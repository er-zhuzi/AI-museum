import AdminLayout from './components/AdminLayout.vue'
import AdminLoginView from './views/AdminLoginView.vue'
import DashboardView from './views/DashboardView.vue'
import ExhibitManageView from './views/ExhibitManageView.vue'
import NewsManageView from './views/NewsManageView.vue'
import CommentManageView from './views/CommentManageView.vue'
import WalletView from './views/WalletView.vue'

export default [
  { path: '/admin/login', component: AdminLoginView },
  {
    path: '/admin',
    component: AdminLayout,
    redirect: '/admin/dashboard',
    meta: { requiresAdmin: true },
    children: [
      { path: 'dashboard', component: DashboardView, meta: { title: '数据板' } },
      { path: 'exhibits', component: ExhibitManageView, meta: { title: '展品管理' } },
      { path: 'news', component: NewsManageView, meta: { title: '宣传内容管理' } },
      { path: 'comments', component: CommentManageView, meta: { title: '评论管理' } },
      { path: 'wallet', component: WalletView, meta: { title: '钱包' } },
    ],
  },
]
