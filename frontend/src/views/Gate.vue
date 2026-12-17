<template>
  <div class="page narrow">
    <div class="row between">
      <h2 style="font-size: 20px">闸机核销模拟</h2>
      <span class="muted small">验签 → 状态校验 → 一次性核销</span>
    </div>

    <div class="gate-grid mt-16">
      <!-- 扫码区 -->
      <div class="card">
        <div class="card-head"><h3>扫码 / 输入车票</h3></div>
        <div class="card-body">
          <div class="scanner">
            <div class="scan-frame">
              <div class="scan-line"></div>
              <div class="scan-text">QR</div>
            </div>
          </div>

          <div class="field mt-16">
            <label>车票号</label>
            <input v-model.trim="ticketNo" class="input mono" placeholder="如 T20261209123456" />
          </div>
          <div class="field mt-12">
            <label>签名（扫码自动填入，也可手动粘贴）</label>
            <input v-model.trim="sign" class="input mono" placeholder="HMAC-SHA256 签名" />
          </div>

          <div class="row mt-16" style="gap: 10px">
            <button class="btn btn-primary" style="flex:1" :disabled="verifying" @click="verify">
              {{ verifying ? '核销中…' : '模拟扫码核销' }}
            </button>
            <button class="btn" @click="fillFromTicket">从我的车票填入</button>
          </div>

          <div class="row mt-12" style="gap: 10px">
            <button class="btn btn-sm" @click="useDemoTicket">生成今日演示车票</button>
            <button class="btn btn-sm" @click="forget">清空</button>
          </div>

          <div v-if="result" class="result mt-16" :class="result.ok ? 'ok' : 'bad'">
            <div class="res-icon">{{ result.ok ? '✓' : '✕' }}</div>
            <div>
              <div class="res-title">{{ result.ok ? '核销成功' : '核销失败' }}</div>
              <div class="small">{{ result.message }}</div>
              <div v-if="result.detail" class="small muted mt-8">{{ result.detail }}</div>
            </div>
          </div>
        </div>
      </div>

      <!-- 我的车票 -->
      <div class="card">
        <div class="card-head">
          <h3>我的车票</h3>
          <button class="btn btn-sm btn-ghost" @click="loadTickets">刷新</button>
        </div>
        <div v-if="!tickets.length" class="empty" style="padding: 40px 20px">
          <div class="icon">🎫</div>
          <div class="small">暂无车票，可先生成一张今日演示车票</div>
        </div>
        <div v-else class="ticket-mini-list">
          <button v-for="t in tickets" :key="t.id" class="ticket-mini" :class="{ used: t.status !== 'VALID' }"
                  @click="pickTicket(t)">
            <div class="row between">
              <div class="row" style="gap: 8px">
                <strong>{{ t.trainNo }}</strong>
                <span class="tag gray">{{ t.seatTypeName }}</span>
                <span class="tag" :class="TICKET_STATUS[t.status]?.cls">{{ TICKET_STATUS[t.status]?.text }}</span>
              </div>
              <span class="small muted">{{ t.travelDate }}</span>
            </div>
            <div class="small muted mt-8">
              {{ t.fromStationName }} → {{ t.toStationName }} · {{ t.carriageNo }}车 {{ t.seatNo }}
            </div>
            <div class="small mono muted mt-8">{{ t.ticketNo }}</div>
          </button>
        </div>
      </div>
    </div>

    <div class="notice info mt-24">
      <span>ⓘ</span>
      <div>
        闸机不依赖登录令牌，而是用「票号 + HMAC-SHA256 签名」自证：
        服务端按票面信息重新计算签名并与提交值比对，签名不符即判定伪造；
        核销使用带状态守卫的 UPDATE，保证一张票只能进站一次。
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { api } from '../api'
import { TICKET_STATUS, toast, auth } from '../store'

const ticketNo = ref('')
const sign = ref('')
const verifying = ref(false)
const result = ref(null)
const tickets = ref([])

onMounted(() => { if (auth.isLogin) loadTickets() })

async function loadTickets() {
  try {
    const res = await api.tickets({ page: 1, size: 50 })
    tickets.value = res.data.records || []
  } catch (e) { /* ignore */ }
}

function pickTicket(t) {
  ticketNo.value = t.ticketNo
  sign.value = t.qrSign
  result.value = null
}

async function fillFromTicket() {
  const t = tickets.value.find(x => x.status === 'VALID')
  if (!t) return toast('没有可用的车票', 'error')
  pickTicket(t)
}

async function useDemoTicket() {
  try {
    const res = await api.demoTicket()
    const t = res.data.tickets?.[0]
    if (t) {
      ticketNo.value = t.ticketNo
      sign.value = t.qrSign
    }
    toast('已生成今日演示车票', 'success')
    await loadTickets()
  } catch (e) { /* handled */ }
}

async function verify() {
  if (!ticketNo.value) return toast('请输入车票号', 'error')
  verifying.value = true
  result.value = null
  try {
    const res = await api.gateVerify({ ticketNo: ticketNo.value, sign: sign.value })
    result.value = {
      ok: true,
      message: res.message,
      detail: `乘客：${res.data.passengerName} · ${res.data.travelDate} · 状态 ${res.data.status}`
    }
    await loadTickets()
  } catch (e) {
    result.value = { ok: false, message: e.message || '核销失败' }
  } finally {
    verifying.value = false
  }
}

function forget() {
  ticketNo.value = ''
  sign.value = ''
  result.value = null
}
</script>

<style scoped>
.gate-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; align-items: start; }

.scanner { display: grid; place-items: center; padding: 10px 0 4px; }
.scan-frame {
  position: relative; width: 150px; height: 150px; border-radius: 16px;
  background: linear-gradient(180deg, #0b1f4d, #12203c);
  display: grid; place-items: center; overflow: hidden;
  box-shadow: 0 12px 30px -14px rgba(11, 31, 77, .8);
}
.scan-line {
  position: absolute; left: 12%; right: 12%; height: 2px;
  background: linear-gradient(90deg, transparent, #4ade80, transparent);
  animation: scan 2s ease-in-out infinite;
}
@keyframes scan { 0%,100% { top: 18%; } 50% { top: 80%; } }
.scan-text { color: rgba(255,255,255,.35); font-size: 30px; font-weight: 700; letter-spacing: 3px; }

.result { display: flex; gap: 12px; padding: 13px 15px; border-radius: 12px; align-items: flex-start; }
.result.ok { background: var(--success-soft); color: #0b6b36; }
.result.bad { background: var(--danger-soft); color: #9b2529; }
.res-icon { font-size: 18px; font-weight: 700; }
.res-title { font-weight: 700; font-size: 14px; }

.ticket-mini-list { padding: 10px 14px 16px; display: flex; flex-direction: column; gap: 8px; max-height: 460px; overflow: auto; }
.ticket-mini {
  text-align: left; border: 1px solid var(--border); border-radius: 10px;
  background: #fcfdff; padding: 10px 12px; cursor: pointer; font-family: inherit; transition: all .15s;
}
.ticket-mini:hover { border-color: #c7d8f7; background: #f5f9ff; }
.ticket-mini.used { opacity: .6; }

@media (max-width: 860px) {
  .gate-grid { grid-template-columns: 1fr; }
}
</style>