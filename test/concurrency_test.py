# -*- coding: utf-8 -*-
"""
高铁购票系统 · 并发压测脚本

验证三件事：
  1. 【防超卖 · 极限】剩余 1 张票，100 人同时抢 → 只能成功 1 单；
  2. 【防超卖 · 高压】剩余 5 张票，100 人同时抢 → 只能成功 5 单（大量请求通过余票预检，
     真正在行锁上竞争，能压出锁升级/死锁问题）；
  3. 【性能】热门车次查票接口 P95 是否在 500ms 以内。

用法（需先启动后端 http://127.0.0.1:8080）：
    python concurrency_test.py
    python concurrency_test.py --users 100

输出：控制台报告 + concurrency_report.md
"""
import argparse
import itertools
import json
import os
import random
import statistics
import sys
import threading
import time
from concurrent.futures import ThreadPoolExecutor
from datetime import date, timedelta

import requests

BASE = "http://127.0.0.1:8080"
TIMEOUT = 60
TRAIN_ID = 1          # G1 京沪高铁
SEAT_TYPE = 3         # 商务座，仅 15 席，便于制造售罄场景
FROM_SEQ, TO_SEQ = 0, 1   # 北京南 -> 天津南

# 用户名限制 3~20 位，这里用「前缀 + 时间标签 + 自增序号」保证短且唯一
_TAG = "0000"
_SEQ = itertools.count()
_COUNTER_LOCK = threading.Lock()


def next_username(prefix="u"):
    with _COUNTER_LOCK:
        n = next(_SEQ)
    return f"{prefix}{_TAG}{n:05d}"[:20]


def api(path, method="GET", body=None, token=None, params=None):
    url = BASE + path
    headers = {"Content-Type": "application/json; charset=utf-8"}
    if token:
        headers["Authorization"] = "Bearer " + token
    if method == "GET":
        return requests.get(url, headers=headers, params=params, timeout=TIMEOUT)
    return requests.request(method, url, headers=headers,
                            data=json.dumps(body).encode("utf-8"), timeout=TIMEOUT)


def ok(resp):
    try:
        return resp.json().get("code") == 0
    except Exception:
        return False


def msg_of(resp):
    try:
        return resp.json().get("message", "")
    except Exception:
        return resp.text[:120]


def register_user(username, password="123456"):
    r = api("/api/auth/register", "POST", {
        "username": username, "password": password,
        "realName": username, "idCard": "", "phone": ""
    })
    if ok(r):
        return r.json()["data"]["token"]
    r = api("/api/auth/login", "POST", {"username": username, "password": password})
    if ok(r):
        return r.json()["data"]["token"]
    raise RuntimeError(f"无法创建或登录用户 {username}: {msg_of(r)}")


def id_card_for(i):
    return "3301011990%08d" % i


def seat_map(travel_date):
    r = api("/api/public/seat-map", params={
        "trainId": TRAIN_ID, "date": travel_date,
        "fromSeq": FROM_SEQ, "toSeq": TO_SEQ, "seatTypeId": SEAT_TYPE
    })
    data = r.json().get("data", {})
    return [c for v in data.values() for c in v]


def find_fresh_date(leave, max_tries=60):
    """找一个该席别还有足够空位的日期（优先完全空的日期）。"""
    offsets = list(range(11, 91))
    random.shuffle(offsets)
    fallback = None
    for k, off in enumerate(offsets[:max_tries]):
        d = (date.today() + timedelta(days=off)).isoformat()
        cells = seat_map(d)
        free = sum(1 for c in cells if not c["occupied"])
        if free == len(cells) and free > leave:
            return d
        if free > leave and fallback is None:
            fallback = d
    return fallback


