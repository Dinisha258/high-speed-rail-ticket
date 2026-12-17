# Navicat 使用说明

> 用 Navicat 连接、导入、修改、迁移本项目的 MySQL 数据库
> 适用：MySQL 8.0.46（本机）、Navicat 12 / 15 / 16 / 17

---

## 一、连接配置

新建连接 → **MySQL**，填下面这些：

| 字段 | 值 |
|---|---|
| 连接名 | `HSR高铁购票`（随意） |
| 主机 | `127.0.0.1` |
| 端口 | `3306` |
| 用户名 | `root` |
| 密码 | `123456` |
| 数据库 | `hsr_ticket`（连接后左侧列表里选） |
| 字符集 | `utf8mb4`（**必须**，否则中文乱码） |

点「测试连接」→ 成功后「确定」。

> 这台机器上有两个 MySQL 服务（`MySQL80` 已停止、`MySQL80_2` 运行中，端口 3306）。
> Navicat 连 `127.0.0.1:3306` 连到的就是运行中的那个，不用管服务名。

### 连不上？90% 是这一个原因

**报错 `Authentication plugin 'caching_sha2_password' cannot be loaded`（错误码 1251 / 2059）**

MySQL 8 默认用 `caching_sha2_password` 认证插件，**Navicat 15 及更早版本不支持**。两种解法：

**解法 A（推荐）**：升级到 Navicat 16 或以上，原生支持，什么都不用改。

**解法 B**：把 root 的认证方式改回旧插件。在命令行执行一次：

```powershell
& 'F:\mysqlapp\bin\mysql.exe' -u root -p123456 -e "ALTER USER 'root'@'localhost' IDENTIFIED WITH mysql_native_password BY '123456'; FLUSH PRIVILEGES;"
```

改完 Navicat 就能连了。**对本项目无影响** —— Java 端用的 `mysql-connector-j 8.x` 两种插件都支持，
应用照常运行（已验证）。

> 如果以后想改回来：
> `ALTER USER 'root'@'localhost' IDENTIFIED WITH caching_sha2_password BY '123456';`

---

## 二、导入数据

项目 `db/` 目录下有三个 SQL 文件，用途不同：

| 文件 | 内容 | 什么时候用 |
|---|---|---|
| `hsr_ticket_full.sql` | **建库 + 18 张表 + 全部现有数据**（含你测试时下的订单） | 迁移、备份、换机器恢复 |
| `01_schema.sql` | 只建库和表（会先 `DROP DATABASE`） | 想从零开始 |
| `02_seed.sql` | 只灌初始数据（40 站、20 车次、11380 座位、3 个账号） | 表已建好，只补数据 |

### 方式 A：导入完整备份（最快，推荐）

1. Navicat 里双击连接打开数据库列表
2. **右键连接名 → 运行 SQL 文件…**
3. 文件选 `db/hsr_ticket_full.sql`
4. 编码选 `utf8mb4`
5. 取消勾选「遇到错误继续」
6. 点「开始」

跑完左侧刷新，会出现 `hsr_ticket` 库，18 张表都在，数据也在。

> 这个文件里带 `CREATE DATABASE` 和 `DROP TABLE`，所以**目标库已有同名表会被覆盖**，注意别导错环境。

### 方式 B：从零重建（干净初始数据，没有测试订单）

依次运行两个文件：

```
db/01_schema.sql    → 建库 + 建表（先 DROP DATABASE hsr_ticket）
db/02_seed.sql      → 灌入初始数据
```

### 方式 C：数据传输（把一个库整体搬到另一个库）

想把数据迁到另一台 MySQL（比如同学电脑、云服务器）：

1. 在 Navicat 建两个连接：`源库`（本机）和 `目标库`（对方）
2. 打开目标连接 → 右键 → **数据传输**
3. 源选 `127.0.0.1 / hsr_ticket`，目标选 `对方连接 / hsr_ticket`
4. 勾选「创建目标数据库」「全部表」「包含数据」
5. 选项里把「**遇到错误继续**」**取消勾选**
6. 点「开始」

> 迁移前建议先在目标库上确认字符集是 `utf8mb4`，否则中文会变 `???`。

---

## 三、迁移到别的机器 / 别的 MySQL 之后

数据搬过去了，**应用还得指过去**。改这个文件：

`backend/src/main/resources/application.yml`

```yaml
spring:
  datasource:
    url: jdbc:mysql://新主机:3306/hsr_ticket?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false&rewriteBatchedStatements=true
    username: 新用户名
    password: 新密码
```

三个容易漏的点：

