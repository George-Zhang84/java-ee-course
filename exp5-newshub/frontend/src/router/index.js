import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/stores/user'

const PublicLayout = () => import('@/layouts/PublicLayout.vue')
const AdminLayout = () => import('@/layouts/AdminLayout.vue')

const router = createRouter({
  history: createWebHistory(),
  scrollBehavior (to, from, savedPosition) {
    if (savedPosition) return savedPosition
    if (to.hash) return { el: to.hash, behavior: 'smooth' }
    return { top: 0 }
  },
  routes: [
    {
      path: '/',
      component: PublicLayout,
      children: [
        { path: '', name: 'home', component: () => import('@/views/HomeView.vue') },
        { path: 'category/:code', name: 'category', component: () => import('@/views/HomeView.vue') },
        { path: 'news/:id', name: 'news-detail', component: () => import('@/views/NewsDetailView.vue') },
        { path: 'hot', name: 'hot', component: () => import('@/views/HotView.vue') },
        { path: 'search', name: 'search', component: () => import('@/views/SearchView.vue') },
        {
          path: 'favorites',
          name: 'favorites',
          component: () => import('@/views/FavoritesView.vue'),
          meta: { requiresAuth: true }
        },
        { path: 'crawl-status', name: 'crawl-status', component: () => import('@/views/CrawlStatusView.vue') }
      ]
    },
    { path: '/login', name: 'login', component: () => import('@/views/LoginView.vue'), meta: { guestOnly: true } },
    { path: '/register', name: 'register', component: () => import('@/views/RegisterView.vue'), meta: { guestOnly: true } },
    {
      path: '/admin',
      component: AdminLayout,
      meta: { requiresAuth: true, requiresAdmin: true },
      children: [
        { path: '', name: 'admin-dashboard', component: () => import('@/views/admin/DashboardView.vue') },
        { path: 'sources', name: 'admin-sources', component: () => import('@/views/admin/SourceListView.vue') },
        { path: 'categories', name: 'admin-categories', component: () => import('@/views/admin/CategoryListView.vue') },
        { path: 'schedules', name: 'admin-schedules', component: () => import('@/views/admin/ScheduleListView.vue') },
        { path: 'tasks', name: 'admin-tasks', component: () => import('@/views/admin/TaskListView.vue') },
        { path: 'tasks/:id', name: 'admin-task-detail', component: () => import('@/views/admin/TaskDetailView.vue') },
        { path: 'monitor', name: 'admin-monitor', component: () => import('@/views/admin/MonitorView.vue') }
      ]
    },
    { path: '/:pathMatch(.*)*', name: 'not-found', component: () => import('@/views/NotFoundView.vue') }
  ]
})

router.beforeEach(async (to) => {
  const user = useUserStore()
  if (!user.initialized && user.token) {
    await user.fetchMe()
  }
  if (to.meta.requiresAuth && !user.isLoggedIn) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (to.meta.requiresAdmin) {
    if (!user.isLoggedIn) {
      return { path: '/login', query: { redirect: to.fullPath } }
    }
    if (!user.isAdmin) {
      return { path: '/' }
    }
  }
  if (to.meta.guestOnly && user.isLoggedIn) {
    return { path: '/' }
  }
  const titles = {
    home: '首页',
    category: '分类',
    'news-detail': '新闻详情',
    hot: '热榜',
    search: '搜索',
    favorites: '我的收藏',
    'crawl-status': '抓取动态',
    login: '登录',
    register: '注册',
    'admin-dashboard': '管理仪表盘',
    'admin-sources': '新闻源配置',
    'admin-categories': '分类管理',
    'admin-schedules': '定时任务',
    'admin-tasks': '抓取任务',
    'admin-task-detail': '任务详情',
    'admin-monitor': '线程池监控'
  }
  document.title = `${titles[to.name] || 'NewsHub'} · NewsHub`
  return true
})

export default router
