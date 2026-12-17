<template>
  <div class="page narrow">
    <div class="row between">
      <h2 style="font-size: 20px">常用乘车人</h2>
      <button class="btn btn-primary btn-sm" @click="openAdd">＋ 添加乘车人</button>
    </div>

    <div v-if="loading" class="loading"><div class="spinner"></div>加载中…</div>

    <div v-else-if="!list.length" class="card empty mt-16">
      <div class="icon">👤</div>
      <div>还没有乘车人，先添加一位吧</div>
      <button class="btn btn-sm btn-primary mt-12" @click="openAdd">添加乘车人</button>
    </div>

    <div v-else class="card mt-16">
      <table class="table">
        <thead>
          <tr>
            <th>姓名</th><th>证件号（已脱敏）</th><th>手机号</th><th>类型</th><th>座位偏好</th><th style="text-align:right">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="p in list" :key="p.id">
            <td><strong>{{ p.name }}</strong></td>
            <td class="mono muted">{{ p.idCard }}</td>
            <td class="mono muted">{{ p.phone || '—' }}</td>
            <td><span class="tag gray">{{ typeLabel(p.passengerType) }}</span></td>
            <td><span v-if="p.seatPref" class="tag">{{ prefLabel(p.seatPref) }}</span><span v-else class="muted">—</span></td>
            <td style="text-align:right">
              <button class="btn btn-sm" @click="openEdit(p)">编辑</button>
              <button class="btn btn-sm btn-danger" style="margin-left:6px" @click="remove(p)">删除</button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <div class="notice info mt-24">
      <span>ⓘ</span>
      <div>
        证件号在列表中已脱敏显示（如 3301**********1234）。
        实名制要求：同一证件在同一车次同一日期只能购买一张车票。
      </div>
    </div>

    <!-- 编辑弹层 -->
    <div v-if="modal" class="modal-mask" @click.self="modal = false">
      <div class="modal">
        <div class="modal-head">{{ editing ? '编辑乘车人' : '添加乘车人' }}</div>
        <div class="modal-body">
          <div class="field">
            <label>姓名</label>
            <input v-model.trim="form.name" class="input" placeholder="乘车人真实姓名" />
          </div>
          <div class="field mt-12">
            <label>证件号</label>
            <input v-model.trim="form.idCard" class="input" placeholder="18 位身份证号" />
          </div>
          <div class="field mt-12">
            <label>手机号</label>
            <input v-model.trim="form.phone" class="input" placeholder="11 位手机号" />
          </div>
          <div class="row mt-12" style="gap: 10px">
            <div class="field" style="flex: 1">
              <label>类型</label>
              <select v-model="form.passengerType" class="select">
                <option value="ADULT">成人</option>
                <option value="CHILD">儿童</option>
                <option value="STUDENT">学生</option>
              </select>
            </div>
            <div class="field" style="flex: 1">
              <label>座位偏好</label>
              <select v-model="form.seatPref" class="select">
                <option :value="null">无偏好</option>
                <option value="WINDOW">靠窗</option>
                <option value="AISLE">靠过道</option>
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
import { ref, reactive, onMounted } from 'vue'
import { api } from '../api'
import { toast } from '../store'

const list = ref([])
const loading = ref(false)
const modal = ref(false)
const editing = ref(null)
const saving = ref(false)

const form = reactive({ name: '', idCard: '', phone: '', passengerType: 'ADULT', seatPref: null })

onMounted(load)

async function load() {
  loading.value = true
  try {
    const res = await api.passengers()
    list.value = res.data || []
  } finally {
    loading.value = false
  }
}

function openAdd() {
  editing.value = null
  Object.assign(form, { name: '', idCard: '', phone: '', passengerType: 'ADULT', seatPref: null })
  modal.value = true
}

function openEdit(p) {
  editing.value = p
  Object.assign(form, {
    name: p.name, idCard: p.idCard, phone: p.phone || '',
    passengerType: p.passengerType || 'ADULT', seatPref: p.seatPref || null
  })
  modal.value = true
}

async function save() {
  if (!form.name || !form.idCard) return toast('姓名和证件号不能为空', 'error')
  saving.value = true
  try {
    if (editing.value) {
      await api.updatePassenger(editing.value.id, { ...form })
      toast('已保存', 'success')
    } else {
      await api.addPassenger({ ...form })
      toast('已添加', 'success')
    }
    modal.value = false
    await load()
  } catch (e) { /* handled */ } finally {
    saving.value = false
  }
}

async function remove(p) {
  if (!confirm(`确认删除乘车人「${p.name}」？`)) return
  try {
    await api.deletePassenger(p.id)
    toast('已删除', 'success')
    await load()
  } catch (e) { /* handled */ }
}

function typeLabel(t) { return { ADULT: '成人', CHILD: '儿童', STUDENT: '学生' }[t] || '成人' }
function prefLabel(p) { return { WINDOW: '靠窗', AISLE: '靠过道', MIDDLE: '中间' }[p] || p }
</script>