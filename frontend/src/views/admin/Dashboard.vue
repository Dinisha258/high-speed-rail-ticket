<template>
  <div class="page">
    <div class="row between">
      <h2 style="font-size: 20px">运营看板</h2>
      <span class="muted small">数据实时统计 · {{ now }}</span>
    </div>

    <AdminTabs />

    <div v-if="loading" class="loading"><div class="spinner"></div>加载中…</div>

    <template v-else>
      <!-- 指标 -->
      <div class="stat-grid">
        <div class="stat">
          <div class="label">今日销售额</div>
          <div class="value mono">¥{{ money(data.todaySales) }}</div>
        </div>
        <div class="stat">
          <div class="label">今日成交订单</div>
          <div class="value mono">{{ data.todayOrders ?? 0 }}</div>
        </div>
        <div class="stat">
          <div class="label">累计订单</div>
          <div class="value mono">{{ data.totalOrders ?? 0 }}</div>
        </div>
        <div class="stat">
          <div class="label">待支付订单</div>
          <div class="value mono" :style="{ color: data.pendingOrders ? 'var(--warn)' : '' }">{{ data.pendingOrders ?? 0 }}</div>
        </div>
        <div class="stat">
          <div class="label">候补等待中</div>
          <div class="value mono">{{ data.waitingCount ?? 0 }}</div>
        </div>
        <div class="stat">
          <div class="label">已检票</div>
          <div class="value mono">{{ data.checkedTickets ?? 0 }}</div>
        </div>
      </div>

      <!-- 趋势 + 席别占比 -->
      <div class="chart-grid mt-16">
        <div class="card">
          <div class="card-head">
            <h3>近 7 日销售趋势</h3>
            <span class="muted small">柱：订单数 · 线：销售额</span>
          </div>
          <div ref="trendEl" class="chart"></div>
        </div>
        <div class="card">
          <div class="card-head"><h3>席别销量占比</h3></div>
          <div ref="pieEl" class="chart"></div>
        </div>
      </div>

      <!-- 热力图 -->
      <div class="card mt-16">
        <div class="card-head">
          <h3>上座率热力图（未来 7 天）</h3>
          <span class="muted small">利用率 = Σ占用区间长度 ÷（座位数 × 站间段数）· 色标按当期最大值自适应</span>
        </div>
        <div ref="heatEl" class="chart" style="height: 340px"></div>
      </div>

      <!-- 热门线路 + 退票 -->
      <div class="chart-grid mt-16">
        <div class="card">
          <div class="card-head">
            <h3>热门线路 TOP5</h3>
            <span class="muted small">按成交订单数</span>
          </div>
          <div ref="routeEl" class="chart"></div>
        </div>
        <div class="card">
          <div class="card-head"><h3>退票情况</h3></div>
          <div class="card-body">
            <div class="fee-row"><span>今日退票笔数</span><span class="mono">{{ data.todayRefundCount ?? 0 }}</span></div>
            <div class="fee-row"><span>今日退款金额</span><span class="mono">¥{{ money(data.todayRefundAmount) }}</span></div>
            <div class="fee-row"><span>今日手续费收入</span><span class="mono">¥{{ money(data.todayRefundFee) }}</span></div>
            <div class="fee-row total"><span>注册用户</span><span class="mono">{{ data.totalUsers ?? 0 }}</span></div>
            <div class="notice info mt-16">
              <span>ⓘ</span>
              <div>退票手续费按距发车时间分档计算，收入直接计入统计。</div>
            </div>
          </div>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup>
import { ref, onMounted, nextTick, onBeforeUnmount } from 'vue'
import * as echarts from 'echarts'
import { api } from '../../api'
import { money } from '../../store'
import AdminTabs from '../../components/AdminTabs.vue'

const loading = ref(true)
const data = ref({})
const heatRows = ref([])
const now = ref(new Date().toLocaleString('zh-CN', { hour12: false }).slice(0, 16))

const trendEl = ref(null)
const pieEl = ref(null)
const heatEl = ref(null)
const routeEl = ref(null)
let charts = []

/**
 * 注意执行顺序：
 *   1. 先取数据
 *   2. 把 loading 置 false —— 图表容器在 v-else 分支里，必须先进入 DOM
 *   3. nextTick 等 DOM 就绪
 *   4. 才能 echarts.init()
 * 顺序颠倒会导致 init(null) 抛异常，所有图表都渲染不出来。
 */
