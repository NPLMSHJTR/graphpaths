# graphpaths

**中文简介** — 在 5,000 个节点的随机几何图上对比三种最短路搜索：Dijkstra、A*（欧氏启发式）与双向 Dijkstra。三种实现的距离必须一致，另有 Python 的第四份 Dijkstra 从导出的边表重建图并抽样复核。

**English** — Three shortest-path searches on a 5,000-node geometric graph: Dijkstra, A* with a Euclidean heuristic, and bidirectional Dijkstra. All three must agree on every distance, and a fourth Dijkstra in Python rebuilds the graph from the exported edge list to check a sample independently.

```console
$ python scripts/demo.py
graphpaths 0.1.0  5,000 nodes  30,000 edges  300 queries
agreement: three algorithms yes, python oracle yes
  dijkstra      settled 2553  0.741 ms
  astar         settled 406  0.157 ms
  bidirectional settled 1761  0.536 ms
```

## Results

Graph: 5,000 points in a 1000×1000 square, each connected to its six nearest
neighbours, 30,000 undirected edges. Queries: 300 random pairs.

| Algorithm | Mean nodes settled | vs Dijkstra | Mean time |
| --- | --- | --- | --- |
| Dijkstra | 2,553 | — | 0.741 ms |
| A* (Euclidean) | 406 | −84.1% | 0.157 ms |
| Bidirectional | 1,761 | −31.0% | 0.536 ms |

A* wins by a wide margin here because the graph is geometric: the straight-line
distance is an almost perfect lower bound, so the search barely leaves the
corridor between source and target. Bidirectional search helps less than the
textbook usually suggests, because both frontiers still expand in all directions.

## Why a fourth implementation

Three algorithms agreeing on every query mostly proves they share the same graph.
The Python Dijkstra parses the exported edge list, rebuilds adjacency, and
recomputes a 40-query sample. A dropped edge or a wrong weight shows up as a
distance mismatch instead of three consistent wrong answers.

The first run of this project failed exactly there: Java exported weights with
six decimals, the Python sums drifted by up to 3 × 10⁻⁶, and the oracle check
rejected the run. Exporting nine decimals fixed it — the algorithms were right,
the measurement was not precise enough.

## Quick start

```bash
python scripts/demo.py
```

Manually:

```bash
javac -d graphpaths-out java/src/graphpaths/*.java
java -cp graphpaths-out graphpaths.Paths --nodes 5000 --queries 300 --out results.json
```

The Java run writes `results.json` (per-query distances and settled counts) and
`graph.json` (coordinates and edges).

## Limits

- **Geometric graphs only.** A* is flattered by a heuristic that is nearly exact.
  On road networks or social graphs the reduction would be smaller.
- **Static weights.** No time-dependent edges, no turn costs, no contraction
  hierarchies; this compares textbook searches, not a routing engine.
- **Random queries.** Uniform pairs include many long routes; a workload skewed
  to nearby pairs would change the settled-node averages.
- **No preprocessing.** A*, like Dijkstra, pays per query; landmark or hierarchy
  methods would move work into an index.

## Repository layout

```
java/src/graphpaths/Paths.java   generation, three searches, JSON export
python/src/graphpaths/harness.py Python Dijkstra, sampling, checks
python/src/graphpaths/report.py  Markdown report
scripts/demo.py                  the whole comparison in one command
```

## Development

```bash
PYTHONPATH=python/src python -m unittest discover -s python/tests -t python/tests -v
cd python && pip install -e ".[dev]" && ruff check . && mypy
```

## License

MIT. See [LICENSE](LICENSE).
