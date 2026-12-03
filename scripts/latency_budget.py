#!/usr/bin/env python3
"""Offline latency budget vs walking cycle. See doc/latency-budget.md."""

from __future__ import annotations

import argparse
import csv
import sys
from pathlib import Path

WALKING_SPEED = 1.35
MIN_RANGE = 0.40
SOFTWARE_BUDGET_MS = 130
HUMAN_MS = 200
STEP_PERIOD_MS = 520

STAGE_BUDGETS = {
    "capture": 50,
    "unproject": 25,
    "ground_fit": 20,
    "detect": 15,
    "alert": 20,
}


def time_to_critical_ms(from_range_m: float, critical: float = MIN_RANGE) -> float:
    return max(0.0, (from_range_m - critical) / WALKING_SPEED * 1000.0)


def margin_ms(from_range_m: float = 1.0, software_ms: float = SOFTWARE_BUDGET_MS) -> float:
    return time_to_critical_ms(from_range_m) - software_ms - HUMAN_MS


def percentile(values: list[float], p: float) -> float:
    """Nearest-rank percentile (aligned with LatencyBudget.percentile)."""
    if not values:
        raise ValueError("empty")
    s = sorted(values)
    if len(s) == 1:
        return s[0]
    import math

    rank = max(1, min(len(s), math.ceil(p * len(s))))
    return s[rank - 1]


def print_theory() -> None:
    print("=== Theoretical latency budget (groundhazard PoC) ===")
    print(f"step_period_ms          = {STEP_PERIOD_MS}")
    print(f"time 1.0m → 0.4m        = {time_to_critical_ms(1.0):.0f} ms")
    print(f"time 0.6m → 0.4m        = {time_to_critical_ms(0.6):.0f} ms")
    print(f"software_budget_ms      = {SOFTWARE_BUDGET_MS}")
    print(f"human_reserve_ms        = {HUMAN_MS}")
    print(f"margin @ 1.0m           = {margin_ms(1.0):.0f} ms")
    print("stages:")
    for k, v in STAGE_BUDGETS.items():
        print(f"  {k:12s} ≤ {v} ms")
    total = sum(STAGE_BUDGETS.values())
    print(f"  {'SUM':12s} = {total} ms  ({'PASS' if total <= SOFTWARE_BUDGET_MS else 'FAIL'})")


def evaluate_csv(path: Path) -> int:
    """CSV columns: e2e_software_ms (required). Optional stage columns."""
    values: list[float] = []
    with path.open(newline="") as f:
        reader = csv.DictReader(f)
        if not reader.fieldnames or "e2e_software_ms" not in reader.fieldnames:
            print("CSV must include e2e_software_ms column", file=sys.stderr)
            return 2
        for row in reader:
            values.append(float(row["e2e_software_ms"]))
    if not values:
        print("No rows", file=sys.stderr)
        return 2
    p50 = percentile(values, 0.5)
    p95 = percentile(values, 0.95)
    ok = p95 <= SOFTWARE_BUDGET_MS
    print(f"samples={len(values)} p50={p50:.1f} ms p95={p95:.1f} ms budget={SOFTWARE_BUDGET_MS} → {'PASS' if ok else 'FAIL'}")
    print(f"margin using p95 @ 1.0m = {margin_ms(1.0, p95):.0f} ms")
    return 0 if ok else 1


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--csv", type=Path, help="Optional measured latency CSV")
    args = parser.parse_args()
    print_theory()
    if args.csv:
        print()
        return evaluate_csv(args.csv)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
