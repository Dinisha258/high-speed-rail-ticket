import { reactive } from 'vue'

const KEY = 'hsr_auth'

function load() {
  try {
    return JSON.parse(localStorage.getItem(KEY) || 'null')
  } catch {
    return null
  }
}

/** 全局登录状态 */
export const auth = reactive({
  user: load(),
  get token() { return this.user?.token || '' },
  get isLogin() { return !!this.user?.token },
  get isAdmin() { return this.user?.role === 'ADMIN' },
  get name() { return this.user?.realName || this.user?.username || '' }
})

export function setAuth(data) {
  auth.user = data
  localStorage.setItem(KEY, JSON.stringify(data))
}

export function clearAuth() {
  auth.user = null
  localStorage.removeItem(KEY)
}

/* --------------------------- Toast --------------------------- */
export const toasts = reactive([])

let seq = 0
export function toast(message, type = 'info', duration = 2600) {
  const id = ++seq
  toasts.push({ id, message, type })
  setTimeout(() => {
    const i = toasts.findIndex(t => t.id === id)
    if (i >= 0) toasts.splice(i, 1)
  }, duration)
}

/* ---------------------- 常用工具函数 ---------------------- */
export const ORDER_STATUS = {
  PENDING_PAY: { text: '待支付', cls: 'yellow' },
  PAID: { text: '已支付', cls: 'green' },
  CANCELLED: { text: '已取消', cls: 'gray' },
  REFUNDED: { text: '已退票', cls: 'red' },
  CHANGED: { text: '已改签', cls: 'gray' },
  COMPLETED: { text: '已乘车', cls: 'gray' }
}

export const TICKET_STATUS = {
  VALID: { text: '未使用', cls: 'green' },
  USED: { text: '已检票', cls: 'gray' },
  REFUNDED: { text: '已退票', cls: 'red' },
  CHANGED: { text: '已改签', cls: 'gray' }
}

export const WAITLIST_STATUS = {
  WAITING: { text: '候补中', cls: 'yellow' },
  MATCHED: { text: '已兑现', cls: 'green' },
  CANCELLED: { text: '已取消', cls: 'gray' },
  EXPIRED: { text: '已过期', cls: 'gray' }
}

export function money(v) {
  const n = Number(v || 0)
  return n.toFixed(2)
}

export function todayStr(offset = 0) {
  const d = new Date()
  d.setDate(d.getDate() + offset)
  return d.toISOString().slice(0, 10)
}

export function weekLabel(dateStr) {
  const d = new Date(dateStr + 'T00:00:00')
  const names = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
  return names[d.getDay()]
}