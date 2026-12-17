<template>
  <div class="page">
    <!-- 查询条件条 -->
    <div class="search-bar card">
      <div class="row wrap" style="gap: 10px">
        <div class="trip">
          <strong>{{ fromName }}</strong>
          <span class="arrow">→</span>
          <strong>{{ toName }}</strong>
        </div>
        <span class="tag gray">{{ dateLabel }}</span>
        <div class="spacer"></div>
        <div class="date-nav">
          <button class="btn btn-sm" @click="shiftDate(-1)">‹ 前一天</button>
          <input v-model="date" type="date" class="input" style="width: 150px" :min="minDate" @change="load" />
          <button class="btn btn-sm" @click="shiftDate(1)">后一天 ›</button>
        </div>
      </div>
    </div>

    <!-- 结果 -->
    <div v-if="loading" class="loading"><div class="spinner"></div>正在查询余票…</div>

    <template v-else>
      <div class="result-head">
        <span class="muted">共 <strong class="mono">{{ trains.length }}</strong> 趟车次</span>
        <span class="muted small hide-mobile">余票按「实际乘坐区间」统计，不同区间余票数量不同</span>
      </div>

      <div v-if="!trains.length" class="card empty">
        <div class="icon">🚄</div>
        <div>该区间当天没有开行的高铁，换个日期或车站试试</div>
        <div class="small mt-8">也可以到 <router-link to="/waitlist">候补购票</router-link> 登记需求</div>
      </div>

      <div v-for="t in trains" :key="t.trainId" class="train-card card">
        <div class="train-main">
          <div class="train-no">
            <span class="g-badge">{{ t.trainType }}</span>
            <strong>{{ t.trainNo }}</strong>
          </div>

          <div class="times">
            <div class="time-block">
              <div class="t">{{ t.departTime }}</div>
              <div class="s">{{ t.fromStationName }}</div>
            </div>
            <div class="duration">
              <div class="line">
                <span class="dot"></span>
                <span class="bar"></span>
                <span class="dot"></span>
              </div>
              <div class="dur-text">{{ t.duration }}</div>
              <div class="small muted">{{ t.distanceKm }} km</div>
            </div>
            <div class="time-block right">
              <div class="t">{{ t.arriveTime }}<sup v-if="t.crossDay" class="nextday">+1</sup></div>
              <div class="s">{{ t.toStationName }}</div>
            </div>
          </div>
        </div>

        <div class="seats">
          <button
            v-for="s in t.seats" :key="s.seatTypeId"
            class="seat-offer"
            :class="{ disabled: s.available === 0 }"
            :disabled="s.available === 0"
            @click="goBooking(t, s)">
            <div class="seat-name">
              {{ s.seatTypeName }}
              <span v-if="s.factor && Number(s.factor) < 1" class="tag orange tiny">折</span>
              <span v-if="s.factor && Number(s.factor) > 1" class="tag red tiny">上浮</span>
            </div>
            <div class="seat-price mono">
              ¥{{ money(s.price) }}
              <em v-if="s.factor && Number(s.factor) !== 1" class="origin">¥{{ money(s.basePrice) }}</em>
            </div>
            <div class="seat-avail" :class="s.available === 0 ? 'none' : s.display === '有' ? 'plenty' : 'few'">
              {{ s.display === '有' ? '有票' : s.display === '无' ? '无票' : `余 ${s.display} 张` }}
            </div>
          </button>
        </div>
      </div>
    </template>

    <!-- 座位占用说明 -->
    <div class="notice info mt-24">
      <span>ⓘ</span>
      <div>
        同一座位在不同区间可以卖给不同乘客：北京南→济南西的三位乘客各占一段，
        只要区间不重叠就能同座。因此「北京南→上海虹桥」和「济南西→南京南」的余票数往往不同。
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '../api'
import { money, toast, todayStr } from '../store'

const route = useRoute()
const router = useRouter()

const trains = ref([])
const loading = ref(false)
const stations = ref([])
const date = ref(route.query.date || todayStr(1))
const fromId = ref(Number(route.query.from))
const toId = ref(Number(route.query.to))
const minDate = todayStr(0)

const fromName = computed(() => stationName(fromId.value))
const toName = computed(() => stationName(toId.value))

const dateLabel = computed(() => {
  const d = new Date(date.value + 'T00:00:00')
  const names = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
  return `${date.value} ${names[d.getDay()]}`
})

function stationName(id) {
  const s = stations.value.find(x => x.id === id)
  return s ? s.name : '—'
}

onMounted(async () => {
  const res = await api.stations()
  stations.value = res.data || []
  await load()
})

watch(() => route.query, async () => {
  fromId.value = Number(route.query.from)
  toId.value = Number(route.query.to)
  date.value = route.query.date || date.value
  await load()
})

