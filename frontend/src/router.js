import { createRouter, createWebHashHistory } from 'vue-router'
import { auth } from './store'

const routes = [
  { path: '/', name: 'home', component: () => import('./views/Home.vue') },
  { path: '/search', name: 'search', component: () => import('./views/Search.vue') },
  { path: '/booking/:trainId', name: 'booking', component: () => import('./views/Booking.vue'), meta: { auth: true } },
  { path: '/login', name: 'login', component: () => import('./views/Login.vue') },
  { path: '/register', name: 'register', component: () => import('./views/Register.vue') },
  { path: '/orders', name: 'orders', component: () => import('./views/Orders.vue'), meta: { auth: true } },
  { path: '/orders/:id', name: 'orderDetail', component: () => import('./views/OrderDetail.vue'), meta: { auth: true } },
  { path: '/tickets', name: 'tickets', component: () => import('./views/Tickets.vue'), meta: { auth: true } },
  { path: '/waitlist', name: 'waitlist', component: () => import('./views/Waitlist.vue'), meta: { auth: true } },
  { path: '/passengers', name: 'passengers', component: () => import('./views/Passengers.vue'), meta: { auth: true } },
  { path: '/gate', name: 'gate', component: () => import('./views/Gate.vue') },
  { path: '/admin', name: 'admin', component: () => import('./views/admin/Dashboard.vue'), meta: { auth: true, admin: true } },
  { path: '/admin/gantt', name: 'adminGantt', component: () => import('./views/admin/Gantt.vue'), meta: { auth: true, admin: true } },
  { path: '/admin/pricing', name: 'adminPricing', component: () => import('./views/admin/Pricing.vue'), meta: { auth: true, admin: true } },
  { path: '/admin/logs', name: 'adminLogs', component: () => import('./views/admin/Logs.vue'), meta: { auth: true, admin: true } },
  { path: '/:pathMatch(.*)*', redirect: '/' }
]

const router = createRouter({
  history: createWebHashHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

router.beforeEach((to) => {
  if (to.meta.auth && !auth.isLogin) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  if (to.meta.admin && !auth.isAdmin) {
    return { name: 'home' }
  }
  return true
})

export default router