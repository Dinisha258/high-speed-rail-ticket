<template>
  <div class="page">
    <div class="row between">
      <h2 style="font-size: 20px">操作日志</h2>
      <span class="muted small">登录、下单、支付、退票、改签、检票等关键操作全部留痕</span>
    </div>

    <AdminTabs />

    <div class="card filters">
      <div class="field" style="width: 190px">
        <label>操作类型</label>
        <select v-model="action" class="select" @change="reload">
          <option value="">全部</option>
          <option v-for="a in actions" :key="a" :value="a">{{ a }}</option>
        </select>
      </div>
      <div class="spacer"></div>
      <button class="btn btn-sm" @click="reload">刷新</button>
    </div>

    <div v-if="loading" class="loading"><div class="spinner"></div>加载中…</div>

    <div v-else class="card mt-16">
      <table class="table">
        <thead>
          <tr><th>时间</th><th>用户</th><th>操作</th><th>对象</th><th>详情</th><th>IP</th><th>结果</th></tr>
        </thead>
        <tbody>
          <tr v-if="!logs.length"><td colspan="7" class="center muted" style="padding: 36px">暂无日志</td></tr>
          <tr v-for="l in logs" :key="l.id">
            <td class="mono small muted">{{ fmt(l.createdAt) }}</td>
            <td>{{ l.username || '—' }}</td>
            <td><span class="tag" :class="actionClass(l.action)">{{ l.action }}</span></td>
            <td class="mono small">{{ l.target || '—' }}</td>
            <td class="small" style="max-width: 360px">{{ l.detail }}</td>
            <td class="mono small muted">{{ l.ip || '—' }}</td>
            <td>
              <span class="tag" :class="l.success ? 'green' : 'red'">{{ l.success ? '成功' : '失败' }}</span>
            </td>
          </tr>
        </tbody>
      </table>

      <div class="pager">
        <button class="btn btn-sm" :disabled="page <= 1" @click="go(page - 1)">上一页</button>
        <span class="muted small">第 {{ page }} / {{ totalPages }} 页 · 共 {{ total }} 条</span>
        <button class="btn btn-sm" :disabled="page >= totalPages" @click="go(page + 1)">下一页</button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { api } from '../../api'
import AdminTabs from '../../components/AdminTabs.vue'

const logs = ref([])
const total = ref(0)
const page = ref(1)
const size = 20
const action = ref('')
const loading = ref(false)

const actions = [
  'LOGIN', 'REGISTER', 'ORDER_CREATE', 'PAY', 'ORDER_CANCEL',
  'REFUND', 'CHANGE', 'WAITLIST_CREATE', 'WAITLIST_CANCEL', 'WAITLIST_MATCH',
  'CHECKIN', 'GATE_VERIFY'
]

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / size)))

onMounted(load)

async function load() {
  loading.value = true
  try {
    const params = { page: page.value, size }
    if (action.value) params.action = action.value
    const res = await api.logs(params)
    logs.value = res.data.records || []
    total.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}

function reload() { page.value = 1; load() }
function go(p) { page.value = p; load() }
function fmt(t) { return t ? String(t).replace('T', ' ').slice(0, 19) : '' }

function actionClass(a) {
  if (a === 'REFUND' || a === 'ORDER_CANCEL' || a === 'WAITLIST_CANCEL') return 'red'
  if (a === 'PAY' || a === 'CHECKIN' || a === 'WAITLIST_MATCH') return 'green'
  if (a === 'GATE_VERIFY') return 'orange'
  return ''
}
</script>

<style scoped>
.filters { display: flex; align-items: flex-end; gap: 14px; padding: 14px 18px; flex-wrap: wrap; }
.filters .select { height: 34px; font-size: 13px; }
.pager { display: flex; align-items: center; justify-content: center; gap: 14px; padding: 16px; }
</style>