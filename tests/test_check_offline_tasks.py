"""Exercise the offline walkthrough against disposable SQLite databases."""

from contextlib import closing, redirect_stdout
from io import StringIO
from pathlib import Path
import sqlite3
import subprocess
import sys
import tempfile
import unittest

from scripts.check_offline_tasks import (
    Mismatch, boundary_titles, read_tasks, verify_restarts, verify_retries,
)


SCHEMA = """
CREATE TABLE workspaces (id TEXT PRIMARY KEY, name TEXT, kind TEXT, status TEXT);
CREATE TABLE tasks (
    id TEXT PRIMARY KEY, workspace_id TEXT, title TEXT, description TEXT,
    status TEXT DEFAULT 'TODO', priority TEXT DEFAULT 'NORMAL', estimated_minutes INTEGER,
    deadline_date TEXT, deadline_at INTEGER, completed_at INTEGER, deleted_at INTEGER,
    local_revision INTEGER DEFAULT 1
);
INSERT INTO workspaces VALUES ('se', '软件工程', 'COURSE', 'ACTIVE');
INSERT INTO tasks (id, title) VALUES ('old', '已有记录');
INSERT INTO tasks (id, title, deleted_at) VALUES ('gone', '已删除', 1);
"""
CREATE = "INSERT INTO tasks (id, title) VALUES ('one', '买笔记本');"
COURSE = """
INSERT INTO tasks (id, title, description, workspace_id, deadline_date, estimated_minutes, priority)
VALUES ('two', '提交实验报告', '检查实验数据', 'se', '2030-05-21', 90, 'HIGH');
"""
EDIT = "UPDATE tasks SET title='提交实验报告（终稿）', local_revision=2 WHERE id='two';"
START = "UPDATE tasks SET status='IN_PROGRESS', local_revision=3 WHERE id='two';"
FINISH = """UPDATE tasks SET status='COMPLETED', completed_at=100,
             local_revision=local_revision+1 WHERE id='two';"""
RESTORE = """UPDATE tasks SET status='TODO', completed_at=NULL,
              local_revision=local_revision+1 WHERE id='two';"""
# Initial state, creation, edit, cancel, then three separate reopenings.
WALK = ['', CREATE, COURSE, EDIT, '', '', START, '', FINISH, '', RESTORE, '']
RETRY_CREATE = "INSERT INTO tasks (id,title) VALUES ('two','重试实验');"
# Model each failed commit with a real rollback in the disposable test database.
RETRY = [
    '',
    f'BEGIN; {RETRY_CREATE} ROLLBACK;', RETRY_CREATE,
    f'BEGIN; {FINISH} ROLLBACK;', FINISH,
    f'BEGIN; {RESTORE} ROLLBACK;', RESTORE,
    '',
]


