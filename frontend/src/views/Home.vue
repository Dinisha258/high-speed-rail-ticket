<template>
  <div>
    <!-- Hero -->
    <section class="hero">
      <div class="hero-bg"></div>
      <div class="hero-inner">
        <h1>高铁车票预订</h1>
        <p class="sub">区间复用 · 一张座椅分段售卖，运力不浪费</p>

        <div class="search-card">
          <div class="search-grid">
            <div class="swap-field">
              <div class="field">
                <label>出发站</label>
                <select v-model="form.from" class="select big">
                  <option value="">请选择</option>
                  <option v-for="s in stations" :key="s.id" :value="s.id">{{ s.name }}</option>
                </select>
              </div>
              <button class="swap-btn" title="交换出发与到达" @click="swap">⇄</button>
              <div class="field">
                <label>到达站</label>
                <select v-model="form.to" class="select big">
                  <option value="">请选择</option>
                  <option v-for="s in stations" :key="s.id" :value="s.id">{{ s.name }}</option>
                </select>
              </div>
            </div>

            <div class="field">
              <label>出发日期</label>
              <input v-model="form.date" type="date" class="input big" :min="minDate" />
            </div>

            <div class="field">
              <label>&nbsp;</label>
              <button class="btn btn-accent btn-lg btn-block" @click="doSearch">查 询 车 票</button>
            </div>
          </div>

          <div class="quick-dates">
            <span class="muted small">快捷选择：</span>
            <button
              v-for="d in quickDates" :key="d.value"
              class="chip" :class="{ active: form.date === d.value }"
              @click="form.date = d.value">{{ d.label }}</button>
          </div>
        </div>
      </div>
    </section>

    <!-- 热门线路 -->
    <div class="page">
      <div class="section-head">
        <h2>热门线路</h2>
        <span class="muted small">点击直接查票</span>
      </div>
      <div class="route-grid">
        <button v-for="r in hotRoutes" :key="r.label" class="route-card" @click="pickRoute(r)">
          <div class="route-name">
            <span>{{ r.fromName }}</span>
            <span class="arrow">→</span>
            <span>{{ r.toName }}</span>
          </div>
          <div class="route-meta">
            <span class="tag">{{ r.train }}</span>
            <span class="muted small">{{ r.km }} 公里</span>
          </div>
        </button>
      </div>

      <!-- 特性说明 -->
      <div class="section-head mt-32">
        <h2>这个系统做了什么</h2>
      </div>
      <div class="feature-grid">
        <div v-for="f in features" :key="f.title" class="feature card">
          <div class="f-icon" :style="{ background: f.bg, color: f.color }">{{ f.icon }}</div>
          <h3>{{ f.title }}</h3>
          <p class="muted small">{{ f.desc }}</p>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted, computed } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '../api'
import { todayStr, weekLabel, toast } from '../store'

const router = useRouter()
const stations = ref([])
const minDate = todayStr(0)

const form = reactive({
  from: '',
  to: '',
  date: todayStr(1)
})

const quickDates = computed(() => {
  return [0, 1, 2, 3].map(i => {
    const v = todayStr(i)
    const label = i === 0 ? '今天' : i === 1 ? '明天' : i === 2 ? '后天' : weekLabel(v)
    return { value: v, label: `${label} ${v.slice(5)}` }
  })
})

const hotRoutes = [
  { from: 1, to: 14, fromName: '北京南', toName: '上海虹桥', train: 'G1', km: 1318 },
  { from: 2, to: 10, fromName: '北京西', toName: '广州南', train: 'G79', km: 2298 },
  { from: 14, to: 25, fromName: '上海虹桥', toName: '昆明南', train: 'G101', km: 2252 },
  { from: 3, to: 32, fromName: '北京朝阳', toName: '哈尔滨西', train: 'G201', km: 1288 },
  { from: 14, to: 11, fromName: '上海虹桥', toName: '深圳北', train: 'G401', km: 1550 },
  { from: 28, to: 29, fromName: '西安北', toName: '兰州西', train: 'G701', km: 568 }
]

const features = [
  {
    icon: '⇄', bg: '#e8effd', color: '#1656d6',
    title: '同座区间复用',
    desc: '北京→济南、济南→南京、南京→上海三段可卖同一把椅子，首尾相接不算冲突'
  },
  {
    icon: '⚡', bg: '#fff0e8', color: '#ff6a2b',
    title: '并发防超卖',
    desc: '座位×日期锚点行锁 + 区间重叠判定 + 双重复查，100 人抢最后 1 张只成功 1 单'
  },
  {
    icon: '⏱', bg: '#fff5e5', color: '#d98200',
    title: '候补购票',
    desc: '没票时登记候补，有人退票系统按排队号自动派票，事务提交后触发'
  },
  {
    icon: '▣', bg: '#e6f7ee', color: '#12a150',
    title: '电子客票',
    desc: 'HMAC-SHA256 签名二维码，闸机端验签 + 一次性核销，伪造票直接拒绝'
  },
  {
    icon: '¥', bg: '#f3ecff', color: '#7c3aed',
    title: '动态定价',
    desc: '早鸟折扣、临近发车涨价、冷门时段便宜，规则系数实时算出并快照进订单'
  },
  {
    icon: '▤', bg: '#e8f4fd', color: '#0b7fbf',
    title: '运营看板',
    desc: '销售额趋势、上座率热力图、热门线路 TOP5、座位占用甘特图'
  }
]

