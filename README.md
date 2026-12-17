# 高铁购票系统

> 软件工程 / 数据库课程设计 · 期末综合作业
> Spring Boot 3 + MyBatis + MySQL 8 + Vue 3

一个可运行、可演示的高铁购票系统，对标 12306 的主要流程。
核心亮点是 **同一座位不同区间可以重复售卖（区间复用）**，并在高并发下保证不超卖。

---

## 一、技术栈

| 层次 | 选型 | 说明 |
|---|---|---|
| 后端 | Spring Boot 3.5.16 + Java 17 | RESTful API |
| 持久层 | MyBatis 3.0.4（注解 + 动态 SQL） | 区间冲突判定用 SQL 表达 |
| 数据库 | MySQL 8.0.46（InnoDB） | 18 张表，可选 Redis 缓存 |
| 鉴权 | JWT（jjwt 0.12.6）+ BCrypt 加盐 | `spring-security-crypto` |
| 前端 | Vue 3 + Vite 6 + Vue Router | 无 UI 框架，纯手写 CSS 设计系统 |
| 图表 | ECharts 5 | 销售趋势、上座率热力图、价格曲线 |
| 二维码 | qrcode | 电子客票 |
| 测试 | JUnit 5 + Mockito | 30 个单元测试 |

## 二、目录结构

```
high-speed train ticket purchase platform/
├── backend/                    # Spring Boot 后端
│   ├── src/main/java/com/hsr/ticket/
│   │   ├── common/             # 统一响应、异常、鉴权上下文、拦截器
│   │   ├── config/             # Web 配置、业务配置
│   │   ├── controller/         # 9 个 REST 控制器
│   │   ├── domain/             # 16 个实体
│   │   ├── dto/                # 请求/响应对象
│   │   ├── mapper/             # 18 个 MyBatis Mapper
│   │   ├── service/            # 业务逻辑（下单/退改/候补/看板…）
│   │   ├── job/                # 定时任务
│   │   ├── bootstrap/          # 演示数据播种
│   │   └── util/               # 区间运算、退票规则、脱敏、JWT
│   └── src/test/java/          # 单元测试
├── frontend/                   # Vue 3 前端
│   └── src/
│       ├── views/              # 页面（用户端 11 个 + 管理端 4 个）
│       ├── components/
│       ├── api.js              # 接口封装
│       ├── router.js
│       └── store.js
├── db/
│   ├── 01_schema.sql           # 建表脚本（18 张表）
│   ├── 02_seed.sql             # 种子数据（40 站 / 20 车次 / 11380 座位）
│   ├── hsr_ticket_full.sql     # 完整备份（结构 + 数据），Navicat 可直接导入
│   └── gen_seed.py             # 种子数据生成器
├── test/
│   ├── concurrency_test.py     # 并发压测脚本
│   └── concurrency_report.md   # 压测报告（脚本生成）
├── start.ps1                   # 一键启动
├── stop.ps1                    # 一键停止
└── docs/
    ├── 数据库设计说明.md
    ├── Navicat使用说明.md
    ├── API文档.md
    └── 演示报告.md
```

## 三、快速启动

### 0. 前置条件（本机已具备）

| 组件 | 版本 | 路径 |
|---|---|---|
| MySQL | 8.0.46 | `F:\mysqlapp\bin\mysql.exe`，服务名 `MySQL80_2` |
| JDK | 17.0.20 | `F:\JDK` |
| Maven | 3.9.16 | `C:\Users\<你>\.m2\wrapper\dists\apache-maven-3.9.16-bin\...` |
| Node.js | 24.21.0 | `E:\node.js` |

### 一键启动（推荐）

数据库已经建好并导入过数据之后，以后每次启动只需要：

```powershell
# 在项目根目录执行
powershell -ExecutionPolicy Bypass -File .\start.ps1
```

脚本会自动完成：检查 MySQL → 检查数据库 → 检查 jar（没有就打包）→ 启动后端并等待健康检查 →
启动前端 → 打开浏览器。**脚本是幂等的**，已经在跑的服务会自动跳过，重复执行不会端口冲突。

停止服务：

```powershell
powershell -ExecutionPolicy Bypass -File .\stop.ps1
```

> 也可以直接在文件上右键 →「使用 PowerShell 运行」。
> 如果提示「禁止运行脚本」，用上面的 `-ExecutionPolicy Bypass` 形式，或先执行一次
> `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned`。

