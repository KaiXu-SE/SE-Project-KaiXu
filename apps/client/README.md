# 开序 Windows 客户端

首次启动进入访客空间。输入标题并按回车或点击“添加任务”，保存成功后列表显示新任务。关闭程序再打开，原任务仍在本机。启动和保存均不需要账号、服务端或网络。

## 构建与运行

在 Windows x64 安装 JDK 21，将 `JAVA_HOME` 指向 JDK 根目录。在本目录用 PowerShell 执行以下命令，无需 Android SDK 或单独安装 Gradle。

```powershell
.\gradlew.bat build
.\gradlew.bat :desktopApp:run
```

首次构建需要下载 Gradle 和依赖。缓存齐备后可使用 `.\gradlew.bat --offline build`。Gradle Wrapper 由 [Gradle 8.13](https://gradle.org/releases/) 生成，遵循 [Apache License 2.0](gradle/wrapper/LICENSE)，发行包校验值见 [Wrapper 配置](gradle/wrapper/gradle-wrapper.properties)。

| 命令 | 输出 |
| --- | --- |
| `.\gradlew.bat :desktopApp:createDistributable` | `desktopApp/build/compose/binaries/main/app/KaiXu/`，保留整个目录运行 KaiXu.exe |
| `.\gradlew.bat :desktopApp:packageMsi` | `desktopApp/build/compose/binaries/main/msi/` 下的 Windows 安装包 |

打包首次可能下载 WiX。应用携带运行时和 SQLite，目标机器无需另装 JDK 或数据库。

## 数据与故障处理

桌面入口通过 `AppGraph` 打开访客库。共享模块定义实体和 DAO，JVM 实现负责路径、连接与生命周期。任务使用本机生成的 UUID，保存时不写同步队列。数据库位置与安装路径和启动目录无关。

- 默认使用 `%LOCALAPPDATA%\KaiXu\local\kaixu.db`。环境变量缺失或为空白时使用用户主目录的 `.local/share/KaiXu/local/kaixu.db`。
- 建库或校验失败时检查目录权限、磁盘空间及应用版本。保留原库及同目录的 WAL、SHM 文件，修复后点击“重试”。不要删除数据文件或用低版本强行覆盖。
- [首版结构](shared/schemas/com.kaixu.storage.KaiXuDatabase/1.json)由 Room 导出。结构变更时保留旧快照，增加新快照及对应迁移和回归测试。[v2 结构](shared/schemas/com.kaixu.storage.KaiXuDatabase/2.json)新增周期事件的系列时区。首次打开 v1 访客库时，程序在同目录的 `kaixu.db.v1-<UUID>` 下保留快照 `guest-v1.db`，升级副本并校验后才替换。旧版程序无法读取已升级的库。

同机测试多个构建时，可以给当前 PowerShell 会话指定独立数据根目录。以下示例写入 `%LOCALAPPDATA%\KaiXu-Dev\local\kaixu.db`。重启测试应沿用同一路径。已有开发库结构不匹配时，请保留原文件并另选空目录。

```powershell
$env:KAIXU_DATA_ROOT = Join-Path $env:LOCALAPPDATA 'KaiXu-Dev'
.\gradlew.bat :desktopApp:run
```

## 时段与任务阶段

任务的 `stages_json` 保存阶段、目标、前置阶段标识和步骤。访客时段通过 `work_session_milestones` 记录有序的阶段和步骤引用。调用 `bindGuestTargets` 时，传入时段 ID、完整的目标列表和更新时间。DAO 根据时段查找所属任务，校验引用后在同一事务内更新时段和关联表。

仅关联一个阶段时，`work_sessions.stage_id` 保存该阶段 ID。没有阶段或有多个阶段时该列为空，读取完整关联应调用 `forSession`。清空列表会解除全部关联，保留时段和任务。

## 回归验证

```powershell
.\gradlew.bat :shared:jvmTest :desktopApp:test --rerun-tasks
```

| 场景 | 断言 |
| --- | --- |
| GuestStoreTest | 空目录建库、14 张业务表、主键和字段读回、无补传操作。标题去除两端空白后按 UTF-16 计 1–120 个代码单元。非法标题、重复 ID、路径冲突及文件损坏均不覆盖原记录 |
| MilestoneTest | 检查阶段与步骤绑定的顺序、重启读回、单阶段字段和解除关联。拒绝重复及跨任务引用，插入失败时回滚原时段与全部关联 |
| UpgradeTest | 在测试库中增加探针表触发真实 Room 迁移，核对课程、任务、阶段、时段、资料和估时。模拟迁移事务中断后，原库仍可读写。较旧客户端拒绝降级 |
| RestartTest | 使用临时用户目录，分别在独立 JVM 中写入与读取，逐项比较路径和记录。另一个目录首次打开为空 |

报告位于 `shared/build/reports/tests/jvmTest/index.html` 和 `desktopApp/build/reports/tests/test/index.html`。

### Windows 离线验收

1. 在新的 Windows 测试用户下安装 MSI，断网后首次启动，确认进入空的访客空间。
2. 新建标题为“整理实验记录”的任务。待列表显示该项后关闭窗口，确认进程完全退出。
3. 在仍然断网的情况下重新打开，确认任务只出现一次。需要核对原始字段时，在两次退出后分别用只读 SQLite 工具执行下列查询，比较数据库路径、ID、标题、创建时间和同步状态。

```sql
PRAGMA database_list;
SELECT id, title, created_at, sync_state FROM tasks WHERE title = '整理实验记录';
SELECT COUNT(*) FROM sync_outbox;
```

两次结果应来自同一文件，任务字段一致，状态为 `LOCAL_ONLY`，待同步操作数为 0。

## 固定事件与排期联调

[T09 #118](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/118) 使用 [D02 样例](../../docs/design/d02-event-exceptions.md#d02-cases)的日期和时间。请用独立的测试目录，重启时沿用同一路径。访客模式下，桌面端在启动时读取系统时区。旧系列若缺少时区依据，先在“固定事件”页核对原时区。选择“稍后核对”会保留记录，在确认前暂停该系列的展开和提醒。

1. 切到“固定事件”，用“前一天”和“后一天”选到 2026-12-28。创建每周一 08:00–09:00 的数学课，重复至 2027-01-31，提前 10 分钟提醒。已有工作区时可点击工作区名称切换筛选。无工作区时可直接创建独立事件。
2. 点击首节课的“改期”，切换到 1 月 5 日，输入 10:00–11:00，保存本次改期。切换日、周视图，核对 12 月 28 日已释放，1 月 4 日仍上课，5 日仅显示一次。时间框也接受 `9`、`009`、`9:00` 和中文冒号，越界输入仍需修正。
3. 在“任务”里新建任务，点击“排期”。分别尝试 5 日 11:00–12:00 和 10:30–11:30。前者与课次相接，后者应列出数学课。每次使用独立样例，以免另一个工作时段也造成冲突。
4. 回到日程，取消 5 日的课次并重启。核对原日期和改后日期都没有该课次，再次安排原重叠时段，应不再提示与该课次重叠。
5. 另建一组数据，先把 11 日的课提前至 3 日，再取消 18 日的课。选择 4 日的课，勾选“本次及后续课次一起调整时间”，修改后保存。应按原定日期列出 11 日的改期和 18 日的取消，原系列保持不变。

在客户端目录运行 `.\gradlew.bat :shared:jvmTest :desktopApp:test`。重点查看 `GuestCalendarTest`、`SeriesMigrationTest`、`ScheduleTest` 和 `FixedEventRemindersTest`。测试使用临时库和模拟时钟，桌面提醒需在实际触发时刻前打开程序核对。
