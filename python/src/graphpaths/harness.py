"""Independent verification for graphpaths.

The Java program reports distances from three algorithms; Python rebuilds the
graph from the exported edge list and recomputes a sample with its own Dijkstra.
Agreement between the three algorithms proves they share a bug more easily than
it proves correctness, which is why the fourth implementation exists.
"""

from __future__ import annotations

import heapq
import json
import subprocess
from pathlib import Path
from typing import Any

ROOT = Path(__file__).resolve().parents[3]
CLASSES = ROOT / "graphpaths-out"


def compile_java() -> None:
    sources = sorted(str(path) for path in (ROOT / "java" / "src" / "graphpaths").glob("*.java"))
    subprocess.run(["javac", "-d", str(CLASSES), *sources], check=True, capture_output=True)


def run_java(workdir: Path, nodes: int, queries: int, seed: int) -> dict[str, Any]:
    workdir.mkdir(parents=True, exist_ok=True)
    out = workdir / "results.json"
    subprocess.run(
        [
            "java",
            "-cp",
            str(CLASSES),
            "graphpaths.Paths",
            "--nodes",
            str(nodes),
            "--queries",
            str(queries),
            "--seed",
            str(seed),
            "--out",
            str(out),
        ],
        check=True,
        capture_output=True,
        text=True,
    )
    payload: dict[str, Any] = json.loads(out.read_text(encoding="utf-8"))
    return payload


def load_graph(path: Path) -> tuple[list[tuple[float, float]], list[list[tuple[int, float]]]]:
    payload = json.loads(path.read_text(encoding="utf-8"))
    coords = [(float(x), float(y)) for x, y in payload["nodes"]]
    adjacency: list[list[tuple[int, float]]] = [[] for _ in coords]
    for left, right, weight in payload["edges"]:
        adjacency[left].append((right, float(weight)))
        adjacency[right].append((left, float(weight)))
    return coords, adjacency


def dijkstra(adjacency: list[list[tuple[int, float]]], source: int, target: int) -> float:
    distance = [float("inf")] * len(adjacency)
    distance[source] = 0.0
    queue = [(0.0, source)]
    while queue:
        current, node = heapq.heappop(queue)
        if current > distance[node]:
            continue
        if node == target:
            return current
        for neighbour, weight in adjacency[node]:
            candidate = current + weight
            if candidate < distance[neighbour]:
                distance[neighbour] = candidate
                heapq.heappush(queue, (candidate, neighbour))
    return distance[target]


def run(
    workdir: Path, nodes: int = 5000, queries: int = 300, seed: int = 21, sample: int = 40
) -> dict[str, Any]:
    compile_java()
    result = run_java(workdir, nodes, queries, seed)
    _, adjacency = load_graph(workdir / "graph.json")
    rows = result["queries"]

    mismatches = [
        row
        for row in rows
        if abs(row["distance"] - row["astar_distance"]) > 1e-6
        or abs(row["distance"] - row["bidirectional_distance"]) > 1e-6
    ]
    step = max(1, len(rows) // sample)
    sampled = rows[::step][:sample]
    oracle_failures = []
    for row in sampled:
        expected = dijkstra(adjacency, row["source"], row["target"])
        if abs(expected - row["distance"]) > 1e-6:
            oracle_failures.append(
                {
                    "source": row["source"],
                    "target": row["target"],
                    "java": row["distance"],
                    "python": expected,
                }
            )

    def mean(key: str) -> float:
        return round(sum(float(row[key]) for row in rows) / len(rows), 3)

    settled_dijkstra = mean("settled")
    settled_astar = mean("astar_settled")
    settled_bidir = mean("bidirectional_settled")
    return {
        "nodes": result["nodes"],
        "edges": result["edges"],
        "queries": len(rows),
        "mismatches": len(mismatches),
        "sampled": len(sampled),
        "oracle_failures": oracle_failures,
        "settled": {
            "dijkstra": settled_dijkstra,
            "astar": settled_astar,
            "bidirectional": settled_bidir,
        },
        "astar_reduction": round(100 * (1 - settled_astar / settled_dijkstra), 1),
        "bidirectional_reduction": round(100 * (1 - settled_bidir / settled_dijkstra), 1),
        "ms": {
            "dijkstra": mean("ms"),
            "astar": mean("astar_ms"),
            "bidirectional": mean("bidirectional_ms"),
        },
        "checks": {
            "algorithms_agree": len(mismatches) == 0,
            "python_oracle_agrees": not oracle_failures,
        },
    }
