import { createRouter, createWebHistory } from 'vue-router'
import LoginView from '../views/LoginView.vue'
import RegisterView from '../views/RegisterView.vue'
import HomeView from '../views/HomeView.vue'
import FileListView from '../components/FileListView.vue'
import PlaceholderView from '../views/PlaceholderView.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', component: LoginView },
    { path: '/register', component: RegisterView },
    {
      path: '/',
      component: HomeView,
      redirect: '/files',
      meta: { requiresAuth: true },
      children: [
        { path: 'files', component: FileListView },
        { path: 'shares', component: PlaceholderView, props: { title: '我的分享', description: '文件分享功能开发中，敬请期待' } },
        { path: 'recycle', component: PlaceholderView, props: { title: '回收站', description: '已删除文件将保留 30 天，回收站功能开发中' } },
        { path: 'ai', component: PlaceholderView, props: { title: 'AI 助手', description: '智能问答功能开发中，敬请期待' } }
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

