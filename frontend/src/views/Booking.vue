<template>
  <div class="page narrow">
    <div class="row between mt-8">
      <h2 style="font-size: 20px">确认订单</h2>
      <router-link :to="backLink" class="btn btn-sm btn-ghost">‹ 返回改选</router-link>
    </div>

    <!-- 行程信息 -->
    <div class="card trip-card mt-16">
      <div class="trip-top">
        <div class="train-no-lg">
          <span class="g-badge">G</span>
          <strong>{{ train?.trainNo || '—' }}</strong>
        </div>
        <div class="trip-date">{{ travelDate }} {{ weekName }}</div>
        <div class="spacer"></div>
        <span class="tag">{{ seatTypeName }}</span>
      </div>

      <div class="trip-path">
        <div class="p-node">
          <div class="p-time">{{ train?.departTime }}</div>
          <div class="p-station">{{ train?.fromStationName }}</div>
        </div>
        <div class="p-line">
          <div class="p-dur">{{ train?.duration }}</div>
          <div class="line"><span class="bar"></span></div>
          <div class="p-km muted small">{{ train?.distanceKm }} 公里</div>
        </div>
        <div class="p-node right">
          <div class="p-time">{{ train?.arriveTime }}</div>
          <div class="p-station">{{ train?.toStationName }}</div>
        </div>
      </div>
    </div>

    <div class="booking-grid mt-16">
      <!-- 左：乘车人 -->
      <div class="card">
        <div class="card-head">
          <h3>选择乘车人 <span class="muted small">（最多 5 人）</span></h3>
          <router-link to="/passengers" class="small">管理乘车人 ›</router-link>
        </div>
        <div class="card-body">
          <div v-if="!passengers.length" class="empty" style="padding: 28px 0">
            <div class="icon">👤</div>
            <div>还没有常用乘车人</div>
            <router-link to="/passengers" class="btn btn-sm btn-primary mt-12" style="display: inline-flex">添加乘车人</router-link>
          </div>

          <div v-else class="pax-list">
            <label v-for="p in passengers" :key="p.id" class="pax" :class="{ active: selectedIds.includes(p.id) }">
              <input type="checkbox" :value="p.id" v-model="selectedIds" :disabled="!selectedIds.includes(p.id) && selectedIds.length >= 5" />
              <div class="pax-info">
                <div class="pax-name">
                  {{ p.name }}
                  <span class="tag gray tiny">{{ paxType(p.passengerType) }}</span>
                </div>
                <div class="small muted">{{ p.idCard }}</div>
              </div>
              <div v-if="p.seatPref" class="small muted">{{ prefLabel(p.seatPref) }}</div>
            </label>
          </div>

          <div class="notice info mt-16" id="rule-tip">
            <span>ⓘ</span>
            <div>实名制：同一证件在同一车次同一日期只能购买一张车票。</div>
          </div>
        </div>
      </div>

      <!-- 右：座位 + 结算 -->
      <div class="col">
        <div class="card">
          <div class="card-head">
            <h3>座位</h3>
            <button class="btn btn-sm" @click="toggleSeatMap">{{ showMap ? '收起座位图' : '自选座位' }}</button>
          </div>
          <div class="card-body">
            <div class="seat-mode">
              <div class="mode-item" :class="{ on: !manualMode }">
                <div class="mi-title">自动分配</div>
                <div class="small muted">系统挑选区间不冲突的座位</div>
              </div>
              <div class="mode-item" :class="{ on: manualMode }">
                <div class="mi-title">自选座位</div>
                <div class="small muted">从座位图里挑选空闲座位</div>
              </div>
            </div>

            <div v-if="manualMode && chosenSeats.length" class="chosen mt-12">
              已选：
              <span v-for="(s, i) in chosenSeats" :key="s.id" class="chip active">
                {{ s.carriageNo }}车 {{ s.seatNo }}
                <button class="chip-x" @click="removeSeat(i)">×</button>
              </span>
            </div>

            <div v-if="showMap" class="seat-map-wrap mt-12">
              <div class="seat-map-head">
                <span class="small muted">
                  共 {{ seatStats.total }} 个座位 ·
                  已售 <strong class="sold-text">{{ seatStats.sold }}</strong> ·
                  可选 <strong class="free-text">{{ seatStats.free }}</strong>
                </span>
                <span class="row" style="gap: 10px" v-if="manualMode">
                  <span class="small muted">已选 {{ chosenSeats.length }} / 需 {{ selectedIds.length || 1 }}</span>
                </span>
              </div>

              <div v-if="mapLoading" class="loading" style="padding: 24px"><div class="spinner"></div>加载座位图…</div>
              <div v-else class="carriages">
                <div v-for="(cells, cno) in seatMap" :key="cno" class="carriage">
                  <div class="carriage-label">
                    {{ cno }} 车厢
                    <span class="small muted">（可售 {{ countFree(cells) }}）</span>
                  </div>
                  <div class="seat-grid">
                    <div v-for="row in seatRows(cells)" :key="row.no" class="seat-row">
                      <span class="row-no">{{ row.no }}</span>
                      <template v-for="(c, i) in row.seats" :key="c.id">
                        <span v-if="i === aisleAt(row.seats.length)" class="aisle-gap"></span>
                        <button
                          class="seat-cell"
                          :class="{ occupied: c.occupied, picked: !c.occupied && isPicked(c.id) }"
                          :disabled="c.occupied"
                          :aria-disabled="c.occupied"
                          :title="seatTitle(cno, c)"
                          @click="pickSeat(c)">
                          {{ c.seatNo.slice(-1) }}
                        </button>
                      </template>
                    </div>
                  </div>
                </div>
              </div>
              <div class="legend small muted">
                <span><i class="lg free"></i>可选</span>
                <span><i class="lg occ"></i>该区间已售（不可选）</span>
                <span><i class="lg pick"></i>已选</span>
              </div>
            </div>
          </div>
        </div>

        <div class="card">
          <div class="card-head"><h3>费用</h3></div>
          <div class="card-body">
            <div class="fee-row">
              <span>票价 <span class="muted small">（{{ seatTypeName }} × {{ selectedIds.length || 1 }}）</span></span>
              <span class="mono">¥{{ money(unitBase) }}</span>
            </div>
            <div v-if="factorText" class="fee-row">
              <span>动态定价</span>
              <span class="mono" :class="Number(priceInfo.factor) < 1 ? 'discount' : 'surcharge'">{{ factorText }}</span>
            </div>
            <div class="fee-total">
              <span>应付总额</span>
              <span class="mono total">¥{{ money(totalAmount) }}</span>
            </div>
            <button class="btn btn-accent btn-lg btn-block mt-16" :disabled="submitting || !selectedIds.length" @click="submit">
              {{ submitting ? '提交中…' : '提交订单' }}
            </button>
            <div class="small muted center mt-8">
              提交后请在 15 分钟内完成支付，超时自动释放座位
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- 提交成功 -->
    <div v-if="created" class="modal-mask" @click.self="() => {}">
      <div class="modal">
        <div class="modal-head">订单已创建</div>
        <div class="modal-body">
          <p>订单号 <strong class="mono">{{ created.order.orderNo }}</strong></p>
          <p class="muted small mt-8">
            {{ created.order.trainNo }} · {{ created.order.travelDate }} ·
            {{ created.order.fromStationName }} → {{ created.order.toStationName }}
          </p>
          <p class="mt-12">应付金额 <strong style="font-size: 20px; color: var(--accent)">¥{{ money(created.order.totalAmount) }}</strong></p>
        </div>
        <div class="modal-foot">
          <router-link :to="`/orders/${created.order.id}`" class="btn">稍后支付</router-link>
          <button class="btn btn-primary" @click="payNow">立即支付</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '../api'
