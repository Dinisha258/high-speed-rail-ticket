-- =====================================================================
--  高铁购票系统 · 数据库建表脚本 (DDL)
--  MySQL 8.0.46  |  utf8mb4  |  InnoDB
--  设计要点：
--    1. seat 表只描述「物理座位是资产」，seat_segment 表描述
--       「某座位在某天某区间被谁占了」——这是区间复用的核心。
--    2. seat_segment 行用左闭右开 [start_seq, end_seq) 表达，
--       首尾相接（前车到站序=后车发站序）天然不冲突。
--    3. seat_inventory 是并发锁用的「座位×日期」锚点行，
--       保证 SELECT ... FOR UPDATE 永远有行可锁（InnoDB 行锁只能锁已存在的行）。
-- =====================================================================

DROP DATABASE IF EXISTS hsr_ticket;
CREATE DATABASE hsr_ticket DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE hsr_ticket;

-- ---------------------------------------------------------------------
-- 1. 用户
-- ---------------------------------------------------------------------
CREATE TABLE sys_user (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    username      VARCHAR(50)  NOT NULL COMMENT '登录名',
    password_hash VARCHAR(100) NOT NULL COMMENT 'BCrypt 加盐哈希，绝不存明文',
    salt          VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '随机盐（BCrypt 内嵌，此处留档便于讲解）',
    role          VARCHAR(20)  NOT NULL DEFAULT 'PASSENGER' COMMENT 'PASSENGER 普通乘客 / ADMIN 管理员',
    real_name     VARCHAR(50)  DEFAULT NULL COMMENT '真实姓名',
    id_card       VARCHAR(32)  DEFAULT NULL COMMENT '身份证号（展示时脱敏）',
    phone         VARCHAR(20)  DEFAULT NULL COMMENT '手机号',
    status        TINYINT      NOT NULL DEFAULT 1 COMMENT '1 正常 0 禁用',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username),
    KEY idx_id_card (id_card)
) ENGINE = InnoDB COMMENT '用户表';

-- ---------------------------------------------------------------------
-- 2. 常用乘车人
-- ---------------------------------------------------------------------
CREATE TABLE passenger (
    id             BIGINT      NOT NULL AUTO_INCREMENT,
    user_id        BIGINT      NOT NULL COMMENT '所属用户',
    name           VARCHAR(50) NOT NULL COMMENT '乘车人姓名',
    id_card        VARCHAR(32) NOT NULL COMMENT '证件号',
    phone          VARCHAR(20) DEFAULT NULL,
    passenger_type VARCHAR(20) NOT NULL DEFAULT 'ADULT' COMMENT 'ADULT 成人 / CHILD 儿童 / STUDENT 学生',
    seat_pref      VARCHAR(50) DEFAULT NULL COMMENT '座位偏好：WINDOW,AISLE,SILENT 逗号分隔',
    created_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_idcard (user_id, id_card),
    KEY idx_user (user_id),
    CONSTRAINT fk_passenger_user FOREIGN KEY (user_id) REFERENCES sys_user (id) ON DELETE CASCADE
) ENGINE = InnoDB COMMENT '常用乘车人';

-- ---------------------------------------------------------------------
-- 3. 车站
-- ---------------------------------------------------------------------
CREATE TABLE station (
    id     BIGINT      NOT NULL AUTO_INCREMENT,
    code   VARCHAR(20) NOT NULL COMMENT '电报码，如 BJP',
    name   VARCHAR(50) NOT NULL COMMENT '车站名，如 北京南',
    city   VARCHAR(50) NOT NULL COMMENT '所属城市',
    pinyin VARCHAR(50) DEFAULT NULL COMMENT '拼音，便于搜索',
    PRIMARY KEY (id),
    UNIQUE KEY uk_station_name (name),
    UNIQUE KEY uk_station_code (code),
    KEY idx_city (city)
) ENGINE = InnoDB COMMENT '车站';

