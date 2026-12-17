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


class TestWordFeedback(unittest.TestCase):
    def test_localize_and_abstain(self):
        ref = hafs(1, 1, 2)
        symbols = ref["expected"]
        index = ref["word_ids"].index(1)
        # Change a vowel within the second word.
        index = symbols.index("َ", index)
        changed = symbols[:index] + "ُ" + symbols[index+1:]
        edit, = compare(ref, changed)["candidates"]
        self.assertEqual(edit["word_index"], 1)
        self.assertEqual(edit["word"], ref["reference_text"].split()[1])
        wrong = compare_pauses(112, 1, symbols)
        self.assertEqual(wrong["status"], "check_prompt")
        self.assertEqual(wrong["candidates"], [])

    def test_word_boundary_insertion(self):
        ref = hafs(1, 1)
        index = ref["word_ids"].index(1)
        symbols = ref["expected"]
        report = compare(ref, symbols[:index] + "ق" + symbols[index:])
        self.assertIsNone(report["candidates"][0]["word_index"])