import { money, toast, weekLabel } from '../store'

const route = useRoute()
const router = useRouter()

const trainId = Number(route.params.trainId)
const travelDate = route.query.date
const fromSeq = Number(route.query.fromSeq)
const toSeq = Number(route.query.toSeq)
const seatTypeId = Number(route.query.seatTypeId)
const fromStationId = Number(route.query.from)
const toStationId = Number(route.query.to)

const train = ref(null)
const passengers = ref([])
const selectedIds = ref([])
const seatMap = ref({})
const showMap = ref(false)
const mapLoading = ref(false)
const manualMode = ref(false)
const chosenSeats = ref([])
const submitting = ref(false)
const created = ref(null)
const priceInfo = ref({ price: 0, basePrice: 0, factor: 1 })
const seatTypeName = ref('')

const backLink = computed(() => ({
  name: 'search',
  query: { from: fromStationId, to: toStationId, date: travelDate }
}))

const weekName = computed(() => weekLabel(travelDate))
const unitBase = computed(() => Number(priceInfo.value.basePrice || 0))
const unitPrice = computed(() => Number(priceInfo.value.price || 0))
const count = computed(() => selectedIds.value.length || 1)
const totalAmount = computed(() => (unitPrice.value * count.value).toFixed(2))

const factorText = computed(() => {
  const f = Number(priceInfo.value.factor || 1)
  if (!f || Math.abs(f - 1) < 0.001) return ''
  const pct = ((f - 1) * 100).toFixed(0)
  return f < 1 ? `${pct}%（优惠）` : `+${pct}%（上浮）`
})

