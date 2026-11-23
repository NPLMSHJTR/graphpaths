"""Tests for the Python oracle."""

from __future__ import annotations

import unittest

from graphpaths.harness import dijkstra


class DijkstraTests(unittest.TestCase):
    def setUp(self) -> None:
        # 0 --1-- 1 --2-- 2, plus a slow shortcut 0 --10-- 2.
        self.adjacency = [
            [(1, 1.0), (2, 10.0)],
            [(0, 1.0), (2, 2.0)],
            [(0, 10.0), (1, 2.0)],
        ]

    def test_prefers_the_short_route(self) -> None:
        self.assertAlmostEqual(dijkstra(self.adjacency, 0, 2), 3.0)

    def test_source_to_itself_is_zero(self) -> None:
        self.assertAlmostEqual(dijkstra(self.adjacency, 1, 1), 0.0)

    def test_unreachable_is_infinite(self) -> None:
        adjacency = [[(1, 1.0)], [(0, 1.0)], []]
        self.assertEqual(dijkstra(adjacency, 0, 2), float("inf"))


if __name__ == "__main__":
    unittest.main()
