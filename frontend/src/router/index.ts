import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { menuRoutes, type AppRouteMeta } from './routes'

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/login/LoginView.vue'),
    meta: {
      title: '登录',
      hidden: true,
      requiresAuth: false
    } satisfies AppRouteMeta
  },
  {
    path: '/',
    component: () => import('@/layouts/MainLayout.vue'),
    redirect: '/dashboard',
    meta: {
      title: '首页',
      requiresAuth: true
    } satisfies AppRouteMeta,
    children: [
      ...menuRoutes,
      {
        path: '403',
        name: 'Forbidden',
        component: () => import('@/views/error/ForbiddenView.vue'),
        meta: {
          title: '无访问权限',
          hidden: true,
          requiresAuth: true
        } satisfies AppRouteMeta
      }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    component: () => import('@/views/error/NotFoundView.vue'),
    meta: {
      title: '页面不存在',
      hidden: true,
      requiresAuth: false
    } satisfies AppRouteMeta
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach(async (to) => {
  const appTitle = import.meta.env.VITE_APP_TITLE || 'Nexus ERP'
  const pageTitle = to.meta?.title
  document.title = pageTitle ? `${pageTitle} - ${appTitle}` : appTitle

  const authStore = useAuthStore()
  const requiresAuth = to.meta?.requiresAuth !== false

  if (to.path === '/login') {
    if (authStore.isAuthenticated) {
      return '/dashboard'
    }
    return true
  }

  if (requiresAuth && !authStore.isAuthenticated) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }

  if (authStore.isAuthenticated && !authStore.profileLoaded) {
    try {
      await authStore.fetchProfile()
    } catch {
      authStore.resetSession()
      return { path: '/login', query: { redirect: to.fullPath } }
    }
  }

  const requiredPerm = to.meta?.perm
  if (requiredPerm && !authStore.hasPerm(requiredPerm)) {
    return '/403'
  }

  return true
})

export default router