onMounted(async () => {
  await Promise.all([loadTrip(), loadPassengers()])
})

async function loadTrip() {
  const res = await api.search({ fromStationId, toStationId, date: travelDate })
  const t = (res.data || []).find(x => x.trainId === trainId)
  if (!t) { toast('车次信息已变化，请重新查询', 'error'); return router.push(backLink.value) }
  train.value = t
  const s = t.seats.find(x => x.seatTypeId === seatTypeId)
  if (s) {
    priceInfo.value = { price: s.price, basePrice: s.basePrice, factor: s.factor }
    seatTypeName.value = s.seatTypeName
  }
}

async function loadPassengers() {
  const res = await api.passengers()
  passengers.value = res.data || []
  if (passengers.value.length === 1) selectedIds.value = [passengers.value[0].id]
}

async function loadSeatMap() {
  mapLoading.value = true
  try {
    const res = await api.seatMap({ trainId, date: travelDate, fromSeq, toSeq, seatTypeId })
    seatMap.value = res.data || {}
  } finally {
    mapLoading.value = false
  }
}

function toggleSeatMap() {
  showMap.value = !showMap.value
  if (showMap.value) {
    manualMode.value = true
    if (!Object.keys(seatMap.value).length) loadSeatMap()
  }
}

/** 座位图统计：总数 / 已售 / 可选 */
const seatStats = computed(() => {
  let total = 0
  let sold = 0
  for (const key in seatMap.value) {
    for (const c of seatMap.value[key]) {
      total++
      if (c.occupied) sold++
    }
  }
  return { total, sold, free: total - sold }
})

function countFree(cells) {
  return cells.filter(c => !c.occupied).length
}

/**
 * 把座位按「排」分组，用于还原真实车厢布局。
 * 座位号形如 01A / 12F —— 前缀数字是排号，后缀字母是列位。
 */
function seatRows(cells) {
  const map = new Map()
  for (const c of cells) {
    const no = String(c.seatNo).replace(/[A-Za-z]/g, '')
    if (!map.has(no)) map.set(no, [])
    map.get(no).push(c)
  }
  return [...map.entries()]
    .sort((a, b) => Number(a[0]) - Number(b[0]))
    .map(([no, seats]) => ({
      no,
      seats: seats.slice().sort((a, b) => String(a.seatNo).slice(-1).localeCompare(String(b.seatNo).slice(-1)))
    }))
}

/** 过道位置：二等座 3+2、一等座 2+2、商务座 1+2 */
function aisleAt(count) {
  return { 5: 3, 4: 2, 3: 1 }[count] ?? -1
}

function seatTitle(carriageNo, cell) {
  const pos = { WINDOW: '靠窗', AISLE: '靠过道', MIDDLE: '中间' }[cell.position] || ''
  return cell.occupied
    ? `${carriageNo}车 ${cell.seatNo} · 该区间已售，不可选择`
    : `${carriageNo}车 ${cell.seatNo}${pos ? ' · ' + pos : ''} · 点击选择`
}

