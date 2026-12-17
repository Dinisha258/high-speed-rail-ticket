# -*- coding: utf-8 -*-
"""
高铁购票系统 - 种子数据生成器
运行：python gen_seed.py
输出：02_seed.sql（车站 / 车次 / 途经站 / 车厢 / 座位 / 席别 / 定价规则 / 账号）

设计说明：
  * 20 个车次覆盖京沪、京广、沪昆、京哈、沿海、西成等主要高铁干线；
  * 每个车次 8 节车厢（二等座 5 节、一等座 2 节、商务座 1 节），共 569 个物理座位；
  * 站序 seq 从 0 开始，是所有「区间」运算的基础 [start_seq, end_seq)。
"""
import bcrypt
import io
import os

BASE_DIR = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(BASE_DIR, "02_seed.sql")

# ---------------------------------------------------------------- 车站
# (中文名, 城市, 拼音)
STATIONS = [
    ("北京南", "北京", "beijingnan"), ("北京西", "北京", "beijingxi"), ("北京朝阳", "北京", "beijingchaoyang"),
    ("天津南", "天津", "tianjinnan"), ("天津西", "天津", "tianjinxi"),
    ("石家庄", "石家庄", "shijiazhuang"),
    ("郑州东", "郑州", "zhengzhoudong"),
    ("武汉", "武汉", "wuhan"),
    ("长沙南", "长沙", "changshanan"),
    ("广州南", "广州", "guangzhounan"),
    ("深圳北", "深圳", "shenzhenbei"),
    ("济南西", "济南", "jinanxi"),
    ("南京南", "南京", "nanjingnan"),
    ("上海虹桥", "上海", "shanghaihongqiao"),
    ("上海", "上海", "shanghai"),
    ("杭州东", "杭州", "hangzhoudong"),
    ("宁波", "宁波", "ningbo"),
    ("温州南", "温州", "wenzhounan"),
    ("福州", "福州", "fuzhou"),
    ("厦门北", "厦门", "xiamenbei"),
    ("南昌西", "南昌", "nanchangxi"),
    ("合肥南", "合肥", "hefeinan"),
    ("徐州东", "徐州", "xuzhoudong"),
    ("贵阳北", "贵阳", "guiyangbei"),
    ("昆明南", "昆明", "kunmingnan"),
    ("成都东", "成都", "chengdudong"),
    ("重庆北", "重庆", "chongqingbei"),
    ("西安北", "西安", "xianbei"),
    ("兰州西", "兰州", "lanzhouxi"),
    ("沈阳北", "沈阳", "shenyangbei"),
    ("长春西", "长春", "changchunxi"),
    ("哈尔滨西", "哈尔滨", "haerbinxi"),
    ("太原南", "太原", "taiyuannan"),
    ("青岛北", "青岛", "qingdaobei"),
    ("烟台", "烟台", "yantai"),
    ("南宁东", "南宁", "nanningdong"),
    ("桂林北", "桂林", "guilinbei"),
    ("珠海", "珠海", "zhuhai"),
    ("呼和浩特东", "呼和浩特", "huhehaotedong"),
    ("银川", "银川", "yinchuan"),
]
STATION_ID = {s[0]: i + 1 for i, s in enumerate(STATIONS)}

# ---------------------------------------------------------------- 车次
# (车次号, 类型, 始发发车时刻, [(站名, 距始发里程km), ...])
TRAINS = [
    ("G1",    "G", "07:00", [("北京南", 0), ("天津南", 120), ("济南西", 406), ("南京南", 1023), ("上海虹桥", 1318)]),
    ("G3",    "G", "08:00", [("北京南", 0), ("济南西", 406), ("南京南", 1023), ("上海虹桥", 1318)]),
    ("G7",    "G", "09:00", [("北京南", 0), ("徐州东", 692), ("南京南", 1023), ("上海虹桥", 1318)]),
    ("G13",   "G", "10:00", [("北京南", 0), ("天津南", 120), ("徐州东", 692), ("南京南", 1023), ("上海虹桥", 1318)]),
    ("G79",   "G", "08:00", [("北京西", 0), ("石家庄", 281), ("郑州东", 693), ("武汉", 1229), ("长沙南", 1487), ("广州南", 2298)]),
    ("G81",   "G", "09:10", [("北京西", 0), ("郑州东", 693), ("武汉", 1229), ("长沙南", 1487), ("广州南", 2298)]),
    ("G87",   "G", "10:20", [("北京西", 0), ("石家庄", 281), ("郑州东", 693), ("长沙南", 1487), ("广州南", 2298)]),
    ("G101",  "G", "07:00", [("上海虹桥", 0), ("杭州东", 159), ("南昌西", 820), ("长沙南", 1083), ("贵阳北", 1890), ("昆明南", 2252)]),
    ("G1373", "G", "08:30", [("上海虹桥", 0), ("南昌西", 820), ("贵阳北", 1890), ("昆明南", 2252)]),
    ("G201",  "G", "07:30", [("北京朝阳", 0), ("沈阳北", 708), ("长春西", 1044), ("哈尔滨西", 1288)]),
    ("G203",  "G", "09:00", [("北京朝阳", 0), ("沈阳北", 708), ("哈尔滨西", 1288)]),
    ("G301",  "G", "08:00", [("北京南", 0), ("天津南", 120), ("济南西", 406), ("青岛北", 768)]),
    ("G303",  "G", "13:00", [("北京南", 0), ("济南西", 406), ("青岛北", 768), ("烟台", 974)]),
    ("G401",  "G", "06:40", [("上海虹桥", 0), ("杭州东", 159), ("宁波", 294), ("温州南", 605), ("福州", 886), ("厦门北", 1087), ("深圳北", 1550)]),
    ("G403",  "G", "09:20", [("上海虹桥", 0), ("宁波", 294), ("温州南", 605), ("福州", 886), ("厦门北", 1087)]),
    ("G501",  "G", "10:00", [("广州南", 0), ("桂林北", 417), ("南宁东", 693)]),
    ("G503",  "G", "11:00", [("深圳北", 0), ("广州南", 102), ("桂林北", 519), ("南宁东", 795)]),
    ("G601",  "G", "21:30", [("成都东", 0), ("西安北", 658)]),          # 晚间冷门时段
    ("G603",  "G", "22:10", [("重庆北", 0), ("成都东", 308), ("西安北", 966)]),  # 晚间冷门时段
    ("G701",  "G", "06:20", [("西安北", 0), ("兰州西", 568)]),
]

