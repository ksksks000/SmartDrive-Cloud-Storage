import { createRouter, createWebHistory } from 'vue-router'
import LoginView from '../views/LoginView.vue'
import RegisterView from '../views/RegisterView.vue'
import HomeView from '../views/HomeView.vue'
import FileListView from '../components/FileListView.vue'
import ShareView from '../views/ShareView.vue'
import PublicShareView from '../views/PublicShareView.vue'
import AdminView from '../views/AdminView.vue'
import RecycleView from '../views/RecycleView.vue'
import PlaceholderView from '../views/PlaceholderView.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', component: LoginView },
    { path: '/register', component: RegisterView },
    { path: '/s/:code', component: PublicShareView },
    {
      path: '/',
      component: HomeView,
      redirect: '/files',
      meta: { requiresAuth: true },
      children: [
        { path: 'files', component: FileListView },
        { path: 'shares', component: ShareView },
        { path: 'recycle', component: RecycleView },
        { path: 'ai', component: PlaceholderView, props: { title: 'AI 助手', description: '智能问答功能开发中，敬请期待' } },
        { path: 'admin', component: AdminView }
      ]
    }
  ]
})

router.beforeEach(to => {
  const token = localStorage.getItem('access_token')
  if (to.meta.requiresAuth && !token) {
    return '/login'
  }
  if ((to.path === '/login' || to.path === '/register') && token) {
    return '/'
  }
  return true
})

export default router