| 点 | 说明 |
|---|---|
| `serverTimezone=Asia/Shanghai` | 少了会报时区错误，或者时间差 8 小时 |
| `allowPublicKeyRetrieval=true` | 目标库若仍是 `caching_sha2_password`，缺这个参数会连不上 |
| 目标账号权限 | 对方给的账号得有 `hsr_ticket` 库的 SELECT/INSERT/UPDATE/DELETE/CREATE 权限 |

改完重启后端即可（`stop.ps1` → `start.ps1`）。

---

## 四、用 Navicat 改数据的规矩

⚠️ 这个库不是普通的管理系统 —— **`seat_segment` 表里存的是"座位在哪个区间被谁占了"，
手工改它会让区间复用彻底错乱**。按下面三类来对待：

### ✅ 可以放心改（基础数据）

| 表 | 能改什么 | 注意 |
|---|---|---|
| `station` | 车站名、城市、拼音 | 改了站点名，历史订单的展示会跟着变 |
| `train` | 车次号、类型、状态 | 停运把 `status` 设 0 |
| `seat_type` | 席别名称、`price_factor` 系数 | 只影响**新订单**，历史订单已快照金额 |
| `pricing_rule` | 折扣系数、天数/时段区间、启用开关 | 管理端页面也能改，效果一样 |
| `pricing_rule.enabled` | 0/1 | 停用规则后价格立即变化（新订单） |
| `sys_user` | `real_name` / `phone` / `role` | 把普通用户提权成管理员就改 `role='ADMIN'` |
| `passenger` | 乘车人信息 | — |

**典型操作：把某个账号提成管理员**

```sql
USE hsr_ticket;
UPDATE sys_user SET role = 'ADMIN' WHERE username = 'zhangsan';
```
无需重启，下次登录即生效（JWT 里带的是签发时的角色，**要重新登录**）。

### ⚠️ 谨慎改（改了要同步）

| 表 | 风险 | 正确做法 |
|---|---|---|
| `train_stop` | 改 `seq`（站序）会让已有区间 `[start_seq, end_seq)` 全部错位 | 改站序前，先删掉该车次该日期之后的 `seat_segment`，或干脆重灌数据 |
| `seat` | 删座位会**级联删除**它在 `seat_segment` 里的所有占用记录（外键 `ON DELETE CASCADE`） | 删之前先确认这些区间没被已支付订单引用 |
| `carriage` | 删车厢会级联删座位 | 同上 |
| `train` | 删车次会级联删途经站、座位、区间 | 千万别直接删，先改 `status=0` 停运 |

**加一个车站 / 加一个车次**（这是最常见的需求）：

```sql
-- 1) 加车站
INSERT INTO station (code, name, city, pinyin) VALUES ('ZHENGZHOUDONG2', '郑州航空港', '郑州', 'zhengzhouhangkonggang');

-- 2) 加车次
INSERT INTO train (train_no, train_type, start_station_id, end_station_id, status)
VALUES ('G999', 'G', 1, 14, 1);

-- 3) 加途经站（seq 必须从 0 开始连续，distance_km 必须递增）
INSERT INTO train_stop (train_id, seq, station_id, arrive_time, depart_time, distance_km, day_offset) VALUES
(21, 0, 1,  NULL,     '07:00', 0,    0),
(21, 1, 12, '08:41',  '08:44', 406,  0),
(21, 2, 14, '12:26',  NULL,    1318, 0);
```

**但 seats 不会自动生成** —— 座位是另一批数据。最省事的办法是改 `db/gen_seed.py` 里的 `TRAINS` 列表，
重新生成再导入（见第六节）。

### 🚫 不要手工改（交给应用）

| 表 | 为什么 |
|---|---|
| `seat_segment` | 区间复用的核心。手工插一条重叠区间 = 超卖 |
| `seat_inventory` | 并发行锁的锚点行，手工删会影响并发控制 |
| `ticket_order` / `ticket` | 订单状态机，跳状态会让出票/退票逻辑错乱 |
| `payment` / `refund_record` | 资金流水，只能由业务生成 |
| `waitlist` | 改状态会绕过派票逻辑，应该让系统自己兑现 |

> 如果只是想"改一笔订单的状态"（比如演示时想造一个已退票订单），
> **在应用里点退票**比改表安全得多 —— 应用会把区间、车票、退款记录一起改对。

---

## 五、改完之后怎么验证没搞坏

在 Navicat 的查询窗口里跑这两条：

### 1. 区间重叠检查（**必须返回 0**）

```sql
SELECT COUNT(*) AS overlapping_pairs
FROM seat_segment a
JOIN seat_segment b
  ON a.seat_id = b.seat_id
 AND a.travel_date = b.travel_date
 AND a.id < b.id
WHERE a.status = 'VALID'
  AND b.status = 'VALID'
  AND a.start_seq < b.end_seq
  AND a.end_seq > b.start_seq;
```

