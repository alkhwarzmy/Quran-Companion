import unittest
from ai.evaluate import measure, metrics
from ai.reference import compare


class TestEvents(unittest.TestCase):
    def test_localized_events(self):
        report = compare({"expected": "abcd"}, "axcd")
        gold = [{"type": "substitution", "position": 1}]
        result = metrics(measure(report, "axcd", gold))
        self.assertEqual(result["f1"], 1)
        self.assertEqual(result["symbol_error_rate"], 0)
        false_alarm = metrics(measure(report, "abcd", []))
        self.assertEqual(false_alarm["precision"], 0)
        self.assertIsNone(false_alarm["recall"])
        self.assertEqual(false_alarm["symbol_error_rate"], .25)

    def test_abstention_counts_as_missed_event(self):
        report = compare({"expected": "aa"}, "a")
        result = metrics(measure(report, "a", [{"type": "deletion", "position": 0}]))
        self.assertEqual(result["coverage"], 0)
        self.assertEqual(result["recall"], 0)
        self.assertIsNone(result["precision"])
        with self.assertRaises(ValueError):
            measure(report, "a", [{"type": "deletion", "position": 2}])