# ---------------------------------------------------------------- 席别
SEAT_TYPES = [
    (1, "SECOND", "二等座", 1.00, 1),
    (2, "FIRST", "一等座", 1.60, 2),
    (3, "BUSINESS", "商务座", 3.00, 3),
]

# 车厢模板：(车厢号, 席别 id, 排数, 列)
CARRIAGES = [
    (1, 1, 18), (2, 1, 18), (3, 1, 18), (4, 1, 18), (5, 1, 18),   # 二等座 5 节
    (6, 2, 13), (7, 2, 13),                                        # 一等座 2 节
    (8, 3, 5),                                                     # 商务座 1 节
]
COLS = {1: ["A", "B", "C", "D", "F"], 2: ["A", "C", "D", "F"], 3: ["A", "C", "F"]}
POSITION = {"A": "WINDOW", "F": "WINDOW", "B": "MIDDLE", "C": "AISLE", "D": "AISLE"}

SPEED_KMH = 250.0   # 平均旅行速度
DWELL_MIN = 3       # 中间站停靠分钟


def esc(s: str) -> str:
    return s.replace("\\", "\\\\").replace("'", "''")


def add_minutes(hhmm: str, minutes: int) -> str:
    h, m = int(hhmm[:2]), int(hhmm[3:])
    total = h * 60 + m + minutes
    total %= 24 * 60
    return f"{total // 60:02d}:{total % 60:02d}"


def build_stops(train):
    """根据站间里程推算到发时刻。"""
    _, _, depart0, stops = train
    out = []
    cur_depart = depart0
    out.append((stops[0][0], None, depart0, stops[0][1]))
    for i in range(1, len(stops)):
        name, km = stops[i]
        prev_km = stops[i - 1][1]
        travel = int(round((km - prev_km) / SPEED_KMH * 60))
        arrive = add_minutes(cur_depart, travel)
        if i == len(stops) - 1:
            out.append((name, arrive, None, km))
        else:
            depart = add_minutes(arrive, DWELL_MIN)
            out.append((name, arrive, depart, km))
            cur_depart = depart
    return out


