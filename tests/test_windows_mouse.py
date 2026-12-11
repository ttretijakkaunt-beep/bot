import unittest

from windows_mouse import _split_delta


class RelativeMouseTests(unittest.TestCase):
    def test_split_preserves_signed_totals(self):
        for total in (-1001, -321, -1, 0, 1, 319, 1000):
            for parts in (1, 2, 7, 80):
                values = _split_delta(total, parts)
                self.assertEqual(len(values), parts)
                self.assertEqual(sum(values), total)

    def test_split_rejects_zero_parts(self):
        with self.assertRaises(ValueError):
            _split_delta(10, 0)


if __name__ == "__main__":
    unittest.main()
