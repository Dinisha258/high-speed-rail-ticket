<template>
  <div class="page">
    <div class="row between">
      <h2 style="font-size: 20px">座位占用甘特图</h2>
      <span class="muted small">X 轴站序 · Y 轴物理座位 · 色块表示区间占用</span>
    </div>

    <AdminTabs />

    <div class="card filters">
      <div class="field" style="width: 160px">
        <label>车次</label>
        <select v-model.number="trainId" class="select" @change="load">
          <option v-for="t in trains" :key="t.id" :value="t.id">{{ t.trainNo }}</option>
        </select>
      </div>
      <div class="field" style="width: 170px">
        <label>乘车日期</label>
        <input v-model="date" type="date" class="input" :min="today()" @change="load" />
      </div>
      <div class="field" style="width: 130px">
        <label>车厢筛选</label>
        <select v-model.number="carriageFilter" class="select">
          <option :value="0">全部车厢</option>
          <option v-for="c in carriages" :key="c" :value="c">{{ c }} 车</option>
        </select>
      </div>
      <div class="spacer"></div>
      <div class="legend-inline small muted">
        <span><i class="sw free"></i>空闲</span>
        <span><i class="sw used" style="background:#1656d6"></i>被占用</span>
        <span>首尾相接不算冲突</span>
      </div>
    </div>

    <div v-if="loading" class="loading"><div class="spinner"></div>加载中…</div>

    <template v-else-if="gantt">
      <div class="card mt-16 gantt-card">
        <div class="gantt-head">
          <div>
            <strong style="font-size: 16px">{{ gantt.trainNo }}</strong>
            <span class="muted small" style="margin-left: 8px">{{ gantt.travelDate }}</span>
          </div>
          <div class="muted small">
            共 {{ gantt.stations.length }} 站 · {{ rows.length }} 个座位 · {{ gantt.segments.length }} 条占用记录
          </div>
        </div>

        <div v-if="!rows.length" class="empty" style="padding: 40px">
          <div class="icon">▦</div>
          <div>该车次该日期还没有任何售出记录</div>
          <div class="small muted mt-8">先到「车票预订」买几张票，这里就会出现区间色块</div>
        </div>

        <div v-else class="gantt-scroll">
          <div class="gantt" :style="{ '--cols': gantt.stations.length - 1 }">
            <!-- 表头：数据行有 N-1 个区间列，表头需要覆盖 N 个站点（最后一个站贴在最右边） -->
            <div class="g-row header">
              <div class="g-seat-label">座位</div>
              <div v-for="(s, i) in stationsHead" :key="i" class="g-station">
                <span class="st-name">{{ s }}</span>
                <span class="st-seq">{{ gantt.seqs[i] }}</span>
              </div>
              <div class="g-station-end">
                <span class="st-name">{{ lastStation }}</span>
                <span class="st-seq">{{ lastSeq }}</span>
              </div>
            </div>

            <!-- 每行座位 -->
            <div v-for="row in rows" :key="row.seatId" class="g-row">
              <div class="g-seat-label">
                <span class="car">{{ row.carriageNo }}车</span>
                <strong>{{ row.seatNo }}</strong>
              </div>
              <div v-for="(cell, i) in row.cells" :key="i"
                   class="g-cell"
                   :class="{ used: cell.covered, start: cell.isStart, end: cell.isEnd }"
                   :style="cell.covered ? { background: cell.color, color: '#fff' } : null"
                   :title="cell.covered ? `${cell.name} ${gantt.stations[cell.startSeq]}→${gantt.stations[cell.endSeq]}` : '空闲'">
                <span v-if="cell.isStart" class="cell-text">{{ cell.name }}</span>
              </div>
            </div>
          </div>
        </div>

        <div class="gantt-foot">
          <div class="muted small">
            说明：一个色块表示「某座位在这个区间被某位乘客占用」。同一行出现多个不重叠色块，
            说明这把椅子被分段卖给了多位乘客 —— 这正是区间复用的直观体现。
          </div>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { api } from '../../api'
import { todayStr, toast } from '../../store'
import AdminTabs from '../../components/AdminTabs.vue'

const trains = ref([])
const trainId = ref(1)
const date = ref(todayStr(3))
const gantt = ref(null)
const loading = ref(false)
const carriageFilter = ref(0)

const today = () => todayStr(0)

/** 表头站点：前 N-1 个占满区间列，最后一个贴右边 */
const stationsHead = computed(() => (gantt.value?.stations || []).slice(0, -1))
const lastStation = computed(() => (gantt.value?.stations || []).slice(-1)[0] || '')
const lastSeq = computed(() => {
  const arr = gantt.value?.seqs || []
  return arr.length ? arr[arr.length - 1] : ''
})

