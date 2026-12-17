<template>
  <div class="auth-wrap">
    <div class="auth-card card">
      <div class="auth-head">
        <div class="brand-mark">⾼</div>
        <h2>登录高铁购票系统</h2>
        <p class="muted small">区间复用 · 并发防超卖 · 候补派票</p>
      </div>

      <div class="card-body">
        <div class="field">
          <label>用户名</label>
          <input v-model.trim="form.username" class="input" placeholder="请输入用户名" @keyup.enter="submit" />
        </div>
        <div class="field mt-12">
          <label>密码</label>
          <input v-model="form.password" type="password" class="input" placeholder="请输入密码" @keyup.enter="submit" />
        </div>

        <button class="btn btn-primary btn-lg btn-block mt-16" :disabled="loading" @click="submit">
          {{ loading ? '登录中…' : '登 录' }}
        </button>

        <div class="row between mt-12">
          <router-link to="/register" class="small">没有账号？去注册</router-link>
          <a class="small muted" href="javascript:;" @click="fillDemo">填入演示账号</a>
        </div>

        <div class="demo-box mt-16">
          <div class="small"><strong>演示账号</strong></div>
          <div class="small muted">管理员：admin / admin123</div>
          <div class="small muted">乘客：zhangsan / 123456（或 lisi / 123456）</div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '../api'
import { setAuth, toast } from '../store'

const router = useRouter()
const route = useRoute()
const loading = ref(false)
const form = reactive({ username: '', password: '' })

function fillDemo() {
  form.username = 'zhangsan'
  form.password = '123456'
}

async function submit() {
  if (!form.username || !form.password) return toast('请输入用户名和密码', 'error')
  loading.value = true
  try {
    const res = await api.login({ username: form.username, password: form.password })
    setAuth(res.data)
    toast(`欢迎回来，${res.data.realName || res.data.username}`, 'success')
    const redirect = route.query.redirect
    router.push(redirect || (res.data.role === 'ADMIN' ? '/admin' : '/'))
  } catch (e) { /* handled */ } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.auth-wrap {
  min-height: calc(100vh - 62px); display: grid; place-items: center; padding: 40px 16px;
  background: radial-gradient(900px 400px at 50% -10%, #dfe9fb, transparent 70%);
}
.auth-card { width: 100%; max-width: 400px; }
.auth-head { padding: 28px 24px 4px; text-align: center; }
.auth-head h2 { font-size: 19px; margin-top: 12px; }
.brand-mark {
  width: 44px; height: 44px; border-radius: 12px; margin: 0 auto;
  background: linear-gradient(135deg, var(--brand), #3b82f6); color: #fff;
  display: grid; place-items: center; font-size: 19px; font-weight: 700;
  box-shadow: 0 8px 20px -8px rgba(22,86,214,.7);
}
.demo-box { background: #f7f9fd; border: 1px dashed var(--border); border-radius: 10px; padding: 12px 14px; }
</style>