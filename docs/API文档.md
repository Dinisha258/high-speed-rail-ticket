# API 接口文档

> 基础地址：`http://127.0.0.1:8080`
> 前端开发时通过 Vite 代理访问：`http://localhost:5173/api/**`
> Swagger 风格的在线调试：启动后可用 `curl` / Postman 直接调用，见下方示例。

---

## 通用约定

### 响应结构

```json
{
  "code": 0,
  "message": "success",
  "data": { },
  "timestamp": 1796814309055
}
```

| 字段 | 说明 |
|---|---|
| `code` | `0` 成功；`400` 参数/业务错误；`401` 未登录；`403` 无权限；`429` 触发限流；`500` 服务器错误 |
| `message` | 可直接展示给用户的提示 |
| `data` | 业务数据，失败时为 `null` |

### 鉴权

除公开接口外，请求头需携带 JWT：

```
Authorization: Bearer <token>
```

token 由 `/api/auth/login` 或 `/api/auth/register` 返回，有效期 24 小时。

### 分页

分页接口统一返回：

```json
{
  "total": 27,
  "page": 1,
  "size": 10,
  "records": [ ]
}
```

### 公开接口（无需登录）

`/api/public/**`、`/api/gate/**`、`/api/auth/login`、`/api/auth/register`

---

## 一、认证

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/auth/register` | 注册 |
| POST | `/api/auth/login` | 登录 |
| GET | `/api/auth/me` | 当前用户 |

### POST /api/auth/register

```json
{
  "username": "zhangsan01",
  "password": "123456",
  "realName": "张三",
  "idCard": "330101199203041234",
  "phone": "13800000002"
}
```

约束：用户名 3~20 位字母数字下划线；密码 6~32 位。

返回：

```json
{
  "code": 0,
  "message": "注册成功",
  "data": {
    "token": "eyJhbGciOiJIUzI1NiJ9...",
    "userId": 4,
    "username": "zhangsan01",
    "role": "PASSENGER",
    "realName": "张三",
    "idCardMasked": "3301**********1234",
    "phoneMasked": "138****0002"
  }
}
```

### POST /api/auth/login

```json
{ "username": "zhangsan", "password": "123456" }
```

---

## 二、公开查询

### GET /api/public/stations

查询车站，可选 `keyword`（匹配站名/城市/拼音）。

```json
{ "code": 0, "data": [{ "id": 1, "code": "BEIJINGNAN", "name": "北京南", "city": "北京" }] }
```

### GET /api/public/seat-types

返回三种席别及其票价系数。

### GET /api/public/search

**核心查票接口**。

| 参数 | 必填 | 说明 |
|---|---|---|
| `fromStationId` | 是 | 出发站 id |
| `toStationId` | 是 | 到达站 id |
| `date` | 是 | 乘车日期 `yyyy-MM-dd` |

```
GET /api/public/search?fromStationId=1&toStationId=14&date=2026-12-12
```

```json
{
  "code": 0,
  "data": [
    {
      "trainId": 1,
      "trainNo": "G1",
      "trainType": "G",
      "fromStationId": 1,
      "fromStationName": "北京南",
      "fromSeq": 0,
      "departTime": "07:00",
      "toStationId": 14,
      "toStationName": "上海虹桥",
      "toSeq": 4,
      "arriveTime": "12:26",
      "duration": "5小时26分",
      "distanceKm": 1318,
      "crossDay": false,
      "seats": [
        {
          "seatTypeId": 1,
          "seatTypeName": "二等座",
          "seatTypeCode": "SECOND",
          "basePrice": 606.3,
          "factor": 1.000,
          "price": 606.3,
          "available": 450,
          "display": "有",
          "hint": null
        },
        { "seatTypeId": 2, "seatTypeName": "一等座", "price": 970.0, "available": 104, "display": "有" },
        { "seatTypeId": 3, "seatTypeName": "商务座", "price": 1818.8, "available": 15, "display": "15" }
      ]
    }
  ]
}
```

> `available` 是**按区间统计**的余票：`display` 为 `无` / `有`（≥20 张）/ 具体数字。

### GET /api/public/trains/{trainId}/stops

车次途经站（含站序、到发时刻、累计里程）。

### GET /api/public/trains/{trainId}/price-table

区间票价表：该车次所有起终点组合的票价。

### GET /api/public/seat-map

座位图。

| 参数 | 说明 |
|---|---|
| `trainId` | 车次 |
| `date` | 日期 |
| `fromSeq` / `toSeq` | 区间 |
| `seatTypeId` | 席别 |

返回按车厢分组的座位数组，`occupied` 表示该座位在目标区间已被占用：

```json
{
  "code": 0,
  "data": {
    "1": [
      { "id": 1139, "carriageNo": 1, "seatNo": "01A", "position": "WINDOW", "occupied": true },
      { "id": 1140, "carriageNo": 1, "seatNo": "01B", "position": "MIDDLE", "occupied": false }
    ]
  }
}
```

### GET /api/public/captcha

生成数学验证码（被限流后使用）。

```json
{ "code": 0, "data": { "captchaId": "a1b2c3...", "question": "7 + 12 = ?" } }
```

### GET /api/public/health

健康检查。

---

## 三、乘车人

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/passengers` | 我的乘车人（证件号已脱敏） |
| POST | `/api/passengers` | 新增 |
| PUT | `/api/passengers/{id}` | 修改 |
| DELETE | `/api/passengers/{id}` | 删除 |

