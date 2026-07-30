#!/usr/bin/env python3
"""为 GitHub 截图生成确定性的合成账本，只允许写入 /tmp 专用数据库。"""

from __future__ import annotations

import argparse
import random
import sqlite3
from dataclasses import dataclass
from datetime import date, datetime, time, timedelta
from pathlib import Path
from zoneinfo import ZoneInfo


AS_OF = date(2026, 7, 30)
START = date(2025, 2, 1)
ZONE = ZoneInfo("Asia/Shanghai")
SEED = 20260730


@dataclass(frozen=True)
class DemoKind:
    l1: str
    l2: str
    merchants: tuple[str, ...]
    remarks: tuple[str, ...]
    minimum: float
    maximum: float
    sources: tuple[str, ...]
    weight: int


KINDS = (
    DemoKind("FOOD", "正餐", ("云谷食堂", "青禾面馆", "小满餐厅"), ("工作日午餐", "晚餐", "周末简餐"), 28, 138, ("ALIPAY", "WECHAT_PAY", "MEITUAN_MONTHLY_PAY"), 22),
    DemoKind("FOOD", "饮料咖啡", ("暮光咖啡", "麦穗烘焙"), ("咖啡", "下午茶", "早餐饮品"), 12, 48, ("ALIPAY", "WECHAT_PAY"), 9),
    DemoKind("TRANSPORT", "打车公交", ("城际出行", "星轨交通"), ("日常通勤", "夜间出行"), 2, 68, ("ALIPAY", "WECHAT_PAY"), 8),
    DemoKind("LIVING", "生活杂费", ("安居生活", "清泉服务"), ("生活缴费", "家庭杂费"), 38, 360, ("ALIPAY", "BANK_CARD"), 8),
    DemoKind("SHOPPING", "日用百货", ("木棉生活馆", "晴川百货"), ("日用品补充", "家庭采购"), 22, 260, ("TAOBAO", "ALIPAY", "CREDIT_CARD"), 14),
    DemoKind("SHOPPING", "数码硬件", ("拾光数码", "远景电子"), ("数码配件", "设备耗材"), 48, 760, ("TAOBAO", "CREDIT_CARD"), 4),
    DemoKind("MEMBERSHIP", "其他会员", ("光屿会员", "云笺工具"), ("月度会员", "效率工具订阅"), 18, 128, ("ALIPAY", "CREDIT_CARD"), 4),
    DemoKind("ENTERTAINMENT", "电影演出", ("映川影城", "山海文娱"), ("电影票", "周末休闲"), 28, 188, ("ALIPAY", "WECHAT_PAY"), 7),
    DemoKind("LEARNING", "书籍资料", ("墨舟书店", "知行课堂"), ("专业书籍", "学习资料"), 24, 320, ("ALIPAY", "CREDIT_CARD"), 6),
    DemoKind("HEALTH", "健康用品", ("青杏健康", "和风药房"), ("健康用品", "常用药品"), 18, 260, ("ALIPAY", "WECHAT_PAY"), 5),
    DemoKind("DIGITAL_SERVICE", "网络服务", ("云桥通信", "星网服务"), ("通信服务", "网络服务"), 39, 168, ("ALIPAY", "BANK_CARD"), 4),
    DemoKind("SOCIAL", "聚会", ("友邻聚会", "同路小馆"), ("朋友聚餐", "社交往来"), 68, 420, ("WECHAT_PAY", "ALIPAY"), 3),
)


def timestamp_ms(day: date, hour: int, minute: int) -> int:
    return int(datetime.combine(day, time(hour, minute), ZONE).timestamp() * 1000)


def epoch_day(day: date) -> int:
    return (day - date(1970, 1, 1)).days


def row_for(kind: DemoKind, day: date, rng: random.Random, sequence: int) -> tuple:
    merchant = rng.choice(kind.merchants)
    remark = rng.choice(kind.remarks)
    amount = round(rng.uniform(kind.minimum, kind.maximum), 2)
    hour = rng.choice((8, 9, 11, 12, 14, 17, 18, 20, 21))
    minute = rng.randrange(0, 60)
    timestamp = timestamp_ms(day, hour, minute)
    source = rng.choice(kind.sources)
    return (
        amount, 0.0, "", None, merchant, merchant, remark, remark,
        kind.l1, kind.l2, "CN", "CNY", "演示账户", "",
        timestamp, source, 0.98, 1, "EXPENSE", 1,
        f"github-demo-{day.isoformat()}-{sequence}", timestamp, timestamp,
        1.0, epoch_day(day), "CNY_SELF", "RESOLVED",
    )


