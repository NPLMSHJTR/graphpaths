"""Command-line interface for graphpaths."""

from __future__ import annotations

import argparse
import sys
from pathlib import Path

from . import __version__
from .harness import run
from .report import write_report

EXIT_OK = 0
EXIT_ERROR = 2


def cmd_run(args: argparse.Namespace) -> int:
    workdir = Path(args.workdir)
    result = run(workdir, nodes=args.nodes, queries=args.queries, seed=args.seed, sample=args.sample)
    report = write_report(result, workdir / "reports")
    print(
        f"graphpaths {__version__}  {result['nodes']:,} nodes  {result['edges']:,} edges  "
        f"{result['queries']} queries"
    )
    print(
        f"agreement: three algorithms {'yes' if result['checks']['algorithms_agree'] else 'NO'}, "
        f"python oracle {'yes' if result['checks']['python_oracle_agrees'] else 'NO'}"
    )
    for name in ("dijkstra", "astar", "bidirectional"):
        print(f"  {name:<13} settled {result['settled'][name]:.0f}  {result['ms'][name]:.3f} ms")
    print(f"report: {report}")
    return EXIT_OK if all(result["checks"].values()) else EXIT_ERROR


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        prog="graphpaths", description="Compare Dijkstra, A*, and bidirectional search."
    )
    parser.add_argument("--version", action="version", version=f"graphpaths {__version__}")
    subparsers = parser.add_subparsers(dest="command", required=True)
    run_cmd = subparsers.add_parser("run", help="build a graph, run the searches, verify")
    run_cmd.add_argument("--nodes", type=int, default=5000)
    run_cmd.add_argument("--queries", type=int, default=300)
    run_cmd.add_argument("--sample", type=int, default=40)
    run_cmd.add_argument("--seed", type=int, default=21)
    run_cmd.add_argument("--workdir", default="graphpaths-run")
    run_cmd.set_defaults(func=cmd_run)
    return parser


def main(argv: list[str] | None = None) -> int:
    parser = build_parser()
    args = parser.parse_args(argv)
    try:
        return int(args.func(args))
    except (ValueError, OSError) as error:
        print(f"graphpaths: {error}", file=sys.stderr)
        return EXIT_ERROR


if __name__ == "__main__":
    sys.exit(main())
