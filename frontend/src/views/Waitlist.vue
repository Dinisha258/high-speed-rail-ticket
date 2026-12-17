<template>
  <div class="page">
    <div class="row between">
      <h2 style="font-size: 20px">候补购票</h2>
      <span class="muted small">有人退票时，系统按排队号自动派票</span>
    </div>

    <div class="wl-grid mt-16">
      <!-- 登记表单 -->
      <div class="card">
        <div class="card-head"><h3>登记候补</h3></div>
        <div class="card-body">
          <div class="field">
            <label>车次</label>
            <select v-model="form.trainId" class="select" @change="onTrainChange">
              <option :value="null">请选择车次</option>
              <option v-for="t in trains" :key="t.id" :value="t.id">{{ t.trainNo }}</option>
            </select>
          </div>

          <div class="field mt-12">
            <label>乘车日期</label>
            <input v-model="form.travelDate" type="date" class="input" :min="minDate" />
          </div>

          <div class="row mt-12" style="gap: 10px">
            <div class="field" style="flex: 1">
              <label>上车站</label>
              <select v-model.number="form.fromSeq" class="select" :disabled="!stops.length">
                <option v-for="s in fromStops" :key="s.seq" :value="s.seq">{{ s.stationName }}</option>
              </select>
            </div>
            <div class="field" style="flex: 1">
              <label>下车站</label>
              <select v-model.number="form.toSeq" class="select" :disabled="!stops.length">
                <option v-for="s in toStops" :key="s.seq" :value="s.seq">{{ s.stationName }}</option>
              </select>
            </div>
          </div>

          <div class="row mt-12" style="gap: 10px">
            <div class="field" style="flex: 1">
              <label>席别</label>
              <select v-model.number="form.seatTypeId" class="select">
                <option v-for="s in seatTypes" :key="s.id" :value="s.id">{{ s.name }}</option>
              </select>
            </div>
            <div class="field" style="flex: 1">
              <label>乘车人</label>
              <select v-model.number="form.passengerId" class="select">
                <option :value="null">请选择</option>
                <option v-for="p in passengers" :key="p.id" :value="p.id">{{ p.name }}</option>
              </select>
            </div>
          </div>

          <div class="notice info mt-12">
            <span>ⓘ</span>
            <div>候补截止时间默认「发车前 2 小时」。兑现时按当时票价自动出票。</div>
          </div>

          <button class="btn btn-primary btn-block mt-16" :disabled="submitting" @click="submit">
            {{ submitting ? '提交中…' : '提交候补登记' }}
          </button>
        </div>
      </div>

      <!-- 列表 -->
      <div class="card">
        <div class="card-head"><h3>我的候补（{{ list.length }}）</h3></div>
        <div v-if="loading" class="loading"><div class="spinner"></div>加载中…</div>
        <div v-else-if="!list.length" class="empty" style="padding: 40px 20px">
          <div class="icon">🕐</div>
          <div>暂无候补记录</div>
        </div>
        <div v-else class="wl-list">
          <div v-for="w in list" :key="w.id" class="wl-item">
            <div class="wl-top">
              <div class="row" style="gap: 8px">
                <strong>{{ w.trainNo }}</strong>
                <span class="tag gray">{{ w.seatTypeName }}</span>
                <span class="tag" :class="WAITLIST_STATUS[w.status]?.cls">{{ WAITLIST_STATUS[w.status]?.text }}</span>
              </div>
              <span class="small muted mono">#{{ w.queueNo }}</span>
            </div>
            <div class="wl-path">
              {{ w.fromStationName }} → {{ w.toStationName }}
              <span class="muted small"> · {{ w.travelDate }}</span>
            </div>
            <div class="row between mt-8">
              <span class="small muted">
                {{ w.passengerName }} · 截止 {{ fmt(w.expireAt) }}
              </span>
              <div class="row" style="gap: 6px">
                <router-link v-if="w.status === 'MATCHED' && w.matchedOrderId"
                             :to="`/orders/${w.matchedOrderId}`" class="btn btn-sm btn-primary">查看订单</router-link>
                <button v-if="w.status === 'WAITING'" class="btn btn-sm btn-danger" @click="cancel(w)">取消</button>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { api } from '../api'
import { WAITLIST_STATUS, toast, todayStr } from '../store'

const trains = ref([])
const seatTypes = ref([])
const passengers = ref([])
const stops = ref([])
const list = ref([])
const loading = ref(false)
const submitting = ref(false)
const minDate = todayStr(0)

const form = reactive({
  trainId: null,
  travelDate: todayStr(1),
  fromSeq: null,
  toSeq: null,
  seatTypeId: 1,
  passengerId: null
})

const fromStops = computed(() => stops.value.slice(0, -1))
const toStops = computed(() => {
  if (form.fromSeq === null) return stops.value
  return stops.value.filter(s => s.seq > form.fromSeq)
})

onMounted(async () => {
  const [t, s, p] = await Promise.all([api.trains(), api.seatTypes(), api.passengers()])
  trains.value = t.data || []
  seatTypes.value = s.data || []
  passengers.value = p.data || []
  if (passengers.value.length === 1) form.passengerId = passengers.value[0].id
  await load()
})

async function onTrainChange() {
  stops.value = []
  form.fromSeq = null
  form.toSeq = null
  if (!form.trainId) return
  const res = await api.stops(form.trainId)
  stops.value = res.data || []
  if (stops.value.length >= 2) {
    form.fromSeq = stops.value[0].seq
    form.toSeq = stops.value[stops.value.length - 1].seq
  }
}

async function load() {
  loading.value = true
  try {
    const res = await api.waitlists()
    list.value = res.data.records || []
  } finally {
    loading.value = false
  }
}

function fmt(t) { return t ? String(t).replace('T', ' ').slice(0, 16) : '' }

async function submit() {
  if (!form.trainId) return toast('请选择车次', 'error')
  if (form.fromSeq === null || form.toSeq === null) return toast('请选择上下车站', 'error')
  if (form.fromSeq >= form.toSeq) return toast('下车站必须在上车站之后', 'error')
  if (!form.passengerId) return toast('请选择乘车人', 'error')

  submitting.value = true
  try {
    const res = await api.createWaitlist({ ...form })
    toast(`候补登记成功，排队号 #${res.data.queueNo}`, 'success')
    await load()
  } catch (e) { /* handled */ } finally {
    submitting.value = false
  }
}

async function cancel(w) {
  if (!confirm('确认取消该候补？')) return
  try {
    await api.cancelWaitlist(w.id)
    toast('候补已取消', 'success')
    await load()
  } catch (e) { /* handled */ }
}
</script>

<style scoped>
.wl-grid { display: grid; grid-template-columns: 380px 1fr; gap: 16px; align-items: start; }
.wl-list { padding: 8px 16px 16px; display: flex; flex-direction: column; gap: 10px; }
.wl-item { border: 1px solid var(--border); border-radius: 12px; padding: 12px 14px; background: #fcfdff; }
.wl-top { display: flex; justify-content: space-between; align-items: center; }
.wl-path { margin-top: 7px; font-size: 13.5px; color: var(--text-2); }

@media (max-width: 900px) {
  .wl-grid { grid-template-columns: 1fr; }
}
</style>