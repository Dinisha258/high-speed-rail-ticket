<template>
  <div class="page">
    <div class="row between">
      <h2 style="font-size: 20px">我的订单</h2>
      <router-link to="/" class="btn btn-sm">＋ 继续购票</router-link>
    </div>

    <!-- 筛选 -->
    <div class="card filters mt-16">
      <div class="segmented">
        <button v-for="s in statusTabs" :key="s.value"
                :class="{ active: query.status === s.value }"
                @click="setStatus(s.value)">{{ s.label }}</button>
      </div>
      <div class="spacer"></div>
      <input v-model="query.keyword" class="input" style="width: 190px" placeholder="订单号 / 车次号" @keyup.enter="reload" />
      <input v-model="query.startDate" type="date" class="input" style="width: 150px" title="乘车起始日期" />
      <input v-model="query.endDate" type="date" class="input" style="width: 150px" title="乘车结束日期" />
      <button class="btn btn-primary btn-sm" @click="reload">筛选</button>
      <button class="btn btn-sm btn-ghost" @click="reset">重置</button>
    </div>

    <div v-if="loading" class="loading"><div class="spinner"></div>加载中…</div>

    <template v-else>
      <div v-if="!orders.length" class="card empty mt-16">
        <div class="icon">🎫</div>
        <div>还没有订单</div>
        <router-link to="/" class="btn btn-sm btn-primary mt-12" style="display:inline-flex">去查票</router-link>
      </div>

      <div v-for="o in orders" :key="o.id" class="order-card card">
        <div class="oc-head">
          <span class="oc-no mono">{{ o.orderNo }}</span>
          <span class="muted small">{{ formatTime(o.createdAt) }}</span>
          <div class="spacer"></div>
          <span v-if="o.orderType === 'WAITLIST'" class="tag orange">候补兑现</span>
          <span v-if="o.orderType === 'CHANGED'" class="tag gray">改签生成</span>
          <span class="tag" :class="ORDER_STATUS[o.status]?.cls">{{ ORDER_STATUS[o.status]?.text || o.status }}</span>
        </div>

        <div class="oc-body">
          <div class="oc-train">
            <div class="oc-train-no">{{ o.trainNo }}</div>
            <div class="small muted">{{ o.travelDate }}</div>
          </div>

          <div class="oc-path">
            <div class="p">
              <div class="t">{{ o.fromDepartTime || '--:--' }}</div>
              <div class="s">{{ o.fromStationName }}</div>
            </div>
            <div class="mid"><span class="bar"></span></div>
            <div class="p right">
              <div class="t">{{ o.toArriveTime || '--:--' }}</div>
              <div class="s">{{ o.toStationName }}</div>
            </div>
          </div>

          <div class="oc-meta">
            <div><span class="tag gray">{{ o.seatTypeName }}</span></div>
            <div class="small muted">{{ o.passengerCount }} 位乘客</div>
          </div>

          <div class="oc-amount">
            <div class="mono amt">¥{{ money(o.totalAmount) }}</div>
            <div v-if="Number(o.discountAmount) > 0" class="small discount">
              已优惠 ¥{{ money(o.discountAmount) }}
            </div>
          </div>

          <div class="oc-actions">
            <router-link :to="`/orders/${o.id}`" class="btn btn-sm">详情</router-link>
            <template v-if="o.status === 'PENDING_PAY'">
              <button class="btn btn-sm btn-primary" @click="pay(o)">支付</button>
              <button class="btn btn-sm btn-danger" @click="askCancel(o)">取消</button>
            </template>
            <template v-else-if="o.status === 'PAID'">
              <button class="btn btn-sm" @click="askRefund(o)">退票</button>
            </template>
          </div>
        </div>

        <div v-if="o.status === 'PENDING_PAY' && o.expireAt" class="oc-tip">
          ⏰ 请在 <strong>{{ formatTime(o.expireAt) }}</strong> 前完成支付，超时订单将自动取消并释放座位
        </div>
      </div>

      <div v-if="total > size" class="pager">
        <button class="btn btn-sm" :disabled="page <= 1" @click="go(page - 1)">上一页</button>
        <span class="muted small">第 {{ page }} / {{ Math.ceil(total / size) }} 页 · 共 {{ total }} 单</span>
        <button class="btn btn-sm" :disabled="page >= Math.ceil(total / size)" @click="go(page + 1)">下一页</button>
      </div>
    </template>

    <!-- 确认弹层 -->
    <div v-if="confirmState" class="modal-mask" @click.self="confirmState = null">
      <div class="modal">
        <div class="modal-head">{{ confirmState.title }}</div>
        <div class="modal-body">
          <p>{{ confirmState.message }}</p>
          <div v-if="confirmState.detail" class="notice warn mt-12">{{ confirmState.detail }}</div>
        </div>
        <div class="modal-foot">
          <button class="btn" @click="confirmState = null">再想想</button>
          <button class="btn" :class="confirmState.danger ? 'btn-danger' : 'btn-primary'" @click="doConfirm">确认</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { api } from '../api'