```json
{
  "name": "张三",
  "idCard": "330101199203041234",
  "phone": "13800000002",
  "passengerType": "ADULT",
  "seatPref": "WINDOW"
}
```

`passengerType`：`ADULT` / `CHILD` / `STUDENT`；`seatPref`：`WINDOW` / `AISLE` / `MIDDLE` / `null`

---

## 四、订单

### POST /api/orders　下单

```json
{
  "trainId": 1,
  "travelDate": "2026-12-12",
  "fromSeq": 0,
  "toSeq": 2,
  "seatTypeId": 1,
  "passengers": [
    { "passengerId": 1 },
    { "name": "李四", "idCard": "330101199505061234", "seatPref": "AISLE" },
    { "passengerId": 2, "seatId": 1201 }
  ],
  "captchaToken": null
}
```

| 字段 | 说明 |
|---|---|
| `passengers[].passengerId` | 从常用乘车人选；与 `name`+`idCard` 二选一 |
| `passengers[].seatId` | 指定座位；为空则自动分座 |
| `captchaToken` | 被限流后携带，格式 `captchaId:答案` |

返回订单详情（见下）。

**错误示例**

```json
{ "code": 400, "message": "乘车人 张三 在该车次该日期已有有效车票（实名制限购一张）" }
{ "code": 400, "message": "该区间已无余票，可尝试候补购票" }
{ "code": 429, "message": "操作过于频繁，请稍后再试（60 秒内最多下单 10 次）" }
```

### POST /api/orders/{id}/pay　支付（模拟）

```json
{ "method": "MOCK" }
```

支付成功后自动出票（生成 `ticket` 记录与 HMAC 签名）。

### POST /api/orders/{id}/cancel　取消待支付订单

释放区间，可能立即触发候补派票。

### POST /api/orders/{id}/refund　退票

返回：

```json
{
  "code": 0,
  "message": "退票成功",
  "data": {
    "orderNo": "OD202612091904395888",
    "amount": 1818.80,
    "feeRate": 0.05,
    "fee": 90.94,
    "refundAmount": 1727.86,
    "hoursBefore": 107,
    "message": "退票成功，退款 1727.86 元将于 1-3 个工作日到账"
  }
}
```

### POST /api/orders/change　改签

```json
{
  "orderId": 3,
  "newTrainId": 2,
  "newTravelDate": "2026-12-29",
  "newFromSeq": 0,
  "newToSeq": 1,
  "newSeatTypeId": 1
}
```

原订单置为 `CHANGED`，新订单 `order_type='CHANGED'`，差价多退少补。

### GET /api/orders　订单列表

| 参数 | 说明 |
|---|---|
| `page` / `size` | 分页，默认 1 / 10 |
| `status` | `PENDING_PAY` / `PAID` / `REFUNDED` / `CHANGED` / `CANCELLED` |
| `startDate` / `endDate` | 按**乘车日期**筛选 |
| `keyword` | 订单号或车次号 |

### GET /api/orders/{id}　订单详情

```json
{
  "code": 0,
  "data": {
    "order": { "orderNo": "...", "trainNo": "G1", "status": "PAID", "totalAmount": 606.3 },
    "items": [{ "passengerName": "张三", "carriageNo": 1, "seatNo": "01A", "price": 606.3 }],
    "tickets": [{ "ticketNo": "T20261209...", "status": "VALID", "qrSign": "m1OxiN4..." }],
    "payments": [{ "method": "MOCK", "amount": 606.3 }],
    "refunds": [],
    "qrPayload": "{\"t\":\"T2026...\",\"s\":\"m1Oxi...\",\"d\":\"2026-12-12\"}"
  }
}
```

---

## 五、车票与闸机

### GET /api/tickets　我的车票

| 参数 | 说明 |
|---|---|
| `page` / `size` | 分页 |

### GET /api/tickets/{id}　车票详情

返回车票与可直接渲染二维码的 `qrPayload`。

### POST /api/gate/verify　闸机核销（无需登录）

**验签 → 状态校验 → 日期校验 → 一次性核销**

```json
{ "ticketNo": "T202612091907218717", "sign": "m1OxiN4xi8ejdKMztPHSvq30Y5EXh9toJV1M6_HMMyY" }
```

