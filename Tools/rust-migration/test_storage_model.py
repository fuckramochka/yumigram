import unittest

from storage_model import Db, apply_async_result, transaction


class StorageModelTest(unittest.TestCase):
    def test_crash_before_commit_keeps_old_snapshot(self):
        db = Db(4, {10: "old"})
        after = transaction(db, 10, "new", crash_before_commit=True)
        self.assertEqual(after, Db(4, {10: "old"}))

    def test_commit_then_lost_ack_retry_same_value_is_idempotent(self):
        db = Db(4, {10: "old"})
        once = transaction(db, 10, "new", crash_before_commit=False)
        twice = transaction(once, 10, "new", crash_before_commit=False)
        self.assertEqual(twice.rows[10], "new")

    def test_stale_account_generation_is_rejected(self):
        self.assertFalse(apply_async_result("account-B", 8, "account-A", 7))

    def test_matching_owner_generation_is_accepted(self):
        self.assertTrue(apply_async_result("account-A", 7, "account-A", 7))


if __name__ == "__main__":
    unittest.main()
