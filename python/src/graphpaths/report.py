"""Markdown report for graphpaths."""

from __future__ import annotations

from pathlib import Path
from typing import Any


def write_report(result: dict[str, Any], out_dir: Path) -> Path:
    out_dir.mkdir(parents=True, exist_ok=True)
    settled = result["settled"]
    ms = result["ms"]
    lines = [
        "# graphpaths report",
        "",
        f"- nodes: {result['nodes']:,}",
        f"- edges: {result['edges']:,}",
        f"- queries: {result['queries']}",
        f"- sampled for the Python oracle: {result['sampled']}",
        "",
        "## Agreement",
        "",
        "| check | result |",
        "| --- | --- |",
        f"| three Java algorithms return the same distance | "
        f"{'yes' if result['checks']['algorithms_agree'] else 'NO'} "
        f"({result['mismatches']} mismatches) |",
        f"| Python Dijkstra agrees on the sample | "
        f"{'yes' if result['checks']['python_oracle_agrees'] else 'NO'} |",
        "",
        "## Search effort",
        "",
        "| algorithm | mean nodes settled | vs Dijkstra | mean ms |",
        "| --- | --- | --- | --- |",
        f"| Dijkstra | {settled['dijkstra']:.0f} | — | {ms['dijkstra']:.3f} |",
        f"| A* (Euclidean) | {settled['astar']:.0f} | −{result['astar_reduction']:.1f}% | "
        f"{ms['astar']:.3f} |",
        f"| Bidirectional | {settled['bidirectional']:.0f} | "
        f"−{result['bidirectional_reduction']:.1f}% | {ms['bidirectional']:.3f} |",
        "",
        "## Why a fourth implementation",
        "",
        "Three algorithms agreeing on every query mostly proves they share the same "
        "graph. The Python Dijkstra rebuilds the graph from the exported edge list "
        "and recomputes a sample, so a wrong weight or a dropped edge shows up as a "
        "distance mismatch rather than as three consistent wrong answers.",
    ]
    path = out_dir / "report.md"
    path.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
    return path