成功：

```json
{
  "code": 0,
  "message": "核销成功",
  "data": {
    "ticketNo": "T202612091907218717",
    "passengerName": "张三",
    "status": "USED",
    "message": "核销成功，祝您旅途愉快"
  }
}
```

失败：

| 场景 | message |
|---|---|
| 签名不符 | 车票签名无效，疑似伪造 |
| 重复核销 | 该车票已检票，请勿重复进站 |
| 非当天 | 非乘车日期，无法检票（车票日期 2026-12-14） |

---

## 六、候补

### POST /api/waitlist　登记候补

```json
{
  "trainId": 1,
  "travelDate": "2026-12-14",
  "fromSeq": 0,
  "toSeq": 4,
  "seatTypeId": 3,
  "passengerId": 3,
  "expireAt": null
}
```

`expireAt` 为空时默认「发车前 2 小时」。返回含 `queueNo` 排队号。

### GET /api/waitlist　我的候补

### DELETE /api/waitlist/{id}　取消候补

---

## 七、管理端（需 `ADMIN` 角色）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/admin/dashboard/overview` | 看板概览（销售额、订单数、趋势、TOP5、席别占比） |
| GET | `/api/admin/dashboard/heatmap` | 上座率热力图（未来 7 天） |
| GET | `/api/admin/dashboard/gantt?trainId=&date=` | 座位占用甘特图数据 |
| GET | `/api/admin/dashboard/price-curve?trainId=&fromSeq=&toSeq=&seatTypeId=` | 未来 30 天价格曲线 |
| GET | `/api/admin/dashboard/seat-type-share` | 席别销量占比 |
| GET | `/api/admin/pricing-rules` | 定价规则列表 |
| POST | `/api/admin/pricing-rules` | 新增规则 |
| PUT | `/api/admin/pricing-rules/{id}` | 修改规则 |
| DELETE | `/api/admin/pricing-rules/{id}` | 删除规则 |
| GET | `/api/admin/logs?page=&size=&action=&userId=` | 操作日志 |
| GET | `/api/admin/users` | 用户列表（已脱敏） |

### 看板概览返回

```json
{
  "code": 0,
  "data": {
    "todaySales": 28318.50,
    "todayOrders": 24,
    "pendingOrders": 0,
    "totalOrders": 27,
    "totalUsers": 3,
    "checkedTickets": 1,
    "waitingCount": 0,
    "todayRefundCount": 2,
    "todayRefundAmount": 3455.72,
    "todayRefundFee": 181.88,
    "salesTrend": [{ "d": "2026-12-09", "cnt": 24, "amount": 28318.50 }],
    "topRoutes": [{ "fromStation": "北京南", "toStation": "上海虹桥", "cnt": 18, "amount": 27568.8 }],
    "seatTypeShare": [{ "seatTypeName": "商务座", "cnt": 15, "amount": 27282 }]
  }
}
```

### 甘特图返回

```json
{
  "code": 0,
  "data": {
    "trainNo": "G1",
    "travelDate": "2026-12-12",
    "stations": ["北京南", "天津南", "济南西", "南京南", "上海虹桥"],
    "seqs": [0, 1, 2, 3, 4],
    "totalSeats": 2,
    "segments": [
      { "seatId": 1, "carriageNo": 1, "seatNo": "01A", "startSeq": 0, "endSeq": 2, "passengerName": "张三", "status": "VALID" },
      { "seatId": 1, "carriageNo": 1, "seatNo": "01A", "startSeq": 2, "endSeq": 3, "passengerName": "李四", "status": "VALID" }
    ]
  }
}
```

### 定价规则字段

```json
{
  "ruleName": "早鸟特惠",
  "daysMin": 16, "daysMax": 365,
  "hourMin": null, "hourMax": null,
  "discount": 0.900,
  "priority": 10,
  "enabled": 1
}
```

`hourMin/hourMax` 为 `null` 表示「天数规则」，非 `null` 表示「时段规则」；
两类规则各自取优先级最高的一条，系数相乘后夹在 `[0.70, 1.30]`。

---

## 八、演示辅助

### POST /api/demo/today-ticket

为当前用户购买一张「今天、尚未发车」的车票，用于演示闸机核销。
**仅供课程演示，真实系统不应存在此接口。**

---

## 九、快速自测

```bash
# 登录
curl -X POST http://127.0.0.1:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"zhangsan","password":"123456"}'

# 查票（北京南 → 上海虹桥）
curl "http://127.0.0.1:8080/api/public/search?fromStationId=1&toStationId=14&date=2026-12-12"

# 下单（带上一步的 token）
curl -X POST http://127.0.0.1:8080/api/orders \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <token>" \
  -d '{"trainId":1,"travelDate":"2026-12-12","fromSeq":0,"toSeq":2,"seatTypeId":1,"passengers":[{"passengerId":1}]}'
```