def main():
    lines = []
    w = lines.append

    w("-- =====================================================================")
    w("--  高铁购票系统 · 种子数据（由 gen_seed.py 自动生成，请勿手工编辑）")
    w("--  车次：%d 个；车站：%d 个" % (len(TRAINS), len(STATIONS)))
    w("-- =====================================================================")
    w("USE hsr_ticket;")
    w("SET NAMES utf8mb4;")
    w("SET FOREIGN_KEY_CHECKS = 0;")
    w("BEGIN;")
    w("")

    # ---------- 车站
    w("-- 车站")
    w("INSERT INTO station (id, code, name, city, pinyin) VALUES")
    rows = []
    for i, (name, city, py) in enumerate(STATIONS, start=1):
        rows.append("(%d,'%s','%s','%s','%s')" % (i, py.upper()[:20], esc(name), esc(city), py))
    w(",\n".join(rows) + ";")
    w("")

    # ---------- 席别
    w("-- 席别")
    w("INSERT INTO seat_type (id, code, name, price_factor, sort_no) VALUES")
    w(",\n".join("(%d,'%s','%s',%.2f,%d)" % st for st in SEAT_TYPES) + ";")
    w("")

    # ---------- 车次 + 途经站 + 车厢 + 座位
    seat_id = 0
    w("-- 车次")
    train_rows = []
    stop_rows = []
    carriage_rows = []
    seat_rows = []
    for ti, tr in enumerate(TRAINS, start=1):
        no, typ, _, stops = tr
        start_id = STATION_ID[stops[0][0]]
        end_id = STATION_ID[stops[-1][0]]
        train_rows.append("(%d,'%s','%s',%d,%d,1)" % (ti, no, typ, start_id, end_id))

        for seq, (name, arr, dep, km) in enumerate(build_stops(tr)):
            a = "NULL" if arr is None else "'%s'" % arr
            d = "NULL" if dep is None else "'%s'" % dep
            stop_rows.append("(%d,%d,%d,%s,%s,%d,0)" % (ti, seq, STATION_ID[name], a, d, km))

        for cno, stype, rows_n in CARRIAGES:
            carriage_rows.append("(%d,%d,%d,%d,%d)" % (ti, cno, stype, rows_n, len(COLS[stype])))
            for r in range(1, rows_n + 1):
                for col in COLS[stype]:
                    seat_id += 1
                    seat_no = "%02d%s" % (r, col)
                    seat_rows.append("(%d,%d,%d,'%s',%d,'%s',0)"
                                     % (seat_id, ti, cno, seat_no, stype, POSITION[col]))

    w("INSERT INTO train (id, train_no, train_type, start_station_id, end_station_id, status) VALUES")
    w(",\n".join(train_rows) + ";")
    w("")
    w("-- 车次途经站（站序 seq 是区间运算的基础）")
    w("INSERT INTO train_stop (train_id, seq, station_id, arrive_time, depart_time, distance_km, day_offset) VALUES")
    w(",\n".join(stop_rows) + ";")
    w("")
    w("-- 车厢")
    w("INSERT INTO carriage (train_id, carriage_no, seat_type_id, row_count, col_count) VALUES")
    w(",\n".join(carriage_rows) + ";")
    w("")
    w("-- 物理座位（%d 个）" % seat_id)
    for i in range(0, len(seat_rows), 500):
        chunk = seat_rows[i:i + 500]
        w("INSERT INTO seat (id, train_id, carriage_no, seat_no, seat_type_id, position, version) VALUES")
        w(",\n".join(chunk) + ";")
    w("")

    # ---------- 账号
    def hash_pwd(pwd: str):
        h = bcrypt.hashpw(pwd.encode(), bcrypt.gensalt(rounds=10, prefix=b"2a")).decode()
        salt = h.split("$")[3]
        return h, salt

    admin_hash, admin_salt = hash_pwd("admin123")
    user_hash, user_salt = hash_pwd("123456")

    w("-- 账号：管理员 admin/admin123，乘客 zhangsan/123456、lisi/123456")
    w("INSERT INTO sys_user (id, username, password_hash, salt, role, real_name, id_card, phone, status) VALUES")
    w("(1,'admin','%s','%s','ADMIN','系统管理员','110101199001011234','13800000001',1)," % (admin_hash, admin_salt))
    w("(2,'zhangsan','%s','%s','PASSENGER','张三','330101199203041234','13800000002',1)," % (user_hash, user_salt))
    w("(3,'lisi','%s','%s','PASSENGER','李四','330101199505061234','13800000003',1);" % (user_hash, user_salt))
    w("")

    w("-- 常用乘车人")
    w("INSERT INTO passenger (id, user_id, name, id_card, phone, passenger_type, seat_pref) VALUES")
    w("(1,2,'张三','330101199203041234','13800000002','ADULT','WINDOW'),")
    w("(2,2,'张小明','330101201905061234','13800000002','CHILD','WINDOW'),")
    w("(3,3,'李四','330101199505061234','13800000003','ADULT','AISLE'),")
    w("(4,3,'王五','330101199808081234','13800000004','ADULT',NULL);")
    w("")

    # ---------- 动态定价规则
    w("-- 动态定价规则（days_* 为距发车天数；hour_* 为发车时段，二者各自择优后相乘）")
    w("INSERT INTO pricing_rule (rule_name, days_min, days_max, hour_min, hour_max, discount, priority, enabled) VALUES")
    w("('早鸟特惠（16 天以上）',16,365,NULL,NULL,0.900,10,1),")
    w("('提前购票（8-15 天）',8,15,NULL,NULL,0.950,10,1),")
    w("('标准票价（3-7 天）',3,7,NULL,NULL,1.000,10,1),")
    w("('临近发车（0-2 天）',0,2,NULL,NULL,1.100,10,1),")
    w("('凌晨冷门时段',0,365,0,6,0.930,5,1),")
    w("('深夜冷门时段',0,365,21,23,0.950,5,1);")
    w("")

    w("SET FOREIGN_KEY_CHECKS = 1;")
    w("COMMIT;")

    with io.open(OUT, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lines) + "\n")

    print("generated: %s" % OUT)
    print("stations=%d trains=%d stops=%d carriages=%d seats=%d"
          % (len(STATIONS), len(TRAINS), len(stop_rows), len(carriage_rows), len(seat_rows)))


if __name__ == "__main__":
    main()