### 手动启动（三步）

#### 1) 建库并导入数据（约 10 秒）

```powershell
$mysql = 'F:\mysqlapp\bin\mysql.exe'
& $mysql -h 127.0.0.1 -P 3306 -u root -p123456 --default-character-set=utf8mb4 `
        -e "source E:/项目路径/db/01_schema.sql"
& $mysql -h 127.0.0.1 -P 3306 -u root -p123456 --default-character-set=utf8mb4 `
        -e "source E:/项目路径/db/02_seed.sql"
```

> 数据库名 `hsr_ticket`，连接信息在 `backend/src/main/resources/application.yml`，
> 默认 `root / 123456`，如与你本机不同请修改该文件。

#### 2) 启动后端（约 30 秒）

```powershell
$env:JAVA_HOME = 'F:\JDK'
cd backend
mvn -DskipTests package
java -jar target/ticket-platform.jar
```

启动后：
- 接口服务：<http://127.0.0.1:8080>
- 健康检查：<http://127.0.0.1:8080/api/public/health>

> 首次启动会自动播种一批演示订单（区间复用示例、商务座售罄场景），
> 已有订单时自动跳过。想关掉可在 `application.yml` 设置 `hsr.demo.seed: false`。

#### 3) 启动前端（约 1 分钟）

```powershell
cd frontend
npm install      # 首次执行
npm run dev
```

打开 <http://localhost:5173>（或 <http://127.0.0.1:5173>）。
Vite 已配置 `/api` 代理到后端 8080 端口，无需额外配置跨域。

### 演示账号

| 角色 | 用户名 | 密码 |
|---|---|---|
| 管理员 | `admin` | `admin123` |
| 乘客 | `zhangsan` | `123456` |
| 乘客 | `lisi` | `123456` |

---

## 四、功能清单

### 必做部分（全部完成）

| 模块 | 实现情况 |
|---|---|
| 用户与权限 | 注册/登录（BCrypt 加盐）、乘客/管理员两种角色、常用乘车人维护、身份证脱敏 |
| 车次与票务 | 40 个车站、20 个车次、85 个途经站、11380 个物理座位；按日期+出发站+到达站查余票；**票价按实际乘坐区间里程计算** |
| 购票流程 | 选车次 → 选座（自动/自选）→ 选乘车人 → 支付 → 出票；订单状态机 待支付→已支付→已乘车，可取消/退票；**事务+锁防超卖** |
| 退票与改签 | 手续费分四档（8 天以上免费 / 48h 以上 5% / 24h 以上 10% / 24h 内 20%）；改签重查余票、差价多退少补 |
| 订单查询 | 按时间范围、状态筛选 + 分页 + 订单详情 |

### 选做功能（5 个）

| 功能 | 实现要点 |
|---|---|
| **动态定价** | 天数规则 × 时段规则相乘，系数夹在 0.70~1.30；下单时把价格快照写进订单；管理端有 30 天价格曲线 |
| **实名制与防刷** | 同证件+同车次+同日期限购 1 张；内存滑动窗口限流（默认 60 秒 10 次）+ 数学验证码；异常操作落库 |
| **候补购票** | 排队号按登记顺序；退票/取消/改签释放区间后发布事件，**事务提交后**按序自动派票；到截止时间自动过期 |
| **电子客票与检票** | HMAC-SHA256 对「票号+日期+座位+区间」签名，二维码携带签名；闸机端重新签名比对 + 一次性核销 |
| **运营数据看板** | 当日销售额、7 日趋势、上座率热力图、热门线路 TOP5、席别占比、退票统计 |

### 重点延伸

| 延伸 | 实现 |
|---|---|
| 余票按区间统计 | 不同区间余票分别计算（北京南→济南西 ≠ 北京南→上海虹桥） |
| 系统自动分座 | 按座位偏好（靠窗/过道）挑选区间不冲突的座位 |
| 区间票价表 | 任意起终点组合按里程算价 |
| 座位占用甘特图 | 后台可视化每个座位各区间被谁占用 |

---

## 五、核心实现

### 1. 同一座位区间复用

座位拆成两张表：

- `seat` —— 物理座位（资产），不绑定日期与区间
- `seat_segment` —— 某座位在某天某区间被谁占了

区间用**左闭右开** `[start_seq, end_seq)` 表示，重叠判定：

```
newStart < oldEnd && newEnd > oldStart
```