def run_scenario(leave, users, run_id, id_base, label, report):
    """把该日期该席别买到只剩 leave 个座位，然后让 users 个用户同时抢。"""
    travel = find_fresh_date(leave)
    if travel is None:
        print(f"\n▶ 场景：{label} —— ✗ 找不到足够空位的日期，跳过")
        return None
    print(f"\n▶ 场景：{label}（剩余 {leave} 张，{users} 人抢，日期 {travel}）")

    cells = seat_map(travel)
    free = [c for c in cells if not c["occupied"]]
    to_sell = len(free) - leave
    if to_sell < 0:
        print(f"  ✗ 空闲座位不足（{len(free)} < {leave}），跳过")
        return None

    # 占座
    token = register_user(next_username("p"))
    sold = 0
    for i in range(to_sell):
        if sold and sold % 8 == 0:
            token = register_user(next_username("p"))
        r = api("/api/orders", "POST", {
            "trainId": TRAIN_ID, "travelDate": travel,
            "fromSeq": FROM_SEQ, "toSeq": TO_SEQ, "seatTypeId": SEAT_TYPE,
            "passengers": [{"name": f"占座{id_base}{i}", "idCard": id_card_for(id_base + i)}]
        }, token)
        if ok(r):
            oid = r.json()["data"]["order"]["id"]
            api(f"/api/orders/{oid}/pay", "POST", {"method": "MOCK"}, token)
            sold += 1
        else:
            token = register_user(next_username("p"))
    print(f"  已预占 {sold} 张，剩 {leave} 张")

    remain = [c for c in seat_map(travel) if not c["occupied"]]
    if len(remain) != leave:
        print(f"  ⚠ 实际剩余 {len(remain)} 张，与预期 {leave} 不一致，按实际继续")
    if not remain:
        print("  ✗ 已售罄，跳过")
        return None

    targets = [c["id"] for c in remain]

    # 并发抢
    tokens = tokens_pool(users, run_id, id_base)
    barrier = threading.Barrier(len(tokens))
    results = []
    lock = threading.Lock()

    def grab(idx):
        payload = {
            "trainId": TRAIN_ID, "travelDate": travel,
            "fromSeq": FROM_SEQ, "toSeq": TO_SEQ, "seatTypeId": SEAT_TYPE,
            "passengers": [{
                "name": f"抢票{idx}",
                "idCard": id_card_for(id_base + 500000 + idx),
                "seatId": targets[idx % len(targets)]
            }]
        }
        barrier.wait()
        t0 = time.time()
        try:
            r = api("/api/orders", "POST", payload, tokens[idx])
            cost = round((time.time() - t0) * 1000, 1)
            with lock:
                results.append({"success": ok(r), "message": msg_of(r), "ms": cost})
        except Exception as e:
            with lock:
                results.append({"success": False, "message": str(e)[:100], "ms": 0})

    t_start = time.time()
    with ThreadPoolExecutor(max_workers=len(tokens)) as pool:
        list(pool.map(grab, range(len(tokens))))
    elapsed = (time.time() - t_start) * 1000

    success = sum(1 for x in results if x["success"])
    failed = [x for x in results if not x["success"]]
    reasons = {}
    for x in failed:
        key = (x["message"][:44] or "未知错误").replace("\n", " ")
        reasons[key] = reasons.get(key, 0) + 1

    passed = success == leave
    verdict = f"✅ 通过（成功 {success} / 期望 {leave}）" if passed else \
              f"❌ 未通过（成功 {success} / 期望 {leave}）"
    print(f"  结果：成功 {success} 单，失败 {len(failed)} 单，耗时 {elapsed:.0f} ms → {verdict}")
    for k, v in sorted(reasons.items(), key=lambda kv: -kv[1]):
        print(f"        {v:>3} 次  {k}")

    report.append(f"### 场景：{label}\n")
    report.append(f"- 乘车日期：{travel}，剩余可售：{leave} 张，并发请求：{len(results)}")
    report.append(f"- **成功下单：{success} 单**（期望 {leave} 单）")
    report.append(f"- 失败请求：{len(failed)} 单，全部请求耗时：{elapsed:.0f} ms")
    report.append(f"- 结论：{verdict}\n")
    if reasons:
        report.append("| 次数 | 失败原因 |")
        report.append("| ---: | --- |")
        for k, v in sorted(reasons.items(), key=lambda kv: -kv[1]):
            report.append(f"| {v} | {k} |")
        report.append("")
    return passed


