<template>
  <div class="app-shell">
    <!-- 顶部导航 -->
    <header class="topbar">
      <div class="topbar-inner">
        <router-link to="/" class="brand">
          <span class="brand-mark">⾼</span>
          <span class="brand-text">
            <strong>高铁购票</strong>
            <em>High-Speed Rail</em>
          </span>
        </router-link>

        <nav class="nav">
          <router-link to="/" class="nav-link">车票预订</router-link>
          <router-link to="/orders" class="nav-link">我的订单</router-link>
          <router-link to="/tickets" class="nav-link">我的车票</router-link>
          <router-link to="/waitlist" class="nav-link">候补</router-link>
          <router-link to="/passengers" class="nav-link">乘车人</router-link>
          <router-link v-if="auth.isAdmin" to="/admin" class="nav-link admin-link">运营后台</router-link>
        </nav>

        <div class="spacer"></div>

        <div class="account">
          <template v-if="auth.isLogin">
            <span class="user-chip" :title="auth.user.username">
              <span class="avatar">{{ auth.name.slice(0, 1) }}</span>
              <span class="uname">{{ auth.name }}</span>
              <span v-if="auth.isAdmin" class="tag" style="margin-left:2px">管理员</span>
            </span>
            <button class="btn btn-sm btn-ghost" @click="logout">退出</button>
          </template>
          <template v-else>
            <router-link to="/login" class="btn btn-sm btn-ghost">登录</router-link>
            <router-link to="/register" class="btn btn-sm btn-primary">注册</router-link>
          </template>
        </div>
      </div>
    </header>

    <main class="main">
      <router-view v-slot="{ Component }">
        <component :is="Component" />
      </router-view>
    </main>

    <footer class="footer">
      <div class="footer-inner">
        <span>高铁购票系统 · 软件工程 / 数据库课程设计</span>
        <span class="dot">·</span>
        <span>Spring Boot 3 + MyBatis + MySQL 8 + Vue 3</span>
        <span class="dot">·</span>
        <span>区间复用 / 并发防超卖 / 候补派票 / 电子客票</span>
      </div>
    </footer>

    <!-- Toast -->
    <div class="toast-wrap">
      <div v-for="t in toasts" :key="t.id" class="toast" :class="t.type">{{ t.message }}</div>
    </div>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'
import { auth, clearAuth, toasts } from './store'

const router = useRouter()

function logout() {
  clearAuth()
  router.push('/')
}
</script>

<style scoped>
.app-shell { min-height: 100vh; display: flex; flex-direction: column; }

.topbar {
  position: sticky; top: 0; z-index: 50;
  background: rgba(255, 255, 255, .88);
  backdrop-filter: saturate(180%) blur(12px);
  border-bottom: 1px solid var(--border);
}
.topbar-inner {
  max-width: 1180px; margin: 0 auto; padding: 0 20px;
  height: 62px; display: flex; align-items: center; gap: 22px;
}

.brand { display: flex; align-items: center; gap: 9px; color: var(--text); }
.brand-mark {
  width: 32px; height: 32px; border-radius: 9px;
  background: linear-gradient(135deg, var(--brand), #3b82f6);
  color: #fff; display: grid; place-items: center;
  font-size: 15px; font-weight: 700;
  box-shadow: 0 4px 12px -4px rgba(22, 86, 214, .6);
}
.brand-text { display: flex; flex-direction: column; line-height: 1.15; }
.brand-text strong { font-size: 15px; letter-spacing: .2px; }
.brand-text em { font-size: 10px; color: var(--muted); font-style: normal; letter-spacing: .6px; }

.nav { display: flex; align-items: center; gap: 2px; }
.nav-link {
  padding: 7px 12px; border-radius: 9px; color: var(--text-2);
  font-size: 13.5px; font-weight: 500; transition: all .15s;
}
.nav-link:hover { background: #f0f4fb; color: var(--text); }
.nav-link.router-link-exact-active { background: var(--brand-soft); color: var(--brand); font-weight: 600; }
.admin-link { color: var(--accent); }

.account { display: flex; align-items: center; gap: 8px; }
.user-chip { display: inline-flex; align-items: center; gap: 7px; font-size: 13.5px; }
.avatar {
  width: 28px; height: 28px; border-radius: 50%;
  background: var(--brand-soft); color: var(--brand);
  display: grid; place-items: center; font-weight: 700; font-size: 13px;
}
.uname { color: var(--text); font-weight: 500; }

.main { flex: 1; }

.footer {
  border-top: 1px solid var(--border); background: #fff;
  color: var(--muted); font-size: 12.5px;
}
.footer-inner {
  max-width: 1180px; margin: 0 auto; padding: 18px 20px;
  display: flex; flex-wrap: wrap; gap: 8px; align-items: center; justify-content: center;
}
.dot { opacity: .5; }

@media (max-width: 900px) {
  .nav { display: none; }
  .topbar-inner { gap: 12px; }
}
</style>