async function load() {
  if (!fromId.value || !toId.value) return
  loading.value = true
  try {
    const res = await api.search({ fromStationId: fromId.value, toStationId: toId.value, date: date.value })
    trains.value = res.data || []
  } catch (e) {
    trains.value = []
  } finally {
    loading.value = false
  }
}

function shiftDate(delta) {
  const d = new Date(date.value + 'T00:00:00')
  d.setDate(d.getDate() + delta)
  const v = d.toISOString().slice(0, 10)
  if (v < minDate) return toast('不能查询过去的日期', 'error')
  date.value = v
  load()
}

function goBooking(train, seat) {
  router.push({
    name: 'booking',
    params: { trainId: train.trainId },
    query: {
      date: date.value,
      fromSeq: train.fromSeq,
      toSeq: train.toSeq,
      seatTypeId: seat.seatTypeId,
      from: train.fromStationId,
      to: train.toStationId
    }
  })
}
</script>

<style scoped>
.search-bar { padding: 14px 18px; margin-bottom: 18px; }
.trip { display: flex; align-items: center; gap: 8px; font-size: 15px; }
.trip .arrow { color: var(--brand); }
.date-nav { display: flex; align-items: center; gap: 8px; }
.date-nav .input { height: 32px; font-size: 13px; }

.result-head { display: flex; align-items: baseline; justify-content: space-between; margin-bottom: 10px; }

.train-card {
  display: grid; grid-template-columns: minmax(360px, 1.15fr) 1.6fr;
  gap: 20px; padding: 18px 20px; margin-bottom: 12px;
  transition: box-shadow .16s, border-color .16s;
}
.train-card:hover { border-color: #cfdcf5; box-shadow: var(--shadow-lg); }

.train-main { display: flex; align-items: center; gap: 18px; }
.train-no { display: flex; flex-direction: column; gap: 5px; min-width: 74px; }
.train-no strong { font-size: 17px; letter-spacing: .3px; }
.g-badge {
  display: inline-grid; place-items: center; width: 24px; height: 24px;
  border-radius: 7px; background: var(--brand-soft); color: var(--brand);
  font-size: 12px; font-weight: 700;
}

.times { display: flex; align-items: center; gap: 14px; flex: 1; }
.time-block .t { font-size: 22px; font-weight: 700; letter-spacing: -.02em; line-height: 1.25; }
.time-block .s { font-size: 12.5px; color: var(--muted); }
.time-block.right { text-align: right; }
.nextday { font-size: 10px; color: var(--accent); margin-left: 2px; }

.duration { flex: 1; text-align: center; min-width: 90px; }
.duration .line { display: flex; align-items: center; gap: 4px; }
.duration .dot { width: 6px; height: 6px; border-radius: 50%; background: #c3cfe4; }
.duration .bar { flex: 1; height: 1.5px; background: linear-gradient(90deg, #c3cfe4, #9fb4d6, #c3cfe4); }
.duration .dur-text { font-size: 12px; color: var(--text-2); margin-top: 5px; }

.seats { display: grid; grid-template-columns: repeat(3, 1fr); gap: 9px; }
.seat-offer {
  border: 1px solid var(--border); background: #fcfdff; border-radius: 11px;
  padding: 10px 12px; cursor: pointer; font-family: inherit; text-align: left;
  transition: all .15s; display: flex; flex-direction: column; gap: 3px;
}
.seat-offer:hover:not(.disabled) {
  border-color: var(--brand); background: #f5f9ff;
  box-shadow: 0 0 0 3px rgba(22, 86, 214, .08);
}
.seat-offer.disabled { opacity: .55; cursor: not-allowed; background: #f7f8fb; }
.seat-name { font-size: 12.5px; color: var(--text-2); font-weight: 500; display: flex; align-items: center; gap: 5px; }
.tiny { padding: 0 6px; font-size: 10.5px; line-height: 17px; }
.seat-price { font-size: 16px; font-weight: 700; color: var(--text); }
.seat-price .origin { font-size: 11px; font-weight: 400; color: var(--muted); text-decoration: line-through; font-style: normal; margin-left: 3px; }
.seat-avail { font-size: 11.5px; }
.seat-avail.plenty { color: var(--success); }
.seat-avail.few { color: var(--warn); font-weight: 600; }
.seat-avail.none { color: var(--muted); }

@media (max-width: 900px) {
  .train-card { grid-template-columns: 1fr; gap: 14px; }
  .seats { grid-template-columns: repeat(3, 1fr); }
  .time-block .t { font-size: 19px; }
}
@media (max-width: 560px) {
  .train-main { flex-wrap: wrap; }
  .seats { grid-template-columns: 1fr; }
}
</style>