import axios from 'axios'
import { auth, clearAuth, toast } from './store'

const http = axios.create({
  baseURL: '/api',
  timeout: 20000
})

http.interceptors.request.use(config => {
  if (auth.token) {
    config.headers.Authorization = `Bearer ${auth.token}`
  }
  return config
})

http.interceptors.response.use(
  response => {
    const body = response.data
    // 业务错误：code != 0
    if (body && typeof body.code === 'number' && body.code !== 0) {
      toast(body.message || '操作失败', 'error')
      return Promise.reject(new Error(body.message || '操作失败'))
    }
    return body
  },
  error => {
    const status = error.response?.status
    const body = error.response?.data
    const msg = body?.message || error.message || '网络异常'

    if (status === 401 || body?.code === 401) {
      clearAuth()
      if (!location.hash.includes('/login')) {
        toast('登录已过期，请重新登录', 'error')
        location.hash = '#/login'
      }
    } else {
      toast(msg, 'error')
    }
    return Promise.reject(new Error(msg))
  }
)

export default http

/* ------------------------------ API ------------------------------ */
export const api = {
  // 认证
  login: data => http.post('/auth/login', data),
  register: data => http.post('/auth/register', data),
  me: () => http.get('/auth/me'),

  // 公开查询
  stations: keyword => http.get('/public/stations', { params: { keyword } }),
  seatTypes: () => http.get('/public/seat-types'),
  trains: () => http.get('/public/trains'),
  search: params => http.get('/public/search', { params }),
  stops: trainId => http.get(`/public/trains/${trainId}/stops`),
  priceTable: trainId => http.get(`/public/trains/${trainId}/price-table`),
  seatMap: params => http.get('/public/seat-map', { params }),
  captcha: () => http.get('/public/captcha'),

  // 乘车人
  passengers: () => http.get('/passengers'),
  addPassenger: data => http.post('/passengers', data),
  updatePassenger: (id, data) => http.put(`/passengers/${id}`, data),
  deletePassenger: id => http.delete(`/passengers/${id}`),

  // 订单
  createOrder: data => http.post('/orders', data),
  payOrder: (id, method = 'MOCK') => http.post(`/orders/${id}/pay`, { method }),
  cancelOrder: id => http.post(`/orders/${id}/cancel`),
  refundOrder: id => http.post(`/orders/${id}/refund`),
  changeOrder: data => http.post('/orders/change', data),
  orders: params => http.get('/orders', { params }),
  orderDetail: id => http.get(`/orders/${id}`),

  // 车票
  tickets: params => http.get('/tickets', { params }),
  ticketDetail: id => http.get(`/tickets/${id}`),

  // 候补
  createWaitlist: data => http.post('/waitlist', data),
  waitlists: () => http.get('/waitlist'),
  cancelWaitlist: id => http.delete(`/waitlist/${id}`),

  // 闸机
  gateVerify: data => http.post('/gate/verify', data),

  // 演示
  demoTicket: () => http.post('/demo/today-ticket'),

  // 管理端
  overview: () => http.get('/admin/dashboard/overview'),
  heatmap: () => http.get('/admin/dashboard/heatmap'),
  gantt: params => http.get('/admin/dashboard/gantt', { params }),
  priceCurve: params => http.get('/admin/dashboard/price-curve', { params }),
  seatTypeShare: () => http.get('/admin/dashboard/seat-type-share'),
  pricingRules: () => http.get('/admin/pricing-rules'),
  addRule: data => http.post('/admin/pricing-rules', data),
  updateRule: (id, data) => http.put(`/admin/pricing-rules/${id}`, data),
  deleteRule: id => http.delete(`/admin/pricing-rules/${id}`),
  logs: params => http.get('/admin/logs', { params }),
  users: () => http.get('/admin/users')
}