onMounted(async () => {
  const res = await api.stations()
  stations.value = res.data || []
})

function swap() {
  const t = form.from
  form.from = form.to
  form.to = t
}

function doSearch() {
  if (!form.from || !form.to) return toast('请选择出发站和到达站', 'error')
  if (form.from === form.to) return toast('出发站和到达站不能相同', 'error')
  router.push({ name: 'search', query: { from: form.from, to: form.to, date: form.date } })
}

function pickRoute(r) {
  router.push({ name: 'search', query: { from: r.from, to: r.to, date: form.date } })
}
</script>

<style scoped>
.hero { position: relative; overflow: hidden; background: #0b1f4d; }
.hero-bg {
  position: absolute; inset: 0;
  background:
    radial-gradient(1000px 380px at 15% -10%, rgba(59, 130, 246, .55), transparent 70%),
    radial-gradient(700px 320px at 85% 0%, rgba(255, 106, 43, .32), transparent 70%),
    linear-gradient(180deg, #0b1f4d 0%, #12305f 60%, #17396e 100%);
}
.hero-inner { position: relative; max-width: 1180px; margin: 0 auto; padding: 54px 20px 46px; }
.hero h1 { color: #fff; font-size: 34px; letter-spacing: -.02em; }
.hero .sub { color: rgba(255, 255, 255, .72); margin-top: 8px; font-size: 14.5px; }

.search-card {
  margin-top: 26px; background: #fff; border-radius: 18px;
  padding: 20px; box-shadow: 0 24px 60px -24px rgba(6, 22, 55, .55);
}
.search-grid {
  display: grid; grid-template-columns: 2.1fr 1fr 1fr; gap: 14px; align-items: end;
}
.swap-field { display: grid; grid-template-columns: 1fr 34px 1fr; gap: 8px; align-items: end; }
.swap-btn {
  height: 40px; border: 1px solid var(--border); background: #fff;
  border-radius: 10px; cursor: pointer; color: var(--brand); font-size: 15px;
  transition: all .15s;
}
.swap-btn:hover { background: var(--brand-soft); border-color: #c7d8f7; }

.input.big, .select.big { height: 46px; font-size: 15px; }

.quick-dates { display: flex; align-items: center; gap: 8px; margin-top: 14px; flex-wrap: wrap; }
.chip {
  border: 1px solid var(--border); background: #fff; color: var(--text-2);
  border-radius: 999px; padding: 5px 13px; font-size: 12.5px; cursor: pointer;
  font-family: inherit; transition: all .15s;
}
.chip:hover { border-color: #c7d8f7; color: var(--brand); }
.chip.active { background: var(--brand); border-color: var(--brand); color: #fff; }

.page { padding-top: 34px; }
.section-head { display: flex; align-items: baseline; justify-content: space-between; margin-bottom: 14px; }
.section-head h2 { font-size: 18px; }

.route-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(200px, 1fr)); gap: 12px; }
.route-card {
  text-align: left; background: #fff; border: 1px solid var(--border);
  border-radius: var(--radius); padding: 15px 16px; cursor: pointer;
  font-family: inherit; transition: all .16s; box-shadow: var(--shadow);
}
.route-card:hover { border-color: #bcd0f6; transform: translateY(-2px); box-shadow: var(--shadow-lg); }
.route-name { display: flex; align-items: center; gap: 7px; font-weight: 600; font-size: 14.5px; }
.route-name .arrow { color: var(--brand); font-weight: 400; }
.route-meta { display: flex; align-items: center; gap: 8px; margin-top: 8px; }

.feature-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(240px, 1fr)); gap: 14px; }
.feature { padding: 18px; }
.feature h3 { font-size: 14.5px; margin: 12px 0 6px; }
.f-icon {
  width: 36px; height: 36px; border-radius: 10px;
  display: grid; place-items: center; font-size: 17px; font-weight: 700;
}

@media (max-width: 860px) {
  .search-grid { grid-template-columns: 1fr; }
  .hero h1 { font-size: 26px; }
  .hero-inner { padding: 36px 16px 32px; }
}
</style>