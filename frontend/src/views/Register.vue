<template>
  <div class="auth-wrap">
    <div class="auth-card card">
      <div class="auth-head">
        <div class="brand-mark">⾼</div>
        <h2>注册账号</h2>
        <p class="muted small">密码使用 BCrypt 加盐哈希存储，不保存明文</p>
      </div>

      <div class="card-body">
        <div class="field">
          <label>用户名 <span class="muted small">3~20 位字母数字下划线</span></label>
          <input v-model.trim="form.username" class="input" placeholder="例如 zhangsan01" />
        </div>
        <div class="field mt-12">
          <label>密码 <span class="muted small">6~32 位</span></label>
          <input v-model="form.password" type="password" class="input" placeholder="请输入密码" />
        </div>
        <div class="field mt-12">
          <label>真实姓名</label>
          <input v-model.trim="form.realName" class="input" placeholder="用于实名制购票" />
        </div>
        <div class="field mt-12">
          <label>身份证号</label>
          <input v-model.trim="form.idCard" class="input" placeholder="18 位身份证号" />
        </div>
        <div class="field mt-12">
          <label>手机号</label>
          <input v-model.trim="form.phone" class="input" placeholder="11 位手机号" />
        </div>

        <button class="btn btn-primary btn-lg btn-block mt-16" :disabled="loading" @click="submit">
          {{ loading ? '注册中…' : '注 册' }}
        </button>

        <div class="center mt-12">
          <router-link to="/login" class="small">已有账号？去登录</router-link>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '../api'
import { setAuth, toast } from '../store'

const router = useRouter()
const loading = ref(false)
const form = reactive({ username: '', password: '', realName: '', idCard: '', phone: '' })

async function submit() {
  if (!form.username || !form.password) return toast('请填写用户名和密码', 'error')
  loading.value = true
  try {
    const res = await api.register(form)
    setAuth(res.data)
    toast('注册成功，已自动登录', 'success')
    router.push('/')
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
.auth-card { width: 100%; max-width: 420px; }
.auth-head { padding: 28px 24px 4px; text-align: center; }
.auth-head h2 { font-size: 19px; margin-top: 12px; }
.brand-mark {
  width: 44px; height: 44px; border-radius: 12px; margin: 0 auto;
  background: linear-gradient(135deg, var(--brand), #3b82f6); color: #fff;
  display: grid; place-items: center; font-size: 19px; font-weight: 700;
  box-shadow: 0 8px 20px -8px rgba(22,86,214,.7);
}
</style>