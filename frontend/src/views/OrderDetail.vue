<template>
  <div class="page narrow">
    <div class="row between mt-8">
      <div class="row">
        <router-link to="/orders" class="btn btn-sm btn-ghost">‹ 返回订单</router-link>
      </div>
      <span v-if="detail" class="tag" :class="ORDER_STATUS[detail.order.status]?.cls">
        {{ ORDER_STATUS[detail.order.status]?.text }}
      </span>
    </div>

    <div v-if="loading" class="loading"><div class="spinner"></div>加载中…</div>

    <template v-else-if="detail">
      <!-- 行程 -->
      <div class="card trip-card mt-16">
        <div class="trip-head">
          <div class="row" style="gap: 10px">
            <strong style="font-size: 18px">{{ detail.order.trainNo }}</strong>
            <span class="tag gray">{{ detail.order.seatTypeName }}</span>
            <span v-if="detail.order.orderType === 'WAITLIST'" class="tag orange">候补兑现</span>
            <span v-if="detail.order.orderType === 'CHANGED'" class="tag">改签生成</span>
          </div>
          <div class="spacer"></div>
          <span class="muted small mono">{{ detail.order.orderNo }}</span>
        </div>

        <div class="trip-path">
          <div class="p-node">
            <div class="p-time">{{ detail.order.fromDepartTime || '--:--' }}</div>
            <div class="p-station">{{ detail.order.fromStationName }}</div>
          </div>
          <div class="p-line">
            <div class="p-date">{{ detail.order.travelDate }}</div>
            <span class="bar"></span>
          </div>
          <div class="p-node right">
            <div class="p-time">{{ detail.order.toArriveTime || '--:--' }}</div>
            <div class="p-station">{{ detail.order.toStationName }}</div>
          </div>
        </div>

        <div v-if="detail.order.expireAt && detail.order.status === 'PENDING_PAY'" class="notice warn mt-16">
          <span>⏰</span>
          <div>订单将于 <strong>{{ fmt(detail.order.expireAt) }}</strong> 超时自动取消，请尽快支付。</div>
        </div>
      </div>

      <!-- 乘客 -->
      <div class="card mt-16">
        <div class="card-head"><h3>乘客信息（{{ detail.items.length }} 人）</h3></div>
        <table class="table">
          <thead>
            <tr><th>乘客</th><th>证件号</th><th>车厢 / 座位</th><th style="text-align:right">票价</th></tr>
          </thead>
          <tbody>
            <tr v-for="it in detail.items" :key="it.id">
              <td><strong>{{ it.passengerName }}</strong></td>
              <td class="mono muted">{{ it.idCard }}</td>
              <td><span class="tag gray">{{ it.carriageNo }} 车 {{ it.seatNo }}</span></td>
              <td style="text-align:right" class="mono">¥{{ money(it.price) }}</td>
            </tr>
          </tbody>
        </table>
      </div>

      <!-- 电子客票 -->
      <div v-if="qrTickets.length" class="card mt-16">
        <div class="card-head">
          <h3>电子客票</h3>
          <span class="muted small">HMAC-SHA256 签名 · 闸机验签核销</span>
        </div>
        <div class="card-body qr-grid">
          <div v-for="t in qrTickets" :key="t.id" class="qr-ticket">
            <img v-if="t.dataUrl" :src="t.dataUrl" alt="电子客票二维码" class="qr-img" />
            <div class="qr-info">
              <div class="qr-name">{{ t.ticket.passengerName }}</div>
              <div class="small muted mono">{{ t.ticket.ticketNo }}</div>
              <div class="small muted">{{ t.ticket.travelDate }} · {{ detail.order.trainNo }}</div>
              <div class="small muted">{{ detail.order.fromStationName }} → {{ detail.order.toStationName }}</div>
              <div class="mt-8">
                <span class="tag" :class="TICKET_STATUS[t.ticket.status]?.cls">
                  {{ TICKET_STATUS[t.ticket.status]?.text }}
                </span>
              </div>
            </div>
          </div>
        </div>
        <div v-if="detail.order.status === 'PAID'" class="qr-hint">
          进站时把二维码对准闸机，或到 <router-link to="/gate">闸机模拟</router-link> 页面扫码核销
        </div>
      </div>

      <!-- 费用 -->
      <div class="card mt-16">
        <div class="card-head"><h3>费用明细</h3></div>
        <div class="card-body">
          <div class="fee-row"><span>票面原价</span><span class="mono">¥{{ money(detail.order.baseAmount) }}</span></div>
          <div class="fee-row" v-if="Number(detail.order.discountAmount) > 0">
            <span>动态定价优惠</span>
            <span class="mono discount">-¥{{ money(detail.order.discountAmount) }}</span>
          </div>
          <div class="fee-row total"><span>实付 / 应付</span><span class="mono">¥{{ money(detail.order.totalAmount) }}</span></div>

          <div v-if="detail.payments?.length" class="sub-block">
            <div class="small muted">支付记录</div>
            <div v-for="p in detail.payments" :key="p.id" class="sub-row">
              <span>{{ payMethod(p.method) }}</span>
              <span class="mono">¥{{ money(p.amount) }}</span>
              <span class="muted small">{{ fmt(p.paidAt || p.createdAt) }}</span>
            </div>
          </div>

          <div v-if="detail.refunds?.length" class="sub-block">
            <div class="small muted">退款记录</div>
            <div v-for="r in detail.refunds" :key="r.id" class="sub-row">
              <span>手续费 ¥{{ money(r.fee) }}（费率 {{ (Number(r.feeRate) * 100).toFixed(0) }}%）</span>
              <span class="mono" :class="Number(r.refundAmount) > 0 ? 'discount' : ''">
                ¥{{ money(r.refundAmount) }}
              </span>
              <span class="muted small">{{ fmt(r.createdAt) }}</span>
            </div>
          </div>
        </div>
      </div>

      <!-- 操作 -->
      <div class="actions-bar">
        <template v-if="detail.order.status === 'PENDING_PAY'">
          <button class="btn btn-danger" @click="doCancel">取消订单</button>
          <button class="btn btn-primary btn-lg" @click="doPay">立即支付 ¥{{ money(detail.order.totalAmount) }}</button>
        </template>
        <template v-else-if="detail.order.status === 'PAID'">
          <button class="btn" @click="openChange">申请改签</button>
          <button class="btn btn-danger" @click="doRefund">申请退票</button>
        </template>
        <template v-else>
          <span class="muted small">该订单已结束（{{ ORDER_STATUS[detail.order.status]?.text }}），如需出行请重新购票。</span>
          <router-link to="/" class="btn btn-primary">重新购票</router-link>
        </template>
      </div>
    </template>

    <!-- 改签弹层 -->
    <div v-if="change.open" class="modal-mask" @click.self="change.open = false">
      <div class="modal" style="max-width: 620px">
        <div class="modal-head">申请改签</div>
        <div class="modal-body">
          <div class="row" style="gap: 10px">
            <div class="field" style="flex: 1">
              <label>新乘车日期</label>
              <input v-model="change.date" type="date" class="input" :min="today()" @change="searchChange" />
            </div>
            <div class="field" style="flex: 1">
              <label>席别</label>
              <select v-model.number="change.seatTypeId" class="select">
                <option v-for="s in seatTypes" :key="s.id" :value="s.id">{{ s.name }}</option>
              </select>
            </div>
          </div>

          <div class="mt-12" style="max-height: 280px; overflow: auto">
            <div v-if="change.loading" class="loading" style="padding: 20px"><div class="spinner"></div>查询中…</div>
            <div v-else-if="!change.options.length" class="empty" style="padding: 24px">
              该日期没有可改签的车次
            </div>
            <div v-else class="change-list">
              <button v-for="o in change.options" :key="o.trainId + '-' + o.fromSeq"
                      class="change-item" :class="{ active: change.picked === o }"
                      @click="change.picked = o" :disabled="!offer(o, change.seatTypeId)?.available">
                <div class="ci-no">{{ o.trainNo }}</div>
                <div class="ci-time">{{ o.departTime }} → {{ o.arriveTime }}</div>
                <div class="ci-price mono">
                  <template v-if="offer(o, change.seatTypeId)">
                    ¥{{ money(offer(o, change.seatTypeId).price) }}
                    <span class="small muted">
                      （{{ offer(o, change.seatTypeId).available === 0 ? '无票' : '余 ' + offer(o, change.seatTypeId).display }}）
                    </span>
                  </template>
                </div>
              </button>
            </div>
          </div>

          <div v-if="change.picked" class="notice info mt-12">
            改签后票价将重新计算，差价多退少补。
          </div>
        </div>
        <div class="modal-foot">
          <button class="btn" @click="change.open = false">取消</button>
          <button class="btn btn-primary" :disabled="!change.picked || change.submitting" @click="doChange">
            {{ change.submitting ? '处理中…' : '确认改签' }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import QRCode from 'qrcode'
import { api } from '../api'
import { ORDER_STATUS, TICKET_STATUS, money, toast, todayStr } from '../store'

const route = useRoute()
const router = useRouter()
const id = Number(route.params.id)
const detail = ref(null)
const loading = ref(false)
const qrTickets = ref([])
const seatTypes = ref([])

const change = reactive({
  open: false, date: '', seatTypeId: 1, loading: false,
  options: [], picked: null, submitting: false
})

onMounted(async () => {
  await load()
  const res = await api.seatTypes()
  seatTypes.value = res.data || []
})

async function load() {
  loading.value = true
  try {
    const res = await api.orderDetail(id)
    detail.value = res.data
    await buildQr()
  } finally {
    loading.value = false
  }
}

async function buildQr() {
  qrTickets.value = []
  const list = detail.value?.tickets || []
  if (!list.length) return
  const from = detail.value.order.fromStationName
  const to = detail.value.order.toStationName
  for (const t of list) {
    if (t.status !== 'VALID' && t.status !== 'USED') continue
    const payload = JSON.stringify({
      t: t.ticketNo, s: t.qrSign, d: t.travelDate, from, to, name: t.passengerName
    })
    try {
      const dataUrl = await QRCode.toDataURL(payload, {
        width: 190, margin: 1,
        color: { dark: '#12203c', light: '#ffffff' }
      })
      qrTickets.value.push({ id: t.id, ticket: t, dataUrl })
    } catch (e) { /* ignore */ }
  }
}

function fmt(t) { return t ? String(t).replace('T', ' ').slice(0, 16) : '' }
function today() { return todayStr(0) }
function payMethod(m) {
  return { MOCK: '模拟支付', ALIPAY: '支付宝', WECHAT: '微信支付', CHANGE_SUPPLEMENT: '改签补差价', WAITLIST_AUTO: '候补自动支付' }[m] || m
}

async function doPay() {
  try {
    await api.payOrder(id)
    toast('支付成功，已出票', 'success')
    await load()
  } catch (e) { /* handled */ }
}

async function doCancel() {
  if (!confirm('确认取消该订单？')) return
  try {
    await api.cancelOrder(id)
    toast('订单已取消', 'success')
    await load()
  } catch (e) { /* handled */ }
}

async function doRefund() {
  if (!confirm('确认申请退票？将按距发车时间扣除手续费。')) return
  try {
    const res = await api.refundOrder(id)
    toast(`退票成功：手续费 ¥${money(res.data.fee)}，退款 ¥${money(res.data.refundAmount)}`, 'success', 4000)
    await load()
  } catch (e) { /* ignore */ }
}

/* --------------------------- 改签 --------------------------- */
function openChange() {
  change.open = true
  change.date = detail.value.order.travelDate
  change.seatTypeId = Number(detail.value.order.seatTypeId)
  change.picked = null
  change.options = []
  searchChange()
}

async function searchChange() {
  change.loading = true
  change.picked = null
  try {
    const res = await api.search({
      fromStationId: detail.value.order.fromStationId,
      toStationId: detail.value.order.toStationId,
      date: change.date
    })
    change.options = res.data || []
  } catch (e) {
    change.options = []
  } finally {
    change.loading = false
  }
}

function offer(train, seatTypeId) {
  return train.seats?.find(s => s.seatTypeId === Number(seatTypeId))
}

async function doChange() {
  const o = change.picked
  if (!o) return
  change.submitting = true
  try {
    const res = await api.changeOrder({
      orderId: id,
      newTrainId: o.trainId,
      newTravelDate: change.date,
      newFromSeq: o.fromSeq,
      newToSeq: o.toSeq,
      newSeatTypeId: change.seatTypeId
    })
    change.open = false
    toast('改签成功，已生成新订单', 'success')
    router.push(`/orders/${res.data.order.id}`)
  } catch (e) { /* handled */ } finally {
    change.submitting = false
  }
}
</script>

<style scoped>
.trip-card { padding: 18px 20px; }
.trip-head { display: flex; align-items: center; }
.trip-path { display: flex; align-items: center; gap: 18px; margin-top: 16px; }
.p-node .p-time { font-size: 26px; font-weight: 700; letter-spacing: -.02em; }
.p-node .p-station { color: var(--text-2); font-size: 13.5px; }
.p-node.right { text-align: right; }
.p-line { flex: 1; text-align: center; }
.p-line .p-date { font-size: 12.5px; color: var(--muted); margin-bottom: 4px; }
.p-line .bar { display: block; height: 1.5px; background: linear-gradient(90deg, #d3dcec, #9fb4d6, #d3dcec); }

.qr-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(300px, 1fr)); gap: 16px; }
.qr-ticket { display: flex; gap: 16px; align-items: center; border: 1px solid var(--border); border-radius: 12px; padding: 14px; background: #fcfdff; }
.qr-img { width: 108px; height: 108px; border-radius: 8px; background: #fff; }
.qr-name { font-weight: 700; font-size: 15px; }
.qr-hint { padding: 10px 20px 16px; font-size: 12.5px; color: var(--muted); }

.fee-row { display: flex; justify-content: space-between; padding: 7px 0; font-size: 13.5px; color: var(--text-2); }
.fee-row.total { border-top: 1px dashed var(--border); margin-top: 6px; padding-top: 12px; font-weight: 700; color: var(--text); font-size: 15px; }
.discount { color: var(--success); }
.sub-block { margin-top: 14px; border-top: 1px solid var(--border); padding-top: 12px; }
.sub-row { display: grid; grid-template-columns: 1fr auto auto; gap: 14px; padding: 6px 0; font-size: 13px; align-items: center; }

.actions-bar {
  display: flex; gap: 12px; justify-content: flex-end; align-items: center;
  margin-top: 20px; padding: 16px 20px; background: #fff;
  border: 1px solid var(--border); border-radius: var(--radius); box-shadow: var(--shadow);
  position: sticky; bottom: 16px;
}

.change-list { display: flex; flex-direction: column; gap: 8px; }
.change-item {
  display: grid; grid-template-columns: 78px 1fr auto; gap: 12px; align-items: center;
  text-align: left; padding: 11px 13px; border: 1px solid var(--border);
  border-radius: 10px; background: #fcfdff; cursor: pointer; font-family: inherit;
  transition: all .15s;
}
.change-item:hover:not(:disabled) { border-color: #c7d8f7; }
.change-item.active { border-color: var(--brand); background: #f5f9ff; box-shadow: 0 0 0 3px rgba(22,86,214,.07); }
.change-item:disabled { opacity: .5; cursor: not-allowed; }
.ci-no { font-weight: 700; font-size: 15px; }
.ci-time { font-size: 13px; color: var(--text-2); }
.ci-price { font-weight: 600; }

@media (max-width: 700px) {
  .trip-path { gap: 10px; }
  .p-node .p-time { font-size: 21px; }
  .actions-bar { position: static; flex-wrap: wrap; }
}
</style>