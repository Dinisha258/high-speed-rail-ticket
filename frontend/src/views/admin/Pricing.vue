<template>
  <div class="page">
    <div class="row between">
      <h2 style="font-size: 20px">动态定价规则</h2>
      <span class="muted small">天数规则 × 时段规则 相乘后夹在 0.70 ~ 1.30 之间</span>
    </div>

    <AdminTabs />

    <!-- 价格曲线 -->
    <div class="card">
      <div class="card-head">
        <h3>价格变化曲线（未来 30 天）</h3>
        <span class="muted small">选择车次与区间查看同一座位的售价随日期变化</span>
      </div>
      <div class="curve-filters">
        <div class="field" style="width: 140px">
          <label>车次</label>
          <select v-model.number="curveForm.trainId" class="select" @change="loadOptions">
            <option v-for="t in trains" :key="t.id" :value="t.id">{{ t.trainNo }}</option>
          </select>
        </div>
        <div class="field" style="width: 190px">
          <label>区间</label>
          <select v-model="curveForm.intervalKey" class="select" @change="loadCurve">
            <option v-for="iv in intervals" :key="iv.key" :value="iv.key">{{ iv.label }}</option>
          </select>
        </div>
        <div class="field" style="width: 130px">
          <label>席别</label>
          <select v-model.number="curveForm.seatTypeId" class="select" @change="loadCurve">
            <option v-for="s in seatTypes" :key="s.id" :value="s.id">{{ s.name }}</option>
          </select>
        </div>
        <div class="spacer"></div>
        <div class="small muted" v-if="curve.length">
          最低 ¥{{ curveMin }} · 最高 ¥{{ curveMax }} · 当前 ¥{{ curve[0]?.price }}
        </div>
      </div>
      <div ref="curveEl" class="chart"></div>
    </div>

    <!-- 规则表 -->
    <div class="card mt-16">
      <div class="card-head">
        <h3>定价规则（{{ rules.length }} 条）</h3>
        <button class="btn btn-sm btn-primary" @click="openAdd">＋ 新增规则</button>
      </div>
      <table class="table">
        <thead>
          <tr>
            <th>规则名称</th><th>距发车天数</th><th>发车时段</th><th>价格系数</th><th>优先级</th><th>状态</th>
            <th style="text-align:right">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="r in rules" :key="r.id">
            <td><strong>{{ r.ruleName }}</strong></td>
            <td class="mono">{{ r.daysMin }} ~ {{ r.daysMax }} 天</td>
            <td class="mono">
              <span v-if="r.hourMin === null || r.hourMin === undefined" class="muted">不限</span>
              <span v-else>{{ r.hourMin }}:00 ~ {{ r.hourMax }}:59</span>
            </td>
            <td>
              <span class="tag" :class="Number(r.discount) < 1 ? 'green' : Number(r.discount) > 1 ? 'orange' : 'gray'">
                ×{{ Number(r.discount).toFixed(3) }}
              </span>
            </td>
            <td class="mono">{{ r.priority }}</td>
            <td><span class="tag" :class="r.enabled ? 'green' : 'gray'">{{ r.enabled ? '启用' : '停用' }}</span></td>
            <td style="text-align:right">
              <button class="btn btn-sm" @click="openEdit(r)">编辑</button>
              <button class="btn btn-sm btn-danger" style="margin-left:6px" @click="remove(r)">删除</button>
            </td>
          </tr>
        </tbody>
      </table>
      <div class="rule-tip">
        天数规则与时段规则各自取优先级最高的一条，两者系数相乘。例如「提前购票 ×0.95」叠加「深夜冷门 ×0.95」= ×0.9025。
      </div>
    </div>

    <!-- 编辑弹层 -->
    <div v-if="modal" class="modal-mask" @click.self="modal = false">
      <div class="modal" style="max-width: 520px">
        <div class="modal-head">{{ editing ? '编辑规则' : '新增规则' }}</div>
        <div class="modal-body">
          <div class="field">
            <label>规则名称</label>
            <input v-model.trim="form.ruleName" class="input" placeholder="如 早鸟特惠" />
          </div>
          <div class="row mt-12" style="gap: 10px">
            <div class="field" style="flex: 1">
              <label>距发车天数下限</label>
              <input v-model.number="form.daysMin" type="number" class="input" />
            </div>
            <div class="field" style="flex: 1">
              <label>距发车天数上限</label>
              <input v-model.number="form.daysMax" type="number" class="input" />
            </div>
          </div>
          <div class="row mt-12" style="gap: 10px">
            <div class="field" style="flex: 1">
              <label>发车小时下限（留空=不限）</label>
              <input v-model.number="form.hourMin" type="number" min="0" max="23" class="input" />
            </div>
            <div class="field" style="flex: 1">
              <label>发车小时上限（留空=不限）</label>
              <input v-model.number="form.hourMax" type="number" min="0" max="23" class="input" />
            </div>
          </div>
          <div class="row mt-12" style="gap: 10px">
            <div class="field" style="flex: 1">
              <label>价格系数（0.9 = 九折）</label>
              <input v-model.number="form.discount" type="number" step="0.005" class="input" />
            </div>
            <div class="field" style="flex: 1">
              <label>优先级</label>
              <input v-model.number="form.priority" type="number" class="input" />
            </div>
            <div class="field" style="width: 90px">
              <label>启用</label>
              <select v-model.number="form.enabled" class="select">
                <option :value="1">是</option>
                <option :value="0">否</option>
              </select>
            </div>
          </div>
        </div>
        <div class="modal-foot">
          <button class="btn" @click="modal = false">取消</button>
          <button class="btn btn-primary" :disabled="saving" @click="save">{{ saving ? '保存中…' : '保存' }}</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, nextTick, onBeforeUnmount } from 'vue'
