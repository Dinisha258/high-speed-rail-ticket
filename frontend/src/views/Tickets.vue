<template>
  <div class="page">
    <div class="row between">
      <h2 style="font-size: 20px">我的车票</h2>
      <span class="muted small">电子客票由 HMAC-SHA256 签名，闸机端验签后核销</span>
    </div>

    <div v-if="loading" class="loading"><div class="spinner"></div>加载中…</div>

    <div v-else-if="!tickets.length" class="card empty mt-16">
      <div class="icon">🎫</div>
      <div>还没有车票</div>
      <router-link to="/" class="btn btn-sm btn-primary mt-12" style="display:inline-flex">去购票</router-link>
    </div>

    <div v-else class="ticket-grid mt-16">
      <div v-for="t in tickets" :key="t.id" class="ticket card" :class="{ used: t.status !== 'VALID' }">
        <div class="tk-strip"></div>
        <div class="tk-body">
          <div class="tk-left">
            <div class="tk-train">
              <strong>{{ t.trainNo }}</strong>
              <span class="tag gray">{{ t.seatTypeName }}</span>
            </div>
            <div class="tk-path">
              <div>
                <div class="tk-st">{{ t.fromStationName }}</div>
                <div class="small muted">{{ t.travelDate }}</div>
              </div>
              <div class="tk-arrow">→</div>
              <div style="text-align:right">
                <div class="tk-st">{{ t.toStationName }}</div>
                <div class="small muted">{{ t.carriageNo }}车 {{ t.seatNo }}</div>
              </div>
            </div>
            <div class="tk-meta">
              <span>{{ t.passengerName }}</span>
              <span class="muted small mono">{{ t.idCard }}</span>
            </div>
            <div class="row mt-8" style="gap:8px">
              <span class="tag" :class="TICKET_STATUS[t.status]?.cls">{{ TICKET_STATUS[t.status]?.text }}</span>
              <span class="small muted mono">¥{{ money(t.amount) }}</span>
            </div>
          </div>
          <div class="tk-qr">
            <img v-if="qr[t.id]" :src="qr[t.id]" alt="二维码" />
            <div v-else class="qr-ph">二维码<br />加载中</div>
          </div>
        </div>
        <div class="tk-foot">
          <span class="small muted mono">{{ t.ticketNo }}</span>
          <router-link :to="`/orders/${t.orderId}`" class="small">查看订单 ›</router-link>
        </div>
      </div>
    </div>

    <div class="notice info mt-24">
      <span>ⓘ</span>
      <div>
        乘车当天凭二维码进站。可进入 <router-link to="/gate">闸机模拟</router-link> 页面扫码核销，
        同一张票只能核销一次，签名不符会被拒绝。
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import QRCode from 'qrcode'
import { api } from '../api'
import { TICKET_STATUS, money } from '../store'

const tickets = ref([])
const qr = ref({})
const loading = ref(false)

onMounted(load)

async function load() {
  loading.value = true
  try {
    const res = await api.tickets({ page: 1, size: 50 })
    tickets.value = res.data.records || []
    for (const t of tickets.value) {
      const payload = JSON.stringify({
        t: t.ticketNo, s: t.qrSign, d: t.travelDate,
        from: t.fromStationName, to: t.toStationName, name: t.passengerName
      })
      try {
        qr.value[t.id] = await QRCode.toDataURL(payload, { width: 200, margin: 1, color: { dark: '#12203c', light: '#ffffff' } })
      } catch (e) { /* ignore */ }
    }
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.ticket-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(360px, 1fr)); gap: 16px; }
.ticket { position: relative; overflow: hidden; display: flex; flex-direction: column; }
.ticket.used { opacity: .72; }
.tk-strip { height: 4px; background: linear-gradient(90deg, var(--brand), #4f8ef7 60%, var(--accent)); }
.tk-body { display: flex; gap: 14px; padding: 16px 18px 10px; }
.tk-left { flex: 1; min-width: 0; }
.tk-train { display: flex; align-items: center; gap: 8px; font-size: 16px; }
.tk-path { display: flex; align-items: center; gap: 10px; margin-top: 10px; }
.tk-st { font-size: 15px; font-weight: 650; }
.tk-arrow { color: var(--brand); }
.tk-meta { display: flex; gap: 10px; align-items: baseline; margin-top: 10px; font-size: 13px; }
.tk-qr img { width: 104px; height: 104px; border-radius: 8px; }
.qr-ph {
  width: 104px; height: 104px; border-radius: 8px; background: #f4f6fb;
  display: grid; place-items: center; font-size: 11px; color: var(--muted); text-align: center;
}
.tk-foot {
  display: flex; justify-content: space-between; align-items: center;
  padding: 9px 18px; border-top: 1px dashed var(--border); background: #fafbfe;
}

@media (max-width: 620px) {
  .ticket-grid { grid-template-columns: 1fr; }
  .tk-qr img, .qr-ph { width: 84px; height: 84px; }
}
</style>