const carriages = computed(() => {
  const set = new Set()
  ;(gantt.value?.segments || []).forEach(s => set.add(s.carriageNo))
  return [...set].sort((a, b) => a - b)
})

const PALETTE = [
  '#1656d6', '#0b7fbf', '#12a150', '#d98200', '#7c3aed',
  '#c2185b', '#00897b', '#e64a19', '#5e35b1', '#1976d2'
]

const rows = computed(() => {
  if (!gantt.value) return []
  const segs = gantt.value.segments || []
  if (!segs.length) return []

  // 按座位归并
  const bySeat = new Map()
  for (const s of segs) {
    if (carriageFilter.value && s.carriageNo !== carriageFilter.value) continue
    if (!bySeat.has(s.seatId)) {
      bySeat.set(s.seatId, { seatId: s.seatId, carriageNo: s.carriageNo, seatNo: s.seatNo, segs: [] })
    }
    bySeat.get(s.seatId).segs.push(s)
  }

  const seqs = gantt.value.seqs
  const colorOf = new Map()
  let ci = 0

  const list = [...bySeat.values()].sort((a, b) =>
    a.carriageNo - b.carriageNo || a.seatNo.localeCompare(b.seatNo))

  return list.map(row => {
    const cells = []
    for (let i = 0; i < seqs.length - 1; i++) {
      const from = seqs[i], to = seqs[i + 1]
      const hit = row.segs.find(g => g.startSeq <= from && g.endSeq >= to)
      if (hit) {
        const key = hit.orderNo || hit.passengerName || 'x'
        if (!colorOf.has(key)) { colorOf.set(key, PALETTE[ci++ % PALETTE.length]) }
        cells.push({
          covered: true,
          isStart: hit.startSeq === from,
          isEnd: hit.endSeq === to,
          name: hit.passengerName || '—',
          startSeq: hit.startSeq,
          endSeq: hit.endSeq,
          color: colorOf.get(key)
        })
      } else {
        cells.push({ covered: false })
      }
    }
    return { ...row, cells }
  })
})

onMounted(async () => {
  const res = await api.trains()
  trains.value = res.data || []
  if (trains.value.length) trainId.value = trains.value[0].id
  await load()
})

async function load() {
  loading.value = true
  try {
    const res = await api.gantt({ trainId: trainId.value, date: date.value })
    gantt.value = res.data
    carriageFilter.value = 0
  } catch (e) {
    toast(e.message || '加载失败', 'error')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.filters { display: flex; align-items: flex-end; gap: 14px; padding: 14px 18px; flex-wrap: wrap; }
.filters .input, .filters .select { height: 34px; font-size: 13px; }
.legend-inline { display: flex; gap: 12px; align-items: center; }
.sw { display: inline-block; width: 12px; height: 12px; border-radius: 3px; margin-right: 5px; vertical-align: -1px; }
.sw.free { background: #f4f6fb; border: 1px solid var(--border); }

.gantt-card { padding-bottom: 6px; }
.gantt-head {
  display: flex; align-items: baseline; justify-content: space-between;
  padding: 15px 18px; border-bottom: 1px solid var(--border);
}
.gantt-scroll { overflow: auto; max-height: min(780px, calc(100vh - 360px)); padding: 12px 18px 4px; }

.gantt { min-width: 640px; }
.g-row { display: grid; grid-template-columns: 96px repeat(var(--cols), minmax(52px, 1fr)); gap: 3px; margin-bottom: 3px; }
.g-row.header { position: sticky; top: 0; background: #fff; z-index: 2; padding-bottom: 6px; }
.g-station-end {
  position: absolute; right: 0; top: 0;
  text-align: right; font-size: 11px; line-height: 1.3;
  padding-right: 1px; white-space: nowrap;
}
.g-seat-label {
  display: flex; align-items: center; gap: 5px; font-size: 11.5px; color: var(--text-2);
  padding-right: 6px; white-space: nowrap; overflow: hidden;
}
.g-seat-label .car { color: var(--muted); font-size: 10.5px; }
.g-station { text-align: center; font-size: 11px; line-height: 1.3; padding: 2px 0; }
.st-name { display: block; color: var(--text-2); font-weight: 600; }
.st-seq { display: block; color: var(--muted); font-size: 10px; }

.g-cell {
  height: 26px; border-radius: 5px; background: #f4f6fb;
  border: 1px solid #edf0f7; position: relative; overflow: hidden;
  transition: filter .15s;
}
.g-cell.used { border-color: transparent; }
.g-cell.used:hover { filter: brightness(1.08); }
.cell-text {
  display: block; font-size: 10.5px; line-height: 26px; padding: 0 5px;
  white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
}

.gantt-foot { padding: 12px 18px 14px; border-top: 1px solid var(--border); }
</style>