# -*- coding: utf-8 -*-
"""
高铁购票系统 · 甘特图演示数据生成器

目标：让管理端「座位占用甘特图」（/#/admin/gantt）呈现出最有说服力的形态 ——
同一个座位在不同区间被不同乘客占用、多个座位首尾相接、部分座位留空。

车次：G1（京沪高铁），站序 0 北京南 / 1 天津南 / 2 济南西 / 3 南京南 / 4 上海虹桥
日期：默认「今天 + 3 天」（正好是甘特图页面的默认日期）

用法：
    python seed_gantt_demo.py
    python seed_gantt_demo.py --date 2026-12-13 --train-id 1
    python seed_gantt_demo.py --dry-run        # 只打印计划，不真正下单

脚本是幂等的：已经存在的 (座位, 区间) 会自动跳过。
"""
import argparse
import itertools
import sys
import time
from datetime import date, timedelta

import requests

BASE = "http://127.0.0.1:8080"
TIMEOUT = 60

# ---------------------------------------------------------------- 占用计划
# 每一项：(车厢号, 座位号, 席别id, [(上车站序, 下车站序), ...], 乘客姓)
# 席别：1 二等座（1-5 车）；2 一等座（6-7 车）；3 商务座（8 车）
PLAN = [
    # ---- 二等座：主战场，尽量覆盖各种形态 ----
    (1, "01A", 1, [(0, 4)], "王"),                 # 全程独占，一条长块
    (1, "01B", 1, [(0, 2), (2, 4)], "李"),         # 对半拆分：2 人
    (1, "01C", 1, [(0, 1), (1, 2), (2, 3), (3, 4)], "张"),  # ⭐ 四段全复用：4 人同座
    (1, "01D", 1, [(1, 3)], "刘"),                 # 中间一段
    (1, "01F", 1, [(0, 1), (1, 3)], "陈"),         # 短段 + 长段
    (1, "02A", 1, [(0, 3), (3, 4)], "杨"),         # 长段 + 尾巴
    (1, "02B", 1, [(0, 2), (3, 4)], "黄"),         # 中间留空（最直观的"空隙"）
    (1, "02C", 1, [(2, 3)], "赵"),                 # 只有一小段
    (1, "02D", 1, [(0, 1), (3, 4)], "周"),         # 两个不相邻短段
    (1, "03A", 1, [(1, 2), (2, 4)], "吴"),         # 小段 + 长段
    (1, "03B", 1, [(0, 2)], "徐"),                 # 只有前半程
    (1, "03C", 1, [(2, 4)], "孙"),                 # 只有后半程
    (2, "01A", 1, [(0, 1), (1, 4)], "马"),         # 首尾相接的两段
    (2, "01B", 1, [(0, 3)], "朱"),                 # 长中段

    # ---- 一等座 ----
    (6, "01A", 2, [(0, 4)], "胡"),
    (6, "01C", 2, [(0, 2), (2, 4)], "郭"),
    (6, "01D", 2, [(1, 3)], "林"),
    (7, "01A", 2, [(0, 1), (1, 4)], "何"),

    # ---- 商务座 ----
    (8, "01A", 3, [(0, 4)], "高"),
    (8, "01C", 3, [(0, 2), (2, 4)], "罗"),
    (8, "01F", 3, [(1, 3)], "梁"),
]

NAME_POOL = ["王", "李", "张", "刘", "陈", "杨", "黄", "赵", "周", "吴", "徐", "孙",
             "马", "朱", "胡", "郭", "林", "何", "高", "罗", "梁", "宋", "郑", "谢"]
GIVEN = ["伟", "芳", "娜", "敏", "静", "强", "磊", "洋", "艳", "杰", "军", "勇",
         "婷", "鑫", "雪", "鹏", "宇", "浩", "晨", "琳"]

_uid = itertools.count()


def api(path, method="GET", body=None, token=None, params=None):
    headers = {"Content-Type": "application/json; charset=utf-8"}
    if token:
        headers["Authorization"] = "Bearer " + token
    url = BASE + path
    if method == "GET":
        return requests.get(url, headers=headers, params=params, timeout=TIMEOUT)
    return requests.request(method, url, headers=headers,
                            data=json_dumps(body), timeout=TIMEOUT)


def json_dumps(obj):
    import json
    return json.dumps(obj, ensure_ascii=False).encode("utf-8")


def ok(resp):
    try:
        return resp.json().get("code") == 0
    except Exception:
        return False


def msg(resp):
    try:
        return resp.json().get("message", "")
    except Exception:
        return resp.text[:120]


def register(tag):
    name = f"g{tag}{next(_uid):04d}"
    r = api("/api/auth/register", "POST", {
        "username": name, "password": "123456", "realName": "演示用户", "idCard": "", "phone": ""
    })
    if ok(r):
        return r.json()["data"]["token"]
    r = api("/api/auth/login", "POST", {"username": name, "password": "123456"})
    if ok(r):
        return r.json()["data"]["token"]
    raise RuntimeError(f"无法创建用户 {name}: {msg(r)}")


def seat_map(train_id, travel_date, seat_type_id):
    """取该车次该席别全部座位（按全程区间取，拿到 id 与占用状态）。"""
    r = api("/api/public/seat-map", params={
        "trainId": train_id, "date": travel_date,
        "fromSeq": 0, "toSeq": 99, "seatTypeId": seat_type_id
    })
    data = r.json().get("data") or {}
    return [c for v in data.values() for c in v]