def tokens_pool(users, run_id, id_base):
    with ThreadPoolExecutor(max_workers=16) as pool:
        futures = [pool.submit(register_user, next_username("l")) for _ in range(users)]
        return [f.result() for f in futures]


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--users", type=int, default=100)
    parser.add_argument("--base-url", default="http://127.0.0.1:8080")
    args = parser.parse_args()

    global BASE, _TAG
    BASE = args.base_url.rstrip("/")
    run_id = time.strftime("%H%M%S")
    _TAG = run_id[-4:]

    print("=" * 70)
    print(" 高铁购票系统 · 并发压测")
    print("=" * 70)

    report = ["# 并发压测报告\n",
              f"- 测试时间：{time.strftime('%Y-%m-%d %H:%M:%S')}",
              f"- 被测服务：{BASE}",
              f"- 车次 trainId={TRAIN_ID}（G1），区间 seq [{FROM_SEQ}, {TO_SEQ})，席别 商务座",
              f"- 并发用户数：{args.users}\n",
              "## 1. 防超卖测试\n"]

    r1 = run_scenario(1, args.users, run_id, 100000, "剩余 1 张 · 极限抢票", report)
    r2 = run_scenario(5, args.users, run_id, 300000, "剩余 5 张 · 高压抢票（锁竞争）", report)

    # ---------- 性能 ----------
    print(f"\n▶ 查票接口性能（{args.users} 次请求）")
    travel = (date.today() + timedelta(days=3)).isoformat()
    lat = []
    for _ in range(args.users):
        t0 = time.time()
        api("/api/public/search", params={
            "fromStationId": 1, "toStationId": 14, "date": travel
        })
        lat.append((time.time() - t0) * 1000)
    lat.sort()
    avg, p50 = statistics.mean(lat), lat[len(lat) // 2]
    p95 = lat[int(len(lat) * 0.95) - 1]
    mx = max(lat)
    under = sum(1 for x in lat if x < 500) / len(lat) * 100
    perf_ok = p95 < 500
    print(f"  平均 {avg:.1f} ms | P50 {p50:.1f} ms | P95 {p95:.1f} ms | 最大 {mx:.1f} ms")
    print(f"  500ms 以内占比 {under:.1f}% → {'✅ 达标' if perf_ok else '⚠️ 超标'}")

    report.append("## 2. 查票接口性能\n")
    report.append("| 指标 | 数值 |")
    report.append("| --- | ---: |")
    report.append(f"| 请求次数 | {len(lat)} |")
    report.append(f"| 平均耗时 | {avg:.1f} ms |")
    report.append(f"| P50 | {p50:.1f} ms |")
    report.append(f"| P95 | {p95:.1f} ms |")
    report.append(f"| 最大耗时 | {mx:.1f} ms |")
    report.append(f"| 500ms 以内占比 | {under:.1f}% |")
    report.append(f"| 结论 | {'✅ 达标' if perf_ok else '⚠️ 超标'} |\n")

    report.append("## 3. 复现的两个真实并发缺陷\n")
    report.append("压测过程中发现并修复了两个只有在高并发下才会暴露的问题：\n")
    report.append("1. **快照读导致超卖**：MySQL 默认 REPEATABLE READ，"
                  "拿到行锁后用普通 `SELECT` 复查区间，读到的是事务开始时的快照，"
                  "看不到别人刚提交的区间，于是两单都成功。"
                  "修复：把权威重叠检查改成锁定读 `SELECT ... FOR UPDATE`。")
    report.append("2. **锁升级死锁**：原实现用 `INSERT IGNORE` 保证锚点行存在，"
                  "命中重复键时只加共享锁；两个事务都拿到共享锁后再各自 `SELECT ... FOR UPDATE` "
                  "升级为排他锁，互相等待形成死锁。"
                  "修复：改用 `INSERT ... ON DUPLICATE KEY UPDATE`，一步拿到排他锁。\n")

    out = os.path.join(os.path.dirname(os.path.abspath(__file__)), "concurrency_report.md")
    with open(out, "w", encoding="utf-8") as f:
        f.write("\n".join(report))
    print(f"\n报告已写入：{out}")
    print("=" * 70)

    all_ok = bool(r1) and bool(r2) and perf_ok
    return 0 if all_ok else 2


if __name__ == "__main__":
    sys.exit(main())