import * as echarts from 'echarts'
import { api } from '../../api'
import { toast } from '../../store'
import AdminTabs from '../../components/AdminTabs.vue'

const trains = ref([])
const seatTypes = ref([])
const intervals = ref([])
const rules = ref([])
const curve = ref([])
const curveEl = ref(null)
let chart = null

const modal = ref(false)
const editing = ref(null)
const saving = ref(false)

const curveForm = reactive({ trainId: null, intervalKey: '', seatTypeId: 1 })
const form = reactive({
  ruleName: '', daysMin: 0, daysMax: 2, hourMin: null, hourMax: null,
  discount: 1, priority: 0, enabled: 1
})

const curveMin = computed(() => Math.min(...curve.value.map(c => Number(c.price))))
const curveMax = computed(() => Math.max(...curve.value.map(c => Number(c.price))))

onMounted(async () => {
  const [t, s] = await Promise.all([api.trains(), api.seatTypes()])
  trains.value = t.data || []
  seatTypes.value = s.data || []
  if (trains.value.length) {
    curveForm.trainId = trains.value[0].id
    await loadOptions()
  }
  await loadRules()
  window.addEventListener('resize', resize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', resize)
  chart?.dispose()
})

function resize() { chart?.resize() }

async function loadOptions() {
  const res = await api.priceTable(curveForm.trainId)
  intervals.value = (res.data || []).map(x => ({
    key: `${x.fromSeq}-${x.toSeq}`,
    label: `${x.fromStationName} → ${x.toStationName}`,
    fromSeq: x.fromSeq,
    toSeq: x.toSeq
  }))
  if (intervals.value.length) {
    curveForm.intervalKey = intervals.value[0].key
    await loadCurve()
  }
}

async function loadCurve() {
  const iv = intervals.value.find(x => x.key === curveForm.intervalKey)
  if (!iv) return
  const res = await api.priceCurve({
    trainId: curveForm.trainId, fromSeq: iv.fromSeq, toSeq: iv.toSeq, seatTypeId: curveForm.seatTypeId
  })
  curve.value = res.data || []
  await nextTick()
  renderCurve()
}

function renderCurve() {
  if (!curveEl.value) return
  if (!chart) chart = echarts.init(curveEl.value)
  const axis = {
    axisLine: { lineStyle: { color: '#e4e9f2' } },
    axisLabel: { color: '#7b86a1', fontSize: 11 },
    splitLine: { lineStyle: { color: '#f0f3f9' } }
  }
  chart.setOption({
    grid: { left: 52, right: 24, top: 26, bottom: 34 },
    tooltip: {
      trigger: 'axis',
      formatter: p => {
        const d = curve.value[p[0].dataIndex]
        return `${d.date}<br/>距发车 ${d.daysBefore} 天<br/>
          系数 ×${d.factor}<br/>票价 ¥${d.price}<br/>
          <span style="opacity:.75">${(d.rules || []).join('<br/>') || '无规则命中'}</span>`
      }
    },
    xAxis: { type: 'category', data: curve.value.map(c => c.date.slice(5)), ...axis },
    yAxis: { type: 'value', scale: true, ...axis, axisLabel: { ...axis.axisLabel, formatter: '¥{value}' } },
    series: [{
      type: 'line', smooth: true, symbolSize: 6,
      data: curve.value.map(c => Number(c.price)),
      itemStyle: { color: '#1656d6' },
      lineStyle: { width: 2.5 },
      markLine: {
        silent: true, symbol: 'none',
        lineStyle: { color: '#ff6a2b', type: 'dashed', width: 1 },
        label: {
          position: 'insideStartTop',
          formatter: '里程原价',
          fontSize: 10,
          color: '#ff6a2b'
        },
        data: [{ yAxis: Number(curve.value[0]?.basePrice || 0) }]
      },
      areaStyle: {
        color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
          { offset: 0, color: 'rgba(22,86,214,.18)' },
          { offset: 1, color: 'rgba(22,86,214,0)' }
        ])
      }
    }]
  }, true)
}