import { ORDER_STATUS, money, toast } from '../store'

const orders = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const loading = ref(false)
const confirmState = ref(null)

const query = reactive({ status: '', keyword: '', startDate: '', endDate: '' })

const statusTabs = [
  { value: '', label: '全部' },
  { value: 'PENDING_PAY', label: '待支付' },
  { value: 'PAID', label: '已支付' },
  { value: 'REFUNDED', label: '已退票' },
  { value: 'CHANGED', label: '已改签' },
  { value: 'CANCELLED', label: '已取消' }
]

onMounted(load)

async function load() {
  loading.value = true
  try {
    const params = { page: page.value, size: size.value }
    if (query.status) params.status = query.status
    if (query.keyword) params.keyword = query.keyword
    if (query.startDate) params.startDate = query.startDate
    if (query.endDate) params.endDate = query.endDate
    const res = await api.orders(params)
    orders.value = res.data.records || []
    total.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}

function reload() { page.value = 1; load() }
function setStatus(v) { query.status = v; reload() }
function reset() { query.status = ''; query.keyword = ''; query.startDate = ''; query.endDate = ''; reload() }
function go(p) { page.value = p; load() }

function formatTime(t) {
  if (!t) return ''
  return String(t).replace('T', ' ').slice(0, 16)
}

async function pay(o) {
  try {
    await api.payOrder(o.id)
    toast('支付成功，已出票', 'success')
    load()
  } catch (e) { /* handled */ }
}

function askCancel(o) {
  confirmState.value = {
    title: '取消订单',
    message: `确认取消订单 ${o.orderNo} 吗？占用的座位区间会立即释放，候补乘客可能马上被兑现。`,
    danger: true,
    action: async () => { await api.cancelOrder(o.id); toast('订单已取消', 'success'); load() }
  }
}

function askRefund(o) {
  confirmState.value = {
    title: '申请退票',
    message: `确认退订 ${o.orderNo}（${o.trainNo} ${o.travelDate}）吗？`,
    detail: '退票手续费按距发车时间分档：8 天以上免费、48 小时以上 5%、24 小时以上 10%、24 小时内 20%。',
    danger: true,
    action: async () => {
      const res = await api.refundOrder(o.id)
      toast(`退票成功，手续费 ¥${money(res.data.fee)}，退款 ¥${money(res.data.refundAmount)}`, 'success', 4000)
      load()
    }
  }
}

async function doConfirm() {
  const st = confirmState.value
  confirmState.value = null
  try { await st.action() } catch (e) { /* handled */ }
}
</script>

<style scoped>
.filters { display: flex; align-items: center; gap: 10px; padding: 12px 16px; flex-wrap: wrap; }
.filters .input { height: 32px; font-size: 13px; }

.order-card { margin-top: 14px; overflow: hidden; }
.oc-head {
  display: flex; align-items: center; gap: 10px;
  padding: 11px 18px; background: #fafbfe; border-bottom: 1px solid var(--border);
}
.oc-no { font-size: 13px; font-weight: 600; color: var(--text-2); }

.oc-body { display: grid; grid-template-columns: 90px 1.35fr 130px 110px auto; gap: 16px; align-items: center; padding: 16px 18px; }
.oc-train-no { font-size: 17px; font-weight: 700; }
.oc-path { display: flex; align-items: center; gap: 14px; }
.oc-path .t { font-size: 18px; font-weight: 700; letter-spacing: -.01em; }
.oc-path .s { font-size: 12.5px; color: var(--muted); }
.oc-path .right { text-align: right; }
.oc-path .mid { flex: 1; }
.oc-path .bar { display: block; height: 1.5px; background: linear-gradient(90deg, #d3dcec, #9fb4d6, #d3dcec); }
.oc-meta { display: flex; flex-direction: column; gap: 5px; }
.oc-amount { text-align: right; }
.oc-amount .amt { font-size: 18px; font-weight: 700; }
.oc-amount .discount { color: var(--success); }
.oc-actions { display: flex; gap: 7px; justify-content: flex-end; flex-wrap: wrap; }

.oc-tip { padding: 9px 18px; background: #fffaf0; border-top: 1px dashed #f2dfb8; font-size: 12.5px; color: #8a5a00; }

.pager { display: flex; align-items: center; justify-content: center; gap: 14px; margin-top: 22px; }

@media (max-width: 860px) {
  .oc-body { grid-template-columns: 1fr; gap: 10px; }
  .oc-amount, .oc-actions { text-align: left; justify-content: flex-start; }
}
</style>