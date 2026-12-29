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
- [首版结构](shared/schemas/com.kaixu.storage.KaiXuDatabase/1.json)由 Room 导出。结构变更时保留旧快照，增加新快照及对应迁移和回归测试。当前没有已发布的旧版数据库，生产构建不包含测试迁移。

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