onMounted(async () => {
  try {
    const [ov, hm] = await Promise.all([api.overview(), api.heatmap()])
    data.value = ov.data || {}
    heatRows.value = hm.data || []
  } catch (e) {
    data.value = {}
    heatRows.value = []
  } finally {
    loading.value = false
  }

  await nextTick()
  renderAll()
  window.addEventListener('resize', resize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', resize)
  charts.forEach(c => c && c.dispose())
  charts = []
})

function resize() {
  charts.forEach(c => c && c.resize())
}

/** 取得（或复用）容器上的 echarts 实例；容器不存在时返回 null，不抛异常。 */
function mount(el) {
  if (!el || el.clientWidth === 0) return null
  let inst = echarts.getInstanceByDom(el)
  if (!inst) inst = echarts.init(el)
  charts.push(inst)
  return inst
}

function renderAll() {
  renderTrend(data.value.salesTrend || [])
  renderPie(data.value.seatTypeShare || [])
  renderRoutes(data.value.topRoutes || [])
  renderHeat(heatRows.value)
}

const axisStyle = {
  axisLine: { lineStyle: { color: '#e4e9f2' } },
  axisLabel: { color: '#7b86a1', fontSize: 11 },
  splitLine: { lineStyle: { color: '#f0f3f9' } }
}

const EMPTY = {
  title: {
    text: '暂无数据',
    left: 'center',
    top: 'middle',
    textStyle: { color: '#b6bfd0', fontSize: 13, fontWeight: 400 }
  }
}

/** 把稀疏数据补成完整 7 天，否则只有一天有数据时折线会塌成一个点。 */
function fillLast7Days(list) {
  const map = new Map()
  list.forEach(x => {
    const key = String(x.d ?? x.date ?? '').slice(0, 10)
    if (key) map.set(key, x)
  })
  const out = []
  for (let i = 6; i >= 0; i--) {
    const d = new Date()
    d.setDate(d.getDate() - i)
    const key = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
    const hit = map.get(key)
    out.push({ date: key, cnt: Number(hit?.cnt || 0), amount: Number(hit?.amount || 0) })
  }
  return out
}

function renderTrend(raw) {
  const c = mount(trendEl.value)
  if (!c) return
  const list = fillLast7Days(raw)
  if (!list.some(x => x.amount > 0 || x.cnt > 0)) {
    c.clear()
    c.setOption(EMPTY)
    return
  }
  c.setOption({
    grid: { left: 58, right: 48, top: 42, bottom: 30 },
    tooltip: {
      trigger: 'axis',
      formatter: p => {
        const i = p[0].dataIndex
        return `${list[i].date}<br/>订单 ${list[i].cnt} 笔<br/>销售额 ¥${list[i].amount.toFixed(2)}`
      }
    },
    legend: {
      show: true, top: 4, left: 'center',
      itemWidth: 10, itemHeight: 10, itemGap: 16,
      textStyle: { fontSize: 11, color: '#7b86a1' }
    },
    xAxis: { type: 'category', data: list.map(x => x.date.slice(5)), ...axisStyle },
    yAxis: [
      {
        type: 'value', ...axisStyle,
        axisLabel: { ...axisStyle.axisLabel, formatter: v => v >= 1000 ? (v / 1000) + 'k' : v }
      },
      { type: 'value', ...axisStyle, splitLine: { show: false } }
    ],
    series: [
      {
        name: '销售额', type: 'line', smooth: true, symbolSize: 7, yAxisIndex: 0,
        data: list.map(x => x.amount),
        itemStyle: { color: '#1656d6' },
        lineStyle: { width: 2.5 },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(22,86,214,.22)' },
            { offset: 1, color: 'rgba(22,86,214,0)' }
          ])
        }
      },
      {
        name: '订单数', type: 'bar', yAxisIndex: 1, barWidth: 14,
        data: list.map(x => x.cnt),
        itemStyle: { color: 'rgba(255,106,43,.55)', borderRadius: [4, 4, 0, 0] }
      }
    ]
  })
}