-- ---------------------------------------------------------------------
-- 4. 车次
-- ---------------------------------------------------------------------
CREATE TABLE train (
    id               BIGINT      NOT NULL AUTO_INCREMENT,
    train_no         VARCHAR(20) NOT NULL COMMENT '车次号，如 G1',
    train_type       VARCHAR(10) NOT NULL DEFAULT 'G' COMMENT 'G 高铁 / D 动车 / C 城际',
    start_station_id BIGINT      NOT NULL COMMENT '始发站',
    end_station_id   BIGINT      NOT NULL COMMENT '终到站',
    status           TINYINT     NOT NULL DEFAULT 1 COMMENT '1 在售 0 停运',
    PRIMARY KEY (id),
    UNIQUE KEY uk_train_no (train_no),
    KEY idx_start_station (start_station_id),
    CONSTRAINT fk_train_start FOREIGN KEY (start_station_id) REFERENCES station (id),
    CONSTRAINT fk_train_end FOREIGN KEY (end_station_id) REFERENCES station (id)
) ENGINE = InnoDB COMMENT '车次';

-- ---------------------------------------------------------------------
-- 5. 车次途经站（站序是区间复用的基础）
-- ---------------------------------------------------------------------
CREATE TABLE train_stop (
    id          BIGINT   NOT NULL AUTO_INCREMENT,
    train_id    BIGINT   NOT NULL,
    seq         INT      NOT NULL COMMENT '站序，从 0 开始，必须连续',
    station_id  BIGINT   NOT NULL,
    arrive_time TIME     DEFAULT NULL COMMENT '到达时刻，始发站为 NULL',
    depart_time TIME     DEFAULT NULL COMMENT '发车时刻，终到站为 NULL',
    distance_km INT      NOT NULL DEFAULT 0 COMMENT '距始发站累计里程',
    day_offset  INT      NOT NULL DEFAULT 0 COMMENT '跨天偏移，0 表示当天',
    PRIMARY KEY (id),
    UNIQUE KEY uk_train_seq (train_id, seq),
    KEY idx_station (station_id),
    CONSTRAINT fk_stop_train FOREIGN KEY (train_id) REFERENCES train (id) ON DELETE CASCADE,
    CONSTRAINT fk_stop_station FOREIGN KEY (station_id) REFERENCES station (id)
) ENGINE = InnoDB COMMENT '车次途经站';

-- ---------------------------------------------------------------------
-- 6. 席别
-- ---------------------------------------------------------------------
CREATE TABLE seat_type (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    code         VARCHAR(20)  NOT NULL COMMENT 'SECOND / FIRST / BUSINESS',
    name         VARCHAR(20)  NOT NULL COMMENT '二等座 / 一等座 / 商务座',
    price_factor DECIMAL(4,2) NOT NULL DEFAULT 1.00 COMMENT '票价系数',
    sort_no      INT          NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_seat_type_code (code)
) ENGINE = InnoDB COMMENT '席别';

-- ---------------------------------------------------------------------
-- 7. 车厢
-- ---------------------------------------------------------------------
CREATE TABLE carriage (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    train_id     BIGINT      NOT NULL,
    carriage_no  INT         NOT NULL COMMENT '车厢号',
    seat_type_id BIGINT      NOT NULL,
    row_count    INT         NOT NULL DEFAULT 18 COMMENT '排数',
    col_count    INT         NOT NULL DEFAULT 5 COMMENT '每排列数（A-E）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_train_carriage (train_id, carriage_no),
    CONSTRAINT fk_carriage_train FOREIGN KEY (train_id) REFERENCES train (id) ON DELETE CASCADE,
    CONSTRAINT fk_carriage_type FOREIGN KEY (seat_type_id) REFERENCES seat_type (id)
) ENGINE = InnoDB COMMENT '车厢';