返回 0 说明没有任何两条有效区间重叠，区间复用是健康的。

### 2. 某座位某天的占用明细

```sql
SELECT s.carriage_no, s.seat_no, g.travel_date, g.start_seq, g.end_seq,
       i.passenger_name, g.status
FROM seat_segment g
JOIN seat s ON s.id = g.seat_id
LEFT JOIN order_item i ON i.order_id = g.order_id AND i.seat_id = g.seat_id
WHERE s.id = 1
ORDER BY g.travel_date, g.start_seq;
```

正常应该看到同一个座位在多天、或同一天多个不重叠的区间。

---

## 六、重置演示数据

演示前想清掉测试订单、恢复成"刚答辩完"的干净状态：

```sql
USE hsr_ticket;
SET FOREIGN_KEY_CHECKS = 0;
TRUNCATE TABLE refund_record;
TRUNCATE TABLE payment;
TRUNCATE TABLE ticket;
TRUNCATE TABLE order_item;
TRUNCATE TABLE seat_segment;
TRUNCATE TABLE seat_inventory;
TRUNCATE TABLE ticket_order;
TRUNCATE TABLE waitlist;
TRUNCATE TABLE operation_log;
SET FOREIGN_KEY_CHECKS = 1;
```

**只清业务数据，主数据（车站/车次/座位/账号/规则）保留。**
清完重启后端，`DemoDataSeeder` 会自动重新播种 24 单演示数据（因为订单表空了）。

> 想连账号和主数据一起重置：重新导入 `db/01_schema.sql` + `db/02_seed.sql`。

---

## 七、Navicat 设置建议

| 位置 | 设置 | 原因 |
|---|---|---|
| 连接属性 → 高级 → 编码 | `utf8mb4` | 否则中文变问号 |
| 连接属性 → 常规 → 保持连接间隔 | 240 秒 | 防止长时间不用连接被断开 |
| 工具 → 选项 → 记录 | 打开「显示受影响的行数」 | 改数据时能立刻看到影响了几行 |
| 「安全更新」开关（工具栏） | **建议保持开启** | 开着时 `UPDATE`/`DELETE` 不带 `WHERE` 会被拒绝，能救命 |

> 关掉「安全更新」后，一条 `DELETE FROM ticket_order;` 就能把订单全清了，**默认别关**。

---

## 八、和命令行脚本的对照

| 目的 | Navicat | 命令行 |
|---|---|---|
| 看数据 | 双击表 → 数据页 | `SELECT * FROM ...` |
| 导库 | 右键连接 → 运行 SQL 文件 | `mysql -e "source xxx.sql"` |
| 备份 | 右键库 → 转储 SQL 文件 → 结构和数据 | `mysqldump --databases hsr_ticket` |
| 恢复 | 右键连接 → 运行 SQL 文件 | `mysql < dump.sql` |
| 迁移 | 右键 → 数据传输 | `mysqldump` + `mysql <` |

本项目的 `db/hsr_ticket_full.sql` 就是这么导出来的：

```powershell
& 'F:\mysqlapp\bin\mysqldump.exe' -h 127.0.0.1 -P 3306 -u root -p123456 `
    --databases hsr_ticket --default-character-set=utf8mb4 `
    --single-transaction --triggers --set-gtid-purged=OFF `
    --result-file="hsr_ticket_full.sql"
```

---

## 九、顺手可用的 SQL

```sql
-- 今天卖了多少
SELECT COUNT(*) AS 单数, IFNULL(SUM(total_amount),0) AS 销售额
FROM ticket_order WHERE status IN ('PAID','COMPLETED') AND DATE(paid_at) = CURDATE();

-- 某车次某日卖了哪些区间（甘特图的原始数据）
SELECT s.carriage_no, s.seat_no, g.start_seq, g.end_seq, i.passenger_name
FROM seat_segment g
JOIN seat s ON s.id = g.seat_id
LEFT JOIN order_item i ON i.order_id = g.order_id AND i.seat_id = g.seat_id
WHERE g.train_id = 1 AND g.travel_date = CURDATE() + INTERVAL 3 DAY AND g.status = 'VALID'
ORDER BY s.carriage_no, s.seat_no, g.start_seq;

-- 各席别剩余座位数
SELECT st.name, COUNT(*) FROM seat s JOIN seat_type st ON st.id = s.seat_type_id
GROUP BY st.name;

-- 把某张票改成已退（⚠️ 演示用，正常应走应用退票）
-- UPDATE ticket SET status='REFUNDED' WHERE ticket_no='T20261209...';
```

最后那条我特意注释掉了 —— **改票状态请走应用**，否则 `seat_segment` 不会释放，座位会一直占着。