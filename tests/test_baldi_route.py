import unittest
from pathlib import Path

from baldi_route import EXITS, NOTEBOOKS, START, FloorPlan, simplify

ROOT = Path(__file__).resolve().parents[1]
MAP = ROOT / "assets" / "schoolhouse-floorplan.png"


class SchoolhouseRouteTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.plan = FloorPlan(MAP)

    def test_all_seven_notebook_rooms_connect_in_documented_order(self):
        route = self.plan.route_through(NOTEBOOKS, START)
        self.assertEqual(len(route), 7)
        self.assertEqual([part.name[0] for part in route], list("1234567"))
        self.assertTrue(all(part.cost > 0 for part in route))

    def test_four_exit_approaches_are_reachable(self):
        from baldi_route import shortest_exit_order
        end_of_notebooks = self.plan.path(START, NOTEBOOKS[-1][1]).points[-1]
        exit_order = shortest_exit_order(self.plan, end_of_notebooks)
        route = self.plan.route_through(list(NOTEBOOKS) + exit_order, START)
        self.assertEqual(len(route), 11)
        self.assertEqual(set(part.name for part in route[-4:]), set(name for name, _ in EXITS))

    def test_string_pulled_lines_do_not_cross_walls(self):
        for segment in self.plan.route_through(list(NOTEBOOKS) + list(EXITS), START):
            points = simplify(segment.points, self.plan)
            self.assertGreaterEqual(len(points), 2)
            for a, b in zip(points, points[1:]):
                x0, y0 = a
                x1, y1 = b
                dx, dy = abs(x1 - x0), abs(y1 - y0)
                sx, sy = (1 if x0 < x1 else -1), (1 if y0 < y1 else -1)
                err = dx - dy
                while True:
                    self.assertTrue(self.plan.walkable((x0, y0)), (segment.name, (x0, y0)))
                    if (x0, y0) == (x1, y1):
                        break
                    twice = 2 * err
                    if twice > -dy:
                        err -= dy
                        x0 += sx
                    if twice < dx:
                        err += dx
                        y0 += sy


if __name__ == "__main__":
    unittest.main()