-- ---------------------------------------------------------------------
-- 8. 物理座位（座位是"资产"，不绑定任何日期与区间）
-- ---------------------------------------------------------------------
CREATE TABLE seat (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    train_id     BIGINT      NOT NULL,
    carriage_no  INT         NOT NULL COMMENT '冗余车厢号，便于查询',
    seat_no      VARCHAR(10) NOT NULL COMMENT '座位号，如 05A',
    seat_type_id BIGINT      NOT NULL,
    position     VARCHAR(10) NOT NULL DEFAULT 'AISLE' COMMENT 'WINDOW 靠窗 / AISLE 靠过道',
    version      INT         NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    PRIMARY KEY (id),
    UNIQUE KEY uk_train_seat (train_id, carriage_no, seat_no),
    KEY idx_train_type (train_id, seat_type_id),
    CONSTRAINT fk_seat_train FOREIGN KEY (train_id) REFERENCES train (id) ON DELETE CASCADE,
    CONSTRAINT fk_seat_type FOREIGN KEY (seat_type_id) REFERENCES seat_type (id)
) ENGINE = InnoDB COMMENT '物理座位';

-- ---------------------------------------------------------------------
-- 9. 【核心】座位区间占用记录
--    同一座位同一天可以有多条，只要 [start_seq, end_seq) 互不重叠
-- ---------------------------------------------------------------------
CREATE TABLE seat_segment (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    seat_id      BIGINT      NOT NULL,
    train_id     BIGINT      NOT NULL,
    travel_date  DATE        NOT NULL COMMENT '乘车日期',
    start_seq    INT         NOT NULL COMMENT '上车站序（含）',
    end_seq      INT         NOT NULL COMMENT '下车站序（不含）',
    order_id     BIGINT      DEFAULT NULL,
    ticket_id    BIGINT      DEFAULT NULL,
    passenger_id BIGINT      DEFAULT NULL,
    status       VARCHAR(20) NOT NULL DEFAULT 'VALID' COMMENT 'VALID 有效 / REFUNDED 已退 / CHANGED 已改签',
    created_at   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_query (train_id, travel_date, seat_id, status),
    KEY idx_seat_date (seat_id, travel_date, status, start_seq, end_seq),
    KEY idx_order (order_id),
    CONSTRAINT fk_seg_seat FOREIGN KEY (seat_id) REFERENCES seat (id) ON DELETE CASCADE
) ENGINE = InnoDB COMMENT '座位区间占用（区间复用核心表）';

-- ---------------------------------------------------------------------
-- 10. 【核心】座位库存锚点行（并发锁的落点）
--     seat × travel_date 唯一。下单前先 INSERT IGNORE 保证行存在，
--     再 SELECT ... FOR UPDATE 锁定，从而把"同一座位同一天"的
--     所有下单串行化 —— 从根上避免两个事务同时插入重叠区间。
-- ---------------------------------------------------------------------
CREATE TABLE seat_inventory (
    id          BIGINT   NOT NULL AUTO_INCREMENT,
    seat_id     BIGINT   NOT NULL,
    travel_date DATE     NOT NULL,
    version     INT      NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    sold_count  INT      NOT NULL DEFAULT 0 COMMENT '已成交区间数（冗余统计）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_seat_date (seat_id, travel_date),
    CONSTRAINT fk_inv_seat FOREIGN KEY (seat_id) REFERENCES seat (id) ON DELETE CASCADE
) ENGINE = InnoDB COMMENT '座位×日期 库存锚点（用于行锁）';

-- ---------------------------------------------------------------------
-- 11. 订单
-- ---------------------------------------------------------------------
CREATE TABLE ticket_order (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    order_no        VARCHAR(32)   NOT NULL COMMENT '对外订单号',
    user_id         BIGINT        NOT NULL,
    train_id        BIGINT        NOT NULL,
    travel_date     DATE          NOT NULL,
    from_station_id BIGINT        NOT NULL,
    to_station_id   BIGINT        NOT NULL,
    from_seq        INT           NOT NULL,
    to_seq          INT           NOT NULL,
    seat_type_id    BIGINT        NOT NULL,
    passenger_count INT           NOT NULL DEFAULT 1,
    base_amount     DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '票面原价（含里程计价）',
    discount_amount DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '动态定价优惠金额',
    total_amount    DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '应付总额',
    status          VARCHAR(20)   NOT NULL DEFAULT 'PENDING_PAY'
                    COMMENT 'PENDING_PAY 待支付 / PAID 已支付 / CANCELLED 已取消 / REFUNDED 已退票 / COMPLETED 已乘车',
    order_type      VARCHAR(20)   NOT NULL DEFAULT 'NORMAL' COMMENT 'NORMAL 普通 / CHANGED 改签生成 / WAITLIST 候补兑现',
    origin_order_id BIGINT        DEFAULT NULL COMMENT '改签来源订单',
    expire_at       DATETIME      DEFAULT NULL COMMENT '待支付超时时间',
    paid_at         DATETIME      DEFAULT NULL,
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_no (order_no),
    KEY idx_user_created (user_id, created_at),
    KEY idx_status_expire (status, expire_at),
    KEY idx_train_date (train_id, travel_date),
    CONSTRAINT fk_order_user FOREIGN KEY (user_id) REFERENCES sys_user (id)
) ENGINE = InnoDB COMMENT '订单';

