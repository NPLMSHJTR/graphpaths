"""graphpaths: three shortest-path searches verified against a Python oracle."""

from __future__ import annotations

__version__ = "0.1.0"

from .harness import dijkstra, load_graph, run  # noqa: E402

__all__ = ["__version__", "dijkstra", "load_graph", "run"]