class OfflineTests(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.db = Path(temp.name) / '访客 #1.db'
        self.write(SCHEMA)

    def write(self, sql):
        with closing(sqlite3.connect(self.db)) as db:
            db.executescript(sql)

    def replay(self, steps, verify=verify_restarts):
        actions = iter(steps)

        def checkpoint(case, instruction):
            self.write(next(actions))
            return read_tasks(self.db)

        with redirect_stdout(StringIO()):
            if verify is verify_restarts:
                verify(checkpoint, '2030-05-21')
            else:
                verify(checkpoint)
        self.assertIsNone(next(actions, None))

    def test_title_samples_count_utf16_after_trimming(self):
        rejected, accepted = boundary_titles()
        self.assertEqual(121, len(rejected.strip().encode('utf-16-le')) // 2)
        self.assertEqual(120, len(accepted.strip().encode('utf-16-le')) // 2)
        self.assertNotEqual(accepted, accepted.strip())
        self.assertLess(len(accepted.strip()), 120)

    def test_read_excludes_soft_deletes_and_preserves_file(self):
        before = self.db.read_bytes()
        self.assertEqual({'old'}, set(read_tasks(self.db)))
        self.assertEqual(before, self.db.read_bytes())

    def test_wrong_path_does_not_create_database(self):
        missing = self.db.with_name('missing.db')
        with self.assertRaises((sqlite3.Error, FileNotFoundError)):
            read_tasks(missing)
        self.assertFalse(missing.exists())

    def test_account_database_is_rejected(self):
        account = self.db.parent / 'KaiXu' / 'accounts' / 'account-a' / 'kaixu.db'
        account.parent.mkdir(parents=True)
        account.write_bytes(self.db.read_bytes())
        with self.assertRaises(PermissionError):
            read_tasks(account)

    def test_wal_reader_observes_commits_but_not_inflight_writes(self):
        with closing(sqlite3.connect(self.db)) as writer:
            writer.execute('PRAGMA journal_mode=WAL')
            writer.execute(CREATE)
            self.assertNotIn('one', read_tasks(self.db))
            writer.commit()
            self.assertIn('one', read_tasks(self.db))

    def test_cli_distinguishes_mismatch_and_interruption(self):
        script = Path(__file__).resolve().parents[1] / 'scripts' / 'check_offline_tasks.py'
        for keys, code in [('', 2), ('\n\n', 1)]:
            with self.subTest(keys=keys):
                result = subprocess.run(
                    [sys.executable, '-X', 'utf8', str(script), 'walk', str(self.db)],
                    input=keys, capture_output=True, text=True, encoding='utf-8',
                )
                self.assertEqual(code, result.returncode, result.stderr)
                self.assertNotIn('已有记录', result.stdout + result.stderr)

    def test_invalid_revision_stops_the_walkthrough(self):
        self.write("UPDATE tasks SET local_revision=NULL WHERE id='old';")
        with self.assertRaises(sqlite3.DataError):
            read_tasks(self.db)

    def test_three_restarts_with_existing_records(self):
        self.replay(WALK)

    def test_different_course_with_identical_title_is_rejected(self):
        self.write("UPDATE workspaces SET kind='PROJECT' WHERE id='se';")
        with self.assertRaisesRegex(Mismatch, 'A-02'):
            self.replay(WALK)

    def test_cancel_must_not_create_a_record(self):
        steps = WALK.copy()
        steps[4] = "INSERT INTO tasks (id, title) VALUES ('extra', '取消');"
        with self.assertRaisesRegex(Mismatch, 'A-03'):
            self.replay(steps)

    def test_replaced_id_even_with_same_title_and_count(self):
        steps = WALK.copy()
        steps[5] = "UPDATE tasks SET id='replacement' WHERE id='one';"
        with self.assertRaisesRegex(Mismatch, 'A-04'):
            self.replay(steps)

    def test_dismissing_confirmation_must_not_complete_task(self):
        steps = WALK.copy()
        steps[7] = FINISH
        with self.assertRaisesRegex(Mismatch, 'A-04'):
            self.replay(steps)

    def test_completion_does_not_survive_restart(self):
        steps = WALK.copy()
        steps[9] = RESTORE
        with self.assertRaisesRegex(Mismatch, 'A-05'):
            self.replay(steps)

    def test_restoring_must_not_clear_deadline(self):
        steps = WALK.copy()
        steps[10] += "UPDATE tasks SET deadline_date=NULL WHERE id='two';"
        with self.assertRaisesRegex(Mismatch, 'A-05'):
            self.replay(steps)

    def test_course_change_on_last_restart(self):
        steps = WALK.copy()
        steps[11] = "UPDATE tasks SET workspace_id=NULL WHERE id='two';"
        with self.assertRaisesRegex(Mismatch, 'A-06'):
            self.replay(steps)

    def test_failed_writes_then_single_success(self):
        self.replay(RETRY, verify_retries)

    def test_failure_must_leave_revision_unchanged(self):
        steps = RETRY.copy()
        steps[3] = "UPDATE tasks SET local_revision=2 WHERE id='two';"
        with self.assertRaisesRegex(Mismatch, 'A-07'):
            self.replay(steps, verify_retries)

    def test_double_create_is_not_a_single_retry(self):
        steps = RETRY.copy()
        steps[2] += "INSERT INTO tasks (id,title) VALUES ('copy','重试实验');"
        with self.assertRaisesRegex(Mismatch, 'A-07'):
            self.replay(steps, verify_retries)

    def test_lost_retry_after_reopening_is_detected(self):
        steps = RETRY.copy()
        steps[7] = FINISH
        with self.assertRaisesRegex(Mismatch, 'A-07'):
            self.replay(steps, verify_retries)

    def test_double_restore_detected_even_with_correct_final_status(self):
        steps = RETRY.copy()
        steps[6] += RESTORE
        with self.assertRaisesRegex(Mismatch, 'A-07'):
            self.replay(steps, verify_retries)
