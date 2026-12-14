import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/stores/user'
import HomeView from '@/views/HomeView.vue'
import SectionView from '@/views/SectionView.vue'
import PostDetailView from '@/views/PostDetailView.vue'
import EditorView from '@/views/EditorView.vue'
import SearchView from '@/views/SearchView.vue'
import TagView from '@/views/TagView.vue'
import ErrorView from '@/views/ErrorView.vue'
import LoginView from '@/views/auth/LoginView.vue'
import RegisterView from '@/views/auth/RegisterView.vue'
import ProfileView from '@/views/auth/ProfileView.vue'
import AdminLayout from '@/views/admin/AdminLayout.vue'
import AdminSections from '@/views/admin/AdminSections.vue'
import AdminContent from '@/views/admin/AdminContent.vue'
import AdminUsers from '@/views/admin/AdminUsers.vue'

declare module 'vue-router' {
  interface RouteMeta {
    title?: string
    requiresAuth?: boolean
    requiresAdmin?: boolean
    /** 占位页信息：该页面由谁负责、当前状态 */
    placeholderTitle?: string
    placeholderOwner?: string
    placeholderNotes?: string
    code?: number
    message?: string
  }
}

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/',
      name: 'home',
      component: HomeView,
      meta: { title: '首页' },
    },
    {
      path: '/s/:id',
      name: 'section',
      component: SectionView,
      meta: { title: '分区' },
    },
    {
      path: '/p/:id',
      name: 'post-detail',
      component: PostDetailView,
      meta: { title: '帖子详情' },
    },
    {
      path: '/editor/:id?',
      name: 'editor',
      component: EditorView,
      meta: { title: '发帖', requiresAuth: true },
    },
    {
      path: '/search',
      name: 'search',
      component: SearchView,
      meta: { title: '检索' },
    },
    {
      path: '/tag/:id',
      name: 'tag',
      component: TagView,
      meta: { title: '标签' },
    },
    {
      path: '/login',
      name: 'login',
      component: LoginView,
      meta: { title: '登录' },
    },
    {
      path: '/register',
      name: 'register',
      component: RegisterView,
      meta: { title: '注册' },
    },
    {
      path: '/me',
      name: 'profile',
      component: ProfileView,
      meta: { title: '个人资料', requiresAuth: true },
    },
    {
      path: '/admin',
      component: AdminLayout,
      meta: { requiresAuth: true, requiresAdmin: true },
      children: [
        { path: '', redirect: { name: 'admin-sections' } },
        {
          path: 'sections',
          name: 'admin-sections',
          component: AdminSections,
          meta: { title: '分区管理' },
        },
        {
          path: 'content',
          name: 'admin-content',
          component: AdminContent,
          meta: { title: '内容管理' },
        },
        {
          path: 'users',
          name: 'admin-users',
          component: AdminUsers,
          meta: { title: '用户管理' },
        },
      ],
    },
    {
      path: '/403',
      name: 'error-403',
      component: ErrorView,
      meta: { title: '无权限', code: 403, message: '该页面仅管理员可访问' },
    },
    {
      path: '/:pathMatch(.*)*',
      name: 'not-found',
      component: ErrorView,
      meta: { title: '页面不存在', code: 404, message: '你访问的页面不存在或已被移除' },
    },
  ],
  scrollBehavior: () => ({ top: 0 }),
})

router.beforeEach(async (to) => {
  const userStore = useUserStore()

  // 刷新页面后先恢复用户信息，守卫才能判断角色
  if (userStore.isLoggedIn && !userStore.user) {
    await userStore.ensureLoaded()
  }

  if (to.meta.requiresAuth && !userStore.isLoggedIn) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  if (to.meta.requiresAdmin && !userStore.isAdmin) {
    return { name: 'error-403' }
  }
  if (to.name === 'login' && userStore.isLoggedIn) {
    return { name: 'home' }
  }
  return true
})

router.afterEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} · TagForum` : 'TagForum 标签论坛'
})

export default router
