import MobileLayout from './components/MobileLayout.vue'
import HomeView from './views/HomeView.vue'
import HallView from './views/HallView.vue'
import ExhibitView from './views/ExhibitView.vue'
import ExplainView from './views/ExplainView.vue'
import NewsView from './views/NewsView.vue'
import NewsDetailView from './views/NewsDetailView.vue'
import ProfileView from './views/ProfileView.vue'
import LoginView from './views/LoginView.vue'
import MyCommentsView from './views/MyCommentsView.vue'
import PromoteView from './views/PromoteView.vue'
import FeedbackView from './views/FeedbackView.vue'

export default [
  {
    path: '/',
    component: MobileLayout,
    // tab：显示底部导航并高亮对应项；ai：显示 AI 讲解员按钮
    children: [
      { path: '', component: HomeView, meta: { tab: 'home', ai: true } },
      { path: 'hall/:id', component: HallView, meta: { tab: 'home', ai: true } },
      { path: 'exhibit/:id', component: ExhibitView, meta: { ai: true } },
      { path: 'exhibit/:id/:style(normal|kids|en)', component: ExplainView, meta: { ai: true } },
      { path: 'news', component: NewsView, meta: { tab: 'news' } },
      { path: 'news/:id', component: NewsDetailView },
      { path: 'me', component: ProfileView, meta: { tab: 'me' } },
      { path: 'me/comments', component: MyCommentsView },
      { path: 'me/promote', component: PromoteView },
      { path: 'me/feedback', component: FeedbackView },
      { path: 'login', component: LoginView },
      { path: ':pathMatch(.*)*', redirect: '/' },
    ],
  },
]