def fixed_row(
    day: date,
    amount: float,
    merchant: str,
    remark: str,
    l1: str,
    l2: str,
    source: str,
    sequence: int,
    hour: int = 9,
) -> tuple:
    timestamp = timestamp_ms(day, hour, 12 + sequence % 41)
    return (
        amount, 0.0, "", None, merchant, merchant, remark, remark,
        l1, l2, "CN", "CNY", "演示账户", "",
        timestamp, source, 0.99, 1, "EXPENSE", 1,
        f"github-demo-fixed-{day.isoformat()}-{sequence}", timestamp, timestamp,
        1.0, epoch_day(day), "CNY_SELF", "RESOLVED",
    )


def build_rows() -> list[tuple]:
    rng = random.Random(SEED)
    weighted = [kind for kind in KINDS for _ in range(kind.weight)]
    rows: list[tuple] = []
    sequence = 1
    day = START
    while day <= AS_OF:
        if rng.random() >= 0.16:
            for _ in range(rng.choice((1, 1, 1, 2, 2, 3))):
                rows.append(row_for(rng.choice(weighted), day, rng, sequence))
                sequence += 1

        if day.day == 5:
            rent = 960.0 + (day.month % 3) * 20
            rows.append(fixed_row(day, rent, "栖谷公寓", "月度房租", "LIVING", "房租房贷", "BANK_CARD", sequence))
            sequence += 1
        if day.day == 15:
            utilities = round(146 + rng.uniform(0, 110), 2)
            rows.append(fixed_row(day, utilities, "清泉水电", "水电燃气", "LIVING", "水电燃气", "ALIPAY", sequence))
            sequence += 1
        if day.day == 8:
            rows.append(fixed_row(day, 68.0, "云笺工具", "效率工具订阅", "MEMBERSHIP", "其他会员", "CREDIT_CARD", sequence))
            sequence += 1
        day += timedelta(days=1)

    # 保证截图当天与本周有清晰、可读的演示流水。
    rows.extend(
        (
            fixed_row(AS_OF, 16.8, "麦穗烘焙", "早餐", "FOOD", "早餐", "ALIPAY", sequence + 1, 8),
            fixed_row(AS_OF, 42.5, "云谷食堂", "工作日午餐", "FOOD", "正餐", "MEITUAN_MONTHLY_PAY", sequence + 2, 12),
            fixed_row(AS_OF, 28.0, "暮光咖啡", "下午茶", "FOOD", "饮料咖啡", "WECHAT_PAY", sequence + 3, 15),
            fixed_row(AS_OF - timedelta(days=1), 126.6, "木棉生活馆", "日用品补充", "SHOPPING", "日用百货", "TAOBAO", sequence + 4, 19),
        )
    )
    return rows


def main() -> None:
    parser = argparse.ArgumentParser(description="生成 GitHub 截图专用合成账本")
    parser.add_argument("database", type=Path)
    args = parser.parse_args()
    database = args.database.resolve()
    allowed_prefixes = (
        "/tmp/nanfengji-github-fixture.",
        "/private/tmp/nanfengji-github-fixture.",
    )
    if not str(database).startswith(allowed_prefixes):
        raise SystemExit("拒绝写入：目标必须位于 /tmp/nanfengji-github-fixture.*")
    if not database.is_file():
        raise SystemExit(f"数据库不存在：{database}")

    rows = build_rows()
    columns = (
        "amount, refundAmount, refundNote, refundUpdatedAt, merchant, normalizedMerchant, "
        "rawText, userRemark, l1Category, l2Category, region, currencyCode, accountName, "
        "importEvidence, timestamp, source, confidence, userCorrected, eventType, "
        "includedInSpending, dedupGroupId, createdAt, updatedAt, cnyRate, "
        "rateReferenceEpochDay, rateSource, rateStatus"
    )
    placeholders = ",".join("?" for _ in range(27))
    with sqlite3.connect(database) as connection:
        if connection.execute("SELECT count(*) FROM expenses").fetchone()[0] != 0:
            raise SystemExit("拒绝写入：截图数据库不是空账本")
        connection.executemany(
            f"INSERT INTO expenses ({columns}) VALUES ({placeholders})",
            rows,
        )
        connection.commit()
        count, total = connection.execute(
            "SELECT count(*), round(sum(amount), 2) FROM expenses WHERE includedInSpending = 1"
        ).fetchone()
        categories = connection.execute(
            "SELECT count(DISTINCT l1Category) FROM expenses WHERE includedInSpending = 1"
        ).fetchone()[0]
    print(f"合成账本完成：{count} 条，{categories} 个一级分类，总支出 ¥{total:.2f}")


if __name__ == "__main__":
    main()
