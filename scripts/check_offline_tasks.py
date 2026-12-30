"""Compare committed task data at each M1 Windows walkthrough checkpoint."""

import argparse
from contextlib import closing
from datetime import date, timedelta
from pathlib import Path
import sqlite3
import sys


class Mismatch(Exception):
    """Observed data differs from a walkthrough checkpoint."""


def boundary_titles():
    # The final character takes two UTF-16 code units.
    return '  ' + '测' * 119 + '🎓  ', '  ' + '测' * 118 + '🎓  '


def read_tasks(path):
    """Open a fresh read-only connection so each checkpoint sees committed WAL data."""
    path = path.resolve(strict=True)
    if path.parent.parent.name.casefold() == 'accounts':
        raise PermissionError('请选择独立的访客测试库，不能使用账号库')
    uri = path.as_uri() + '?mode=ro'
    with closing(sqlite3.connect(uri, uri=True)) as db:
        db.row_factory = sqlite3.Row
        rows = db.execute("""
            SELECT t.id, t.title, t.description, t.status, t.priority, t.workspace_id,
                   t.deadline_date, t.deadline_at, t.estimated_minutes,
                   t.completed_at, t.local_revision, w.name AS course
              FROM tasks t LEFT JOIN workspaces w
                ON t.workspace_id = w.id AND w.kind = 'COURSE' AND w.status = 'ACTIVE'
             WHERE t.deleted_at IS NULL
        """)
        tasks = {}
        for row in rows:
            if not row['id'] or row['id'] in tasks or not isinstance(row['local_revision'], int):
                raise sqlite3.DataError('任务 ID 或本地修订号无效')
            tasks[row['id']] = dict(row)
        return tasks


def unchanged(case, before, after):
    if before.keys() != after.keys():
        raise Mismatch(f'{case} 任务 ID 集合发生变化（{len(before)} → {len(after)} 条）')
    for key, old in before.items():
        check_fields(case, after[key], old)


def check_fields(case, row, expected):
    changed = [field for field, value in expected.items() if row[field] != value]
    if changed:
        raise Mismatch(f"{case} 任务 {row['id']} 字段不符：{', '.join(changed)}")


def created(case, before, after, **fields):
    added = after.keys() - before.keys()
    if len(added) != 1:
        raise Mismatch(f'{case} 预期新增 1 条，实际新增 {len(added)} 条')
    key = added.pop()
    unchanged(case, before, {i: row for i, row in after.items() if i != key})
    check_fields(case, after[key], dict(status='TODO', completed_at=None, **fields))
    return key


def updated(case, before, after, key, **fields):
    """A single save changes one task and advances its local revision once."""
    if key not in after:
        raise Mismatch(f'{case} 找不到原任务 {key}')
    row = before[key]
    expected = dict(row, local_revision=row['local_revision'] + 1, **fields)
    if fields.get('status') == 'TODO':
        expected['completed_at'] = None
    if fields.get('status') == 'COMPLETED':
        if after[key]['completed_at'] is None:
            raise Mismatch(f'{case} 已完成任务缺少完成时间')
        expected['completed_at'] = after[key]['completed_at']
    unchanged(case, {**before, key: expected}, after)