首尾相接（`newStart == oldEnd`）不算重叠，所以北京南→济南西、济南西→南京南、南京南→上海虹桥
可以卖给同一位座位上的三位乘客。

### 2. 并发防超卖（踩过两个坑）

**坑一：REPEATABLE READ 快照读导致超卖**

MySQL 默认隔离级别下，普通 `SELECT` 读的是事务开始时的快照。
即使已经拿到了行锁，也看不到别的已提交事务刚插入的区间 —— 于是两单都判定"无冲突"。
**修复**：权威重叠检查改成锁定读 `SELECT ... FOR UPDATE`。

**坑二：`INSERT IGNORE` + `FOR UPDATE` 的锁升级死锁**

早期用 `INSERT IGNORE` 保证库存锚点行存在，命中重复键时只加**共享锁**；
两个事务都拿到共享锁后再各自 `FOR UPDATE` 升级为排他锁，互相等待 → 死锁。
**修复**：改用 `INSERT ... ON DUPLICATE KEY UPDATE`，一步取得排他锁。

最终方案：

1. 余票预检（快速失败，不加锁）
2. 选座（区间冲突判定）
3. 按 `seatId` 升序对 `seat_inventory`（座位×日期）加排他锁 —— 升序避免交叉死锁
4. 锁定读复查区间冲突
5. 写订单/明细/区间
6. 冲突或死锁则整单回滚并重试（最多 3 次）

### 3. 候补派票

用 Spring 事件解耦：订单侧发布 `SeatReleasedEvent`，候补侧用
`@TransactionalEventListener(AFTER_COMMIT)` 监听，在事务提交后按排队号匹配，
避免「订单服务 → 候补服务 → 订单服务」的循环依赖。

### 4. 电子客票防伪

```
sign = Base64URL(HMAC-SHA256(ticketNo|date|seatId|startSeq|endSeq, serverKey))
```

闸机端用数据库里的票面信息重新计算签名，与提交值比对；签名字符串必须完全一致才放行，
核销用带状态守卫的 `UPDATE ... WHERE id=? AND status='VALID'` 保证一张票只能进站一次。

---

## 六、测试

### 单元测试（30 个）

```powershell
cd backend
$env:JAVA_HOME = 'F:\JDK'
mvn test
```

覆盖：票价里程计算、动态定价分档与叠加、退票手续费四档边界、
区间重叠判定（首尾相接/部分重叠/完全包含）、自动分座偏好、电子客票签名与防篡改。

### 并发压测

```powershell
python test/concurrency_test.py --users 100
```

实测结果（100 并发）：

| 场景 | 结果 |
|---|---|
| 剩 1 张票，100 人抢 | **成功 1 单**，99 单被拒 |
| 剩 5 张票，100 人抢 | **成功 5 单**，6 单在锁竞争阶段被区间冲突拒绝 |
| 查票接口 P95 | **32 ms**（要求 500 ms 以内） |

详细报告见 `test/concurrency_report.md`。

### 甘特图演示数据

想快速看到「同一座位多段复用」的完整形态，可以一键生成演示占用：

```powershell
python test/seed_gantt_demo.py            # 写入 G1 / 今天+3 的 34 条区间
python test/seed_gantt_demo.py --verify-only   # 只查看，不写入
```

写入后打开 <http://localhost:5173/#/admin/gantt>（默认就是 G1 + 今天+3），
可以看到 21 个座位上的 34 段占用，其中 `1车01C` 被四位乘客分成
北京南→天津南→济南西→南京南→上海虹桥 四段连续售卖。

脚本是幂等的，重复执行会自动跳过已占用的区间。

---

## 七、已知限制

- 支付为模拟支付（`MOCK`），没有接入真实支付网关。
- 限流与验证码存在 JVM 内存中，多实例部署需换成 Redis。
- 候补兑现后直接生成已支付订单（模拟自动扣款），真实系统需要用户确认。
- 座位排布优化（贪心）未实现，属于选做的进阶项。
- 余票查询为实时计算，热点车次可加一层缓存。

## 八、文档

- [答辩指南](docs/答辩指南.md)　（看懂项目 + 30 个预判问题 + 现场改代码预案）
- [数据库设计说明](docs/数据库设计说明.md)
- [Navicat 使用说明](docs/Navicat使用说明.md)　（连接配置、导入迁移、改数据规范）
- [API 文档](docs/API文档.md)
- [演示报告](docs/演示报告.md)
- [并发压测报告](test/concurrency_report.md)