function isPicked(id) {
  return chosenSeats.value.some(s => s.id === id)
}

function pickSeat(cell) {
  // 双保险：按钮上的 disabled 已经拦住点击，这里再防一次（比如将来加了代码调用）
  if (cell.occupied) return
  const max = selectedIds.value.length || 1
  const idx = chosenSeats.value.findIndex(s => s.id === cell.id)
  if (idx >= 0) { chosenSeats.value.splice(idx, 1); return }
  if (chosenSeats.value.length >= max) {
    return toast(`已选满 ${max} 个座位，先取消一个再选`, 'error')
  }
  chosenSeats.value.push(cell)
}

function removeSeat(i) {
  chosenSeats.value.splice(i, 1)
}

async function submit() {
  if (!selectedIds.value.length) return toast('请选择乘车人', 'error')
  if (manualMode.value && chosenSeats.value.length && chosenSeats.value.length !== selectedIds.value.length) {
    return toast('自选座位数量需与乘车人数一致，或全部交给系统自动分配', 'error')
  }

  const specs = selectedIds.value.map((pid, i) => ({
    passengerId: pid,
    seatId: manualMode.value ? (chosenSeats.value[i]?.id || null) : null
  }))

  submitting.value = true
  try {
    const res = await api.createOrder({
      trainId, travelDate, fromSeq, toSeq, seatTypeId, passengers: specs
    })
    created.value = res.data
    toast('下单成功', 'success')
  } catch (e) {
    // 错误已由拦截器提示
  } finally {
    submitting.value = false
  }
}

async function payNow() {
  try {
    await api.payOrder(created.value.order.id)
    toast('支付成功，已出票', 'success')
    router.push(`/orders/${created.value.order.id}`)
  } catch (e) { /* ignore */ }
}

function paxType(t) {
  return { ADULT: '成人', CHILD: '儿童', STUDENT: '学生' }[t] || '成人'
}
function prefLabel(p) {
  return { WINDOW: '靠窗', AISLE: '靠过道', MIDDLE: '中间' }[p] || p
}
</script>