function renderPie(raw) {
  const c = mount(pieEl.value)
  if (!c) return
  const list = raw.filter(x => Number(x.cnt) > 0)
  if (!list.length) {
    c.clear()
    c.setOption(EMPTY)
    return
  }
  c.setOption({
    tooltip: { trigger: 'item', formatter: '{b}: {c} 单 ({d}%)' },
    legend: { bottom: 0, textStyle: { color: '#7b86a1', fontSize: 11 } },
    color: ['#1656d6', '#ff6a2b', '#12a150', '#7c3aed'],
    series: [{
      type: 'pie', radius: ['46%', '68%'], center: ['50%', '44%'],
      avoidLabelOverlap: true,
      itemStyle: { borderColor: '#fff', borderWidth: 2 },
      label: { show: true, formatter: '{b}\n{d}%', fontSize: 11, color: '#4a5568' },
      data: list.map(x => ({ name: x.seatTypeName, value: Number(x.cnt) }))
    }]
  })
}

function renderRoutes(raw) {
  const c = mount(routeEl.value)
  if (!c) return
  const list = raw.filter(x => Number(x.cnt) > 0)
  if (!list.length) {
    c.clear()
    c.setOption(EMPTY)
    return
  }
  c.setOption({
    grid: { left: 108, right: 34, top: 14, bottom: 20 },
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    xAxis: { type: 'value', ...axisStyle },
    yAxis: {
      type: 'category',
      data: list.map(x => `${x.fromStation}→${x.toStation}`).reverse(),
      ...axisStyle, splitLine: { show: false }
    },
    series: [{
      type: 'bar', barWidth: 14,
      data: list.map(x => Number(x.cnt)).reverse(),
      label: { show: true, position: 'right', fontSize: 11, color: '#7b86a1', formatter: '{c} 单' },
      itemStyle: {
        borderRadius: [0, 6, 6, 0],
        color: new echarts.graphic.LinearGradient(0, 0, 1, 0, [
          { offset: 0, color: '#5b8ff0' }, { offset: 1, color: '#1656d6' }
        ])
      }
    }]
  })
}

function renderHeat(list) {
  const c = mount(heatEl.value)
  if (!c) return
  if (!list || !list.length) {
    c.clear()
    c.setOption(EMPTY)
    return
  }
  const dates = [...new Set(list.map(x => x.travelDate))].sort()
  const trains = [...new Set(list.map(x => x.trainNo))].sort()
  const values = list.map(x => [
    dates.indexOf(x.travelDate), trains.indexOf(x.trainNo), Number(x.percent)
  ])

  // 实际业务里单日上座率通常只有个位数，固定 0~100 色阶会让所有格子接近全白。
  // 这里让色标上限跟随当期最大值自适应，并在图例上标出上限，避免误读。
  const maxPct = values.reduce((m, v) => Math.max(m, v[2]), 0)
  const cap = Math.max(5, Math.ceil(maxPct))

  c.setOption({
    grid: { left: 84, right: 24, top: 16, bottom: 80 },
    tooltip: {
      formatter: p => {
        const row = list.find(x => x.trainNo === trains[p.value[1]] && x.travelDate === dates[p.value[0]])
        return `${trains[p.value[1]]} · ${dates[p.value[0]]}<br/>上座率 ${p.value[2]}%` +
          (row ? `<br/>占用区间 ${row.usedIntervals} / ${row.capacity}` : '')
      }
    },
    xAxis: { type: 'category', data: dates.map(d => d.slice(5)), ...axisStyle, splitArea: { show: true } },
    yAxis: { type: 'category', data: trains, ...axisStyle, splitArea: { show: true } },
    visualMap: {
      min: 0, max: cap, calculable: false, orient: 'horizontal',
      left: 'center', bottom: 10, itemHeight: 88, itemWidth: 14,
      text: [`${cap}%`, '0%'],
      inRange: { color: ['#eef4ff', '#bcd4fb', '#6ea3f7', '#2f6fe0', '#12386f'] },
      textStyle: { color: '#7b86a1', fontSize: 11 }
    },
    series: [{
      type: 'heatmap', data: values,
      label: { show: true, formatter: p => p.value[2] + '%', fontSize: 10, color: '#334' },
      emphasis: { itemStyle: { shadowBlur: 8, shadowColor: 'rgba(0,0,0,.22)' } }
    }]
  })
}
</script>

<style scoped>
.chart-grid { display: grid; grid-template-columns: 1.5fr 1fr; gap: 16px; }
.chart { height: 300px; width: 100%; }
.fee-row { display: flex; justify-content: space-between; padding: 8px 0; font-size: 13.5px; color: var(--text-2); }
.fee-row.total { border-top: 1px dashed var(--border); margin-top: 6px; padding-top: 12px; font-weight: 700; color: var(--text); }

@media (max-width: 900px) {
  .chart-grid { grid-template-columns: 1fr; }
}
</style>