-- ---------------------------------------------------------------------
-- 12. 订单明细（一个乘车人一条）
-- ---------------------------------------------------------------------
CREATE TABLE order_item (
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    order_id       BIGINT        NOT NULL,
    passenger_id   BIGINT        DEFAULT NULL,
    passenger_name VARCHAR(50)   NOT NULL,
    id_card        VARCHAR(32)   NOT NULL,
    seat_id        BIGINT        DEFAULT NULL,
    carriage_no    INT           DEFAULT NULL,
    seat_no        VARCHAR(10)   DEFAULT NULL,
    seat_type_id   BIGINT        NOT NULL,
    from_seq       INT           NOT NULL,
    to_seq         INT           NOT NULL,
    price          DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    PRIMARY KEY (id),
    KEY idx_order (order_id),
    CONSTRAINT fk_item_order FOREIGN KEY (order_id) REFERENCES ticket_order (id) ON DELETE CASCADE
) ENGINE = InnoDB COMMENT '订单明细';

-- ---------------------------------------------------------------------
-- 13. 车票（含电子客票签名）
-- ---------------------------------------------------------------------
CREATE TABLE ticket (
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    ticket_no      VARCHAR(40)   NOT NULL COMMENT '票号',
    order_id       BIGINT        NOT NULL,
    order_item_id  BIGINT        NOT NULL,
    user_id        BIGINT        NOT NULL,
    train_id       BIGINT        NOT NULL,
    travel_date    DATE          NOT NULL,
    seat_id        BIGINT        NOT NULL,
    start_seq      INT           NOT NULL,
    end_seq        INT           NOT NULL,
    passenger_name VARCHAR(50)   NOT NULL,
    id_card        VARCHAR(32)   NOT NULL,
    amount         DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    status         VARCHAR(20)   NOT NULL DEFAULT 'VALID' COMMENT 'VALID 有效 / USED 已检票 / REFUNDED 已退 / CHANGED 已改签',
    qr_sign        VARCHAR(128)  DEFAULT NULL COMMENT '电子客票 HMAC 签名',
    checked_at     DATETIME      DEFAULT NULL COMMENT '检票时间',
    created_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_ticket_no (ticket_no),
    KEY idx_order (order_id),
    KEY idx_user (user_id, created_at),
    CONSTRAINT fk_ticket_order FOREIGN KEY (order_id) REFERENCES ticket_order (id) ON DELETE CASCADE
) ENGINE = InnoDB COMMENT '车票';

-- ---------------------------------------------------------------------
-- 14. 支付流水
-- ---------------------------------------------------------------------
CREATE TABLE payment (
    id         BIGINT        NOT NULL AUTO_INCREMENT,
    order_id   BIGINT        NOT NULL,
    pay_no     VARCHAR(40)   NOT NULL,
    amount     DECIMAL(10,2) NOT NULL,
    method     VARCHAR(20)   NOT NULL DEFAULT 'MOCK' COMMENT 'ALIPAY / WECHAT / MOCK',
    status     VARCHAR(20)   NOT NULL DEFAULT 'SUCCESS',
    paid_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_pay_no (pay_no),
    KEY idx_order (order_id),
    CONSTRAINT fk_pay_order FOREIGN KEY (order_id) REFERENCES ticket_order (id) ON DELETE CASCADE
) ENGINE = InnoDB COMMENT '支付流水';