<style scoped>
.trip-card { padding: 18px 20px; }
.trip-top { display: flex; align-items: center; gap: 12px; }
.train-no-lg { display: flex; align-items: center; gap: 7px; font-size: 17px; }
.trip-date { color: var(--text-2); font-size: 13.5px; }
.trip-path { display: flex; align-items: center; gap: 18px; margin-top: 16px; }
.p-node .p-time { font-size: 26px; font-weight: 700; letter-spacing: -.02em; }
.p-node .p-station { color: var(--text-2); font-size: 13.5px; }
.p-node.right { text-align: right; }
.p-line { flex: 1; text-align: center; }
.p-line .line { margin: 6px 0; }
.p-line .bar { display: block; height: 1.5px; background: linear-gradient(90deg, #d3dcec, #9fb4d6, #d3dcec); }
.p-dur { font-size: 12.5px; color: var(--text-2); }

.booking-grid { display: grid; grid-template-columns: 1.05fr .95fr; gap: 16px; align-items: start; }

.pax-list { display: flex; flex-direction: column; gap: 8px; }
.pax {
  display: flex; align-items: center; gap: 12px; padding: 11px 13px;
  border: 1px solid var(--border); border-radius: 11px; cursor: pointer;
  transition: all .15s; background: #fcfdff;
}
.pax:hover { border-color: #c7d8f7; }
.pax.active { border-color: var(--brand); background: #f5f9ff; box-shadow: 0 0 0 3px rgba(22,86,214,.07); }
.pax input { width: 16px; height: 16px; accent-color: var(--brand); }
.pax-info { flex: 1; }
.pax-name { font-weight: 600; display: flex; align-items: center; gap: 6px; }
.tiny { padding: 0 6px; font-size: 10.5px; line-height: 17px; }

.seat-mode { display: grid; grid-template-columns: 1fr 1fr; gap: 9px; }
.mode-item { border: 1px solid var(--border); border-radius: 11px; padding: 10px 12px; background: #fcfdff; }
.mode-item.on { border-color: var(--brand); background: #f5f9ff; }
.mi-title { font-weight: 600; font-size: 13.5px; }

.chosen { display: flex; flex-wrap: wrap; gap: 6px; align-items: center; font-size: 12.5px; color: var(--muted); }
.chip-x { border: none; background: none; color: #fff; cursor: pointer; font-size: 13px; padding: 0 0 0 3px; }

.seat-map-head {
  display: flex; align-items: center; justify-content: space-between;
  gap: 10px; margin-bottom: 10px; flex-wrap: wrap;
}
.sold-text { color: #8e98ab; }
.free-text { color: var(--success); }

.carriages { max-height: 320px; overflow: auto; display: flex; flex-direction: column; gap: 14px; padding-right: 4px; }
.carriage-label { font-size: 12px; color: var(--muted); margin-bottom: 6px; font-weight: 600; }
.seat-grid { display: flex; flex-direction: column; gap: 5px; }
.seat-row { display: flex; align-items: center; gap: 5px; }
.row-no {
  width: 20px; flex: none; text-align: right;
  font-size: 10.5px; color: var(--muted);
  font-variant-numeric: tabular-nums;
}
.aisle-gap { width: 16px; flex: none; }

.seat-cell {
  flex: 1; min-width: 0;
  height: 32px; border: 1px solid #d8dfeb; border-radius: 7px;
  background: #fff; font-family: inherit; font-size: 11.5px; font-weight: 600;
  color: var(--text-2); cursor: pointer; padding: 0; position: relative;
  transition: transform .12s, border-color .12s, box-shadow .12s, background .12s;
}
/* 可选：悬停高亮 */
.seat-cell:hover:not(:disabled) {
  border-color: var(--brand); color: var(--brand); background: #f5f9ff;
  box-shadow: 0 0 0 3px rgba(22, 86, 214, .10);
  transform: translateY(-1px);
}

/* 已售：灰色斜纹底 + 删除线，明确表示"不可选" */
.seat-cell.occupied {
  background: repeating-linear-gradient(45deg, #dce1ea 0 4px, #cbd1de 4px 8px);
  border-color: #c0c7d6;
  color: #74809a;
  text-decoration: line-through;
  text-decoration-thickness: 1px;
  cursor: not-allowed;
  box-shadow: inset 0 1px 2px rgba(15, 23, 42, .08);
}
.seat-cell.occupied:hover {
  transform: none;
  box-shadow: inset 0 1px 2px rgba(15, 23, 42, .06);
}
.seat-cell.occupied:disabled { opacity: 1; }

/* 已选：品牌蓝实心 */
.seat-cell.picked {
  background: var(--brand); border-color: var(--brand); color: #fff;
  box-shadow: 0 4px 10px -4px rgba(22, 86, 214, .8);
}

.legend { display: flex; gap: 16px; margin-top: 12px; align-items: center; flex-wrap: wrap; }
.lg { display: inline-block; width: 12px; height: 12px; border-radius: 3px; margin-right: 5px; vertical-align: -2px; }
.lg.free { background: #fff; border: 1px solid #d8dfeb; }
.lg.occ { background: repeating-linear-gradient(45deg, #dce1ea 0 3px, #cbd1de 3px 6px); border: 1px solid #c0c7d6; }
.lg.pick { background: var(--brand); }

.fee-row { display: flex; justify-content: space-between; padding: 7px 0; font-size: 13.5px; color: var(--text-2); }
.fee-row .discount { color: var(--success); font-weight: 600; }
.fee-row .surcharge { color: var(--accent); font-weight: 600; }
.fee-total {
  display: flex; justify-content: space-between; align-items: baseline;
  padding-top: 12px; margin-top: 6px; border-top: 1px dashed var(--border); font-weight: 600;
}
.fee-total .total { font-size: 24px; color: var(--accent); letter-spacing: -.02em; }

@media (max-width: 860px) {
  .booking-grid { grid-template-columns: 1fr; }
  .trip-path { gap: 10px; }
  .p-node .p-time { font-size: 21px; }
}
</style>