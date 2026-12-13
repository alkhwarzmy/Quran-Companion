import unittest
import numpy as np
from ai.listen import decode
from ai.reference import compare, compare_pauses, hafs


class TestReference(unittest.TestCase):
    def test_hafs(self):
        self.assertIn("قُلْ", hafs(112, 1)["reference_text"])
        with self.assertRaises(ValueError):
            hafs(112, 5)
        for count in (2, 4, 6):
            heard = hafs(1, 1, count)["expected"]
            result = compare_pauses(1, 1, heard)
            self.assertEqual(result["status"], "symbol_match")
            self.assertIn(count, result["madd_aared"])

    def test_edits(self):
        for predicted, kind, pos in [("axc", "substitution", 1), ("ac", "deletion", 1),
                                     ("abcx", "insertion", 3), ("xabc", "insertion", 0)]:
            result = compare({"expected": "abc"}, predicted)
            edit, = result["candidates"]
            self.assertEqual((edit["type"], edit["position"]), (kind, pos))
            self.assertIsNone(result["confidence"])

    def test_abstention(self):
        self.assertEqual(compare({"expected": "aa"}, "a")["status"], "ambiguous_alignment")
        self.assertEqual(compare_pauses(1, 1, "")["status"], "no_prediction")
        self.assertEqual(compare({"expected": "ab"}, "ba")["candidates"], [])

    def test_ctc(self):
        self.assertEqual(decode(np.eye(3)[[1, 1, 0, 1, 2]], ["a", "b"]), "aab")
        with self.assertRaises(ValueError):
            decode(np.eye(2), ["a", "b"])