-- ---------------------------------------------------------------------
-- 15. 退票记录
-- ---------------------------------------------------------------------
CREATE TABLE refund_record (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    order_id      BIGINT        NOT NULL,
    user_id       BIGINT        NOT NULL,
    amount        DECIMAL(10,2) NOT NULL COMMENT '票面金额',
    fee           DECIMAL(10,2) NOT NULL COMMENT '手续费',
    refund_amount DECIMAL(10,2) NOT NULL COMMENT '实际退款',
    fee_rate      DECIMAL(4,2)  NOT NULL COMMENT '手续费率，如 0.05',
    hours_before  INT           NOT NULL COMMENT '退票时距发车小时数',
    ticket_count  INT           NOT NULL DEFAULT 1,
    created_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_order (order_id),
    CONSTRAINT fk_refund_order FOREIGN KEY (order_id) REFERENCES ticket_order (id) ON DELETE CASCADE
) ENGINE = InnoDB COMMENT '退票记录';

-- ---------------------------------------------------------------------
-- 16. 候补购票
-- ---------------------------------------------------------------------
CREATE TABLE waitlist (
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    user_id        BIGINT        NOT NULL,
    train_id       BIGINT        NOT NULL,
    travel_date    DATE          NOT NULL,
    from_seq       INT           NOT NULL,
    to_seq         INT           NOT NULL,
    from_station_id BIGINT       NOT NULL,
    to_station_id  BIGINT        NOT NULL,
    seat_type_id   BIGINT        NOT NULL,
    passenger_id   BIGINT        DEFAULT NULL,
    passenger_name VARCHAR(50)   NOT NULL,
    id_card        VARCHAR(32)   NOT NULL,
    queue_no       BIGINT        NOT NULL COMMENT '排队号，越小越优先',
    status         VARCHAR(20)   NOT NULL DEFAULT 'WAITING'
                   COMMENT 'WAITING 候补中 / MATCHED 已兑现 / CANCELLED 已取消 / EXPIRED 已过期',
    expire_at      DATETIME      NOT NULL COMMENT '候补截止时间',
    matched_order_id BIGINT      DEFAULT NULL,
    created_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_match (train_id, travel_date, seat_type_id, status, queue_no),
    KEY idx_user (user_id, status),
    CONSTRAINT fk_wait_user FOREIGN KEY (user_id) REFERENCES sys_user (id)
) ENGINE = InnoDB COMMENT '候补购票队列';

-- ---------------------------------------------------------------------
-- 17. 动态定价规则
-- ---------------------------------------------------------------------
CREATE TABLE pricing_rule (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    rule_name   VARCHAR(50)  NOT NULL,
    days_min    INT          NOT NULL COMMENT '距发车天数下限（含）',
    days_max    INT          NOT NULL COMMENT '距发车天数上限（含）',
    hour_min    INT          DEFAULT NULL COMMENT '发车小时下限（含），NULL 表示不限',
    hour_max    INT          DEFAULT NULL COMMENT '发车小时上限（含），NULL 表示不限',
    discount    DECIMAL(4,3) NOT NULL DEFAULT 1.000 COMMENT '价格系数：0.9 折扣 / 1.1 涨价',
    priority    INT          NOT NULL DEFAULT 0 COMMENT '数值大者优先',
    enabled     TINYINT      NOT NULL DEFAULT 1,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_enabled (enabled, priority)
) ENGINE = InnoDB COMMENT '动态定价规则';

-- ---------------------------------------------------------------------
-- 18. 操作日志
-- ---------------------------------------------------------------------
CREATE TABLE operation_log (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    user_id    BIGINT       DEFAULT NULL,
    username   VARCHAR(50)  DEFAULT NULL,
    action     VARCHAR(50)  NOT NULL COMMENT 'LOGIN / ORDER_CREATE / PAY / REFUND / CHECKIN ...',
    target     VARCHAR(100) DEFAULT NULL,
    detail     VARCHAR(500) DEFAULT NULL,
    ip         VARCHAR(50)  DEFAULT NULL,
    success    TINYINT      NOT NULL DEFAULT 1,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_user_time (user_id, created_at),
    KEY idx_action (action, created_at)
) ENGINE = InnoDB COMMENT '操作日志';