def main():
    global BASE
    ap = argparse.ArgumentParser()
    ap.add_argument("--base-url", default=BASE)
    ap.add_argument("--train-id", type=int, default=1)
    ap.add_argument("--date", default=(date.today() + timedelta(days=3)).isoformat())
    ap.add_argument("--dry-run", action="store_true")
    ap.add_argument("--verify-only", action="store_true", help="只查看当前甘特图数据，不写入")
    args = ap.parse_args()

    BASE = args.base_url.rstrip("/")
    train_id = args.train_id
    travel = args.date
    tag = time.strftime("%m%d%H%M")

    if args.verify_only:
        verify(train_id, travel)
        return 0

    print("=" * 66)
    print(" 甘特图演示数据生成")
    print(f" 车次 trainId={train_id}（G1），日期 {travel}")
    print("=" * 66)

    # 1) 取座位 id
    idmap = {}
    for st in (1, 2, 3):
        for c in seat_map(train_id, travel, st):
            idmap[(c["carriageNo"], c["seatNo"], st)] = c["id"]
    print(f"\n[1/3] 拉取座位：{len(idmap)} 个")

    # 2) 生成任务
    tasks = []
    pidx = 0
    for carriage, seat_no, seat_type, spans, surname in PLAN:
        sid = idmap.get((carriage, seat_no, seat_type))
        if sid is None:
            print(f"      ⚠ 找不到座位 {carriage}车{seat_no}（席别 {seat_type}），跳过")
            continue
        for (f, t) in spans:
            pidx += 1
            name = surname + GIVEN[pidx % len(GIVEN)]
            tasks.append({
                "seatId": sid, "seatTypeId": seat_type,
                "fromSeq": f, "toSeq": t,
                "name": name,
                "idCard": "3301011990%08d" % (70000000 + pidx),  # 唯一证件号，绕开实名制限购
            })

    by_type = {}
    for x in tasks:
        by_type[x["seatTypeId"]] = by_type.get(x["seatTypeId"], 0) + 1
    print(f"[2/3] 计划写入 {len(tasks)} 个区间（二等座 {by_type.get(1,0)} / "
          f"一等座 {by_type.get(2,0)} / 商务座 {by_type.get(3,0)}）")

    if args.dry_run:
        print("\n      --dry-run，仅预览：")
        for x in tasks[:10]:
            print(f"        seat={x['seatId']} [{x['fromSeq']},{x['toSeq']}) {x['name']}")
        print("        ...")
        return 0

    # 3) 下单（多用户轮换，规避每用户 10 单/分钟的限流）
    print("[3/3] 开始下单 ……")
    tokens = [register(tag) for _ in range(8)]
    created, skipped, failed = 0, 0, 0
    for i, x in enumerate(tasks):
        token = tokens[i % len(tokens)]
        r = api("/api/orders", "POST", {
            "trainId": train_id, "travelDate": travel,
            "fromSeq": x["fromSeq"], "toSeq": x["toSeq"],
            "seatTypeId": x["seatTypeId"],
            "passengers": [{"name": x["name"], "idCard": x["idCard"], "seatId": x["seatId"]}],
        }, token)
        if ok(r):
            oid = r.json()["data"]["order"]["id"]
            api(f"/api/orders/{oid}/pay", "POST", {"method": "MOCK"}, token)
            created += 1
        else:
            m = msg(r)
            if "已被占用" in m or "重叠" in m or "已无余票" in m or "实名制" in m:
                skipped += 1
            else:
                failed += 1
                print(f"      ✗ [{x['fromSeq']},{x['toSeq']}) {x['name']}：{m}")
        time.sleep(0.05)

    print(f"\n完成：新增 {created}，跳过 {skipped}，失败 {failed}")
    verify(train_id, travel)
    return 0


def verify(train_id, travel):
    """用管理端甘特图接口校验结果，并在控制台画一张 ASCII 预览。"""
    r = api("/api/auth/login", "POST", {"username": "admin", "password": "admin123"})
    if not ok(r):
        print("（管理员登录失败，跳过校验）")
        return
    token = r.json()["data"]["token"]
    g = api("/api/admin/dashboard/gantt", token=token,
            params={"trainId": train_id, "date": travel})
    data = g.json().get("data") or {}
    segs = data.get("segments") or []
    stations = data.get("stations") or []
    print(f"\n甘特图数据：{data.get('trainNo')} {data.get('travelDate')}，"
          f"{len(stations)} 站，{len(segs)} 条占用，{data.get('totalSeats')} 个座位被占")

    if not segs:
        return

    # 按座位归并
    rows = {}
    for s in segs:
        rows.setdefault((s["carriageNo"], s["seatNo"]), []).append(s)

    n = len(stations) - 1
    print("\n  座位        " + "".join(f" {i} " for i in range(n)) + "  段数")
    print("  " + "-" * 46)
    for key in sorted(rows.keys()):
        seg_list = sorted(rows[key], key=lambda x: x["startSeq"])
        cells = ["·"] * n
        for idx, s in enumerate(seg_list, start=1):
            for i in range(s["startSeq"], s["endSeq"]):
                if 0 <= i < n:
                    cells[i] = str(idx) if idx <= 9 else "+"
        label = f"{key[0]}车{key[1]}"
        print(f"  {label:<10} " + "  ".join(cells) + f"   {len(seg_list)}")

    print("\n  站序：" + " / ".join(f"{i}={s}" for i, s in enumerate(stations)))
    print("  · = 空闲   数字 = 第几段占用（同一行出现 1 2 3 4 即为四段复用）")
    multi = [k for k, v in rows.items() if len(v) > 1]
    print(f"\n  共 {len(rows)} 个座位被占，其中 {len(multi)} 个座位发生过区间复用")


if __name__ == "__main__":
    sys.exit(main())