async function loadRules() {
  const res = await api.pricingRules()
  rules.value = res.data || []
}

function openAdd() {
  editing.value = null
  Object.assign(form, { ruleName: '', daysMin: 0, daysMax: 2, hourMin: null, hourMax: null, discount: 1, priority: 0, enabled: 1 })
  modal.value = true
}

function openEdit(r) {
  editing.value = r
  Object.assign(form, {
    ruleName: r.ruleName, daysMin: r.daysMin, daysMax: r.daysMax,
    hourMin: r.hourMin, hourMax: r.hourMax, discount: Number(r.discount),
    priority: r.priority, enabled: r.enabled
  })
  modal.value = true
}

async function save() {
  if (!form.ruleName) return toast('请填写规则名称', 'error')
  const payload = {
    ...form,
    hourMin: form.hourMin === '' || form.hourMin === null ? null : Number(form.hourMin),
    hourMax: form.hourMax === '' || form.hourMax === null ? null : Number(form.hourMax)
  }
  saving.value = true
  try {
    if (editing.value) await api.updateRule(editing.value.id, payload)
    else await api.addRule(payload)
    toast('已保存', 'success')
    modal.value = false
    await loadRules()
    await loadCurve()
  } catch (e) { /* handled */ } finally {
    saving.value = false
  }
}

async function remove(r) {
  if (!confirm(`确认删除规则「${r.ruleName}」？`)) return
  try {
    await api.deleteRule(r.id)
    toast('已删除', 'success')
    await loadRules()
    await loadCurve()
  } catch (e) { /* handled */ }
}
</script>

<style scoped>
.curve-filters { display: flex; align-items: flex-end; gap: 14px; padding: 14px 20px 4px; flex-wrap: wrap; }
.curve-filters .select { height: 34px; font-size: 13px; }
.chart { height: 300px; width: 100%; }
.rule-tip { padding: 12px 18px 16px; font-size: 12.5px; color: var(--muted); border-top: 1px solid var(--border); }
</style>