def verify_restarts(checkpoint, deadline):
    base = checkpoint('A-01', '访客模式下断网，建好「软件工程」课程，记录初始数量')
    first = checkpoint('A-01', '从首页只填「买笔记本」并保存，记录操作步数')
    t1 = created('A-01', base, first, title='买笔记本', workspace_id=None,
                 deadline_date=None, deadline_at=None, estimated_minutes=None)
    print(f'T1 = {t1}')

    second = checkpoint('A-02', '在「软件工程」创建「提交实验报告」，描述填「检查实验数据」，'
                        f'截止日期选 {deadline}，估时 90 分钟，优先级高')
    t2 = created('A-02', first, second, title='提交实验报告', course='软件工程',
                 description='检查实验数据', deadline_date=deadline, deadline_at=None,
                 estimated_minutes=90, priority='HIGH')
    print(f'T2 = {t2}')
    edited = checkpoint('A-02', '从课程页改名为「提交实验报告（终稿）」，从全局列表打开')
    updated('A-02', second, edited, t2, title='提交实验报告（终稿）')

    long_title, valid_title = boundary_titles()
    print(f'121 单元 |{long_title}|\n120 单元 |{valid_title}|')
    cancelled = checkpoint('A-03', '新建时先填描述，依次验证空白和两条标题。核对错误提示与输入保留，最后取消')
    unchanged('A-03', edited, cancelled)

    reopened = checkpoint('A-04', '第一次退出整个进程并重开，核对 T1、T2')
    unchanged('A-04', edited, reopened)
    started = checkpoint('A-04', '将 T2 设为进行中并保存')
    updated('A-04', reopened, started, t2, status='IN_PROGRESS')
    unchanged('A-04', started, checkpoint('A-04', '打开完成确认框，关闭弹窗'))
    done = checkpoint('A-04', '再次打开并确认完成，核对待排池')
    updated('A-04', started, done, t2, status='COMPLETED')

    reopened = checkpoint('A-05', '第二次退出整个进程并重开，找到已完成的 T2')
    unchanged('A-05', done, reopened)
    restored = checkpoint('A-05', '恢复 T2 为待办')
    updated('A-05', reopened, restored, t2, status='TODO')
    final = checkpoint('A-06', '第三次退出整个进程并重开，核对课程筛选与全局列表')
    unchanged('A-06', restored, final)


def verify_retries(checkpoint):
    base = checkpoint('A-07', '切换至独立故障测试库，记录初始数量')
    failed = checkpoint('A-07', '触发「重试实验」创建失败，核对错误提示和输入')
    unchanged('A-07 创建失败', base, failed)
    current = checkpoint('A-07', '解除故障，快速双击重试创建')
    key = created('A-07 重试创建', base, current, title='重试实验', workspace_id=None)
    print(f'故障测试任务 ID = {key}')
    for action, status in [('完成', 'COMPLETED'), ('恢复', 'TODO')]:
        failed = checkpoint('A-07', f'触发{action}提交前失败，核对原状态与提示')
        unchanged(f'A-07 {action}失败', current, failed)
        saved = checkpoint('A-07', f'解除故障，快速双击重试{action}')
        updated(f'A-07 重试{action}', current, saved, key, status=status)
        current = saved
    unchanged('A-07 重启', current, checkpoint('A-07', '退出整个进程并重开，核对重试后的任务'))


def main():
    parser = argparse.ArgumentParser(description='只读核对 Windows 离线任务的 SQLite 记录')
    parser.add_argument('mode', choices=['walk', 'retry'], help='walk 跑 A-01 至 A-06，retry 跑 A-07')
    parser.add_argument('database', type=Path, help='本次测试专用的访客库路径')
    args = parser.parse_args()

    baseline_ids = None

    def checkpoint(case, instruction):
        nonlocal baseline_ids
        print(f'\n{case}  {instruction}', flush=True)
        input('完成后按 Enter 读取测试库，Ctrl+C 中止。')
        rows = read_tasks(args.database)
        if baseline_ids is None:
            baseline_ids = set(rows)
        print(f'有效任务 {len(rows)} 条')
        for key in sorted(rows.keys() - baseline_ids):
            row = rows[key]
            print(f"  {key}  {row['status']}  rev={row['local_revision']}")
        return rows

    try:
        if args.mode == 'walk':
            verify_restarts(checkpoint, (date.today() + timedelta(days=7)).isoformat())
        else:
            verify_retries(checkpoint)
    except Mismatch as error:
        print(f'数据不符：{error}', file=sys.stderr)
        return 1
    except (OSError, sqlite3.Error, EOFError, KeyboardInterrupt) as error:
        print(f'核对中止，检查输入及测试库：{error}', file=sys.stderr)
        return 2
    print('本轮数据库记录一致。请另行核对界面、操作过程与复验记录。')
    return 0


if __name__ == '__main__':
    sys.exit(main())
