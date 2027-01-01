import unittest
from g03_stream_model import Player, Stream, StreamState


class StreamModelTest(unittest.TestCase):
    def test_range_read_and_eof(self):
        s = Stream(); s.open(1, 12, 4)
        s.add_downloaded(3)
        self.assertEqual(s.read_available(3), 3)
        s.add_downloaded(5)
        self.assertEqual(s.read_available(10), 5)
        self.assertEqual(s.state, StreamState.EOF)

    def test_close_invalidates_wait_and_late_notification(self):
        s = Stream(); s.open(1, 8); self.assertIsNone(s.read_available(8))
        s.close()
        self.assertFalse(s.notify_data(1))
        self.assertEqual(s.state, StreamState.CLOSED)

    def test_retired_operation_notification_wakes_current_wait_for_recheck(self):
        s = Stream(); s.open(1, 8); self.assertIsNone(s.read_available(8))
        self.assertTrue(s.replace_operation(1, 2))
        self.assertTrue(s.notify_data(1))
        self.assertEqual(s.state, StreamState.OPEN)

    def test_finished_missing_file_has_five_second_bound(self):
        s = Stream(); s.open(1, 8); self.assertIsNone(s.read_available(8))
        s.finished_file_missing(10); s.finished_file_missing(14.9)
        self.assertEqual(s.state, StreamState.WAITING)
        s.finished_file_missing(15)
        self.assertEqual(s.state, StreamState.FAILED)

    def test_player_ignores_stale_error_after_reprepare(self):
        p = Player(); first = p.prepare(10)
        p.prepare(11)
        self.assertFalse(p.error_callback(10, first))
        self.assertTrue(p.error_callback(11, p.generation))
        self.assertEqual(p.error_count, 1)


if __name__ == '__main__':
    unittest.main()
