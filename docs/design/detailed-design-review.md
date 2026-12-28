# 开序 KaiXu 详细设计评审单

[构件级详细设计 v1.0](detailed-design.md) · [起草任务 #82](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/82) · [部署图任务 #89](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/89) · [定稿任务 #91](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/91)

## 评审结论与参与记录

2026-12-25，tewrabbit 在 GitHub 上批准了 [PR #84](https://github.com/KaiXu-SE/SE-Project-KaiXu/pull/84)，随后合入 main（[34454af](https://github.com/KaiXu-SE/SE-Project-KaiXu/commit/34454af)）；同日，CAPTCHA-Ma 批准了补充十个业务构件及对外接口图的 [PR #86](https://github.com/KaiXu-SE/SE-Project-KaiXu/pull/86)，随后合入 main（[cc74831](https://github.com/KaiXu-SE/SE-Project-KaiXu/commit/cc74831)）。细化任务构件的 [PR #88](https://github.com/KaiXu-SE/SE-Project-KaiXu/pull/88) 于 2026-12-25 获 [CAPTCHA-Ma 批准](https://github.com/KaiXu-SE/SE-Project-KaiXu/pull/88#pullrequestreview-6505191166)，2026-12-27 合入 main（[b505ad5](https://github.com/KaiXu-SE/SE-Project-KaiXu/commit/b505ad54f2468805d08f1a693cd39cc91355c47e)）。

**评审结论**　详细设计与部署图的四项前置变更均已获非作者批准并合入 main。2026-12-28，2637321927 [批准 #90](https://github.com/KaiXu-SE/SE-Project-KaiXu/pull/90#pullrequestreview-6527180306)，部署图随后合入 [52756f0](https://github.com/KaiXu-SE/SE-Project-KaiXu/commit/52756f0cdc0e08fff76ae66a089cd404d615dbff)。构件契约、事务边界和部署方案未发现未决的阻塞问题。

同日，2637321927 [批准 #92 的 3e719c2](https://github.com/KaiXu-SE/SE-Project-KaiXu/pull/92#pullrequestreview-6527180709)，建议在 #90 合入后补齐评审记录与版本信息。本次 v1.0 修订落实该意见。[#92](https://github.com/KaiXu-SE/SE-Project-KaiXu/pull/92) 的修订稿经非作者复核并合入 main 后，作为编码与测试基线。

| 日期 | 参与人及角色 | 工作与确认依据 |
| --- | --- | --- |
| 2026-12-25 | CAPTCHA-Ma（Git 提交署名 POII09），起草人 / 评审人 | [起草构件级详细设计与核心业务实现方案](https://github.com/KaiXu-SE/SE-Project-KaiXu/commit/c39b2ab)，提交 #84；随后分别[批准 #86](https://github.com/KaiXu-SE/SE-Project-KaiXu/pull/86#pullrequestreview-6504983543) 与[批准 #88](https://github.com/KaiXu-SE/SE-Project-KaiXu/pull/88#pullrequestreview-6505191166)。 |
| 2026-12-25 | tewrabbit，评审人 / 补充起草人 | [批准 #84](https://github.com/KaiXu-SE/SE-Project-KaiXu/pull/84#pullrequestreview-6504350878)；在 [fe42bce](https://github.com/KaiXu-SE/SE-Project-KaiXu/commit/fe42bce)（#86）补充十个业务构件及接口图，并在 [251f56f](https://github.com/KaiXu-SE/SE-Project-KaiXu/commit/251f56f)（#88）细化任务构件职责、接口输入输出与创建读取逻辑。 |
| 2026-12-27 | CAPTCHA-Ma（Git 提交署名 POII09），部署图与定稿起草人 | 在 [8642e1d](https://github.com/KaiXu-SE/SE-Project-KaiXu/commit/8642e1d)（#90）补齐系统部署图与网络拓扑说明，并按 #91 整理本评审单与详细设计评审稿索引。 |
| 2026-12-27 | CNnx686，评审意见与修订 | [复核 #92](https://github.com/KaiXu-SE/SE-Project-KaiXu/pull/92#pullrequestreview-6521576084)，核对 #88 的批准与合并记录、#90 的待审状态，区分访客库与账号库的失败回滚场景。 |
| 2026-12-28 | 2637321927，非作者评审人 | [批准部署图 9ecc991](https://github.com/KaiXu-SE/SE-Project-KaiXu/pull/90#pullrequestreview-6527180306)，确认日志与迁移条件修订。[批准评审稿 3e719c2](https://github.com/KaiXu-SE/SE-Project-KaiXu/pull/92#pullrequestreview-6527180709)，确认两阶段回滚验证并提出定稿补录要求。 |

## 补充与复核

| 需求或任务 | 原缺口 | 修订结果与核对位置 |
| --- | --- | --- |
| 构件接口全景（#82） | 构件总图聚焦客户端与服务端分层调用链，缺少十个业务构件各自对外接口的集中视图。 | [PR #86](https://github.com/KaiXu-SE/SE-Project-KaiXu/pull/86) 在[构件与调用边界](detailed-design.md#1-构件与调用边界)补充 `component-interfaces.drawio` 与预览图，与调用契约表及需求编号逐一对应。 |
| FR-T01、FR-T02、FR-T04 | 任务类图与顺序图前缺少任务构件职责、输入输出表及重复提交与版本校验的逐步说明。 | [PR #88](https://github.com/KaiXu-SE/SE-Project-KaiXu/pull/88) 补齐任务构件职责、接口 I/O、重复点击合并、账号模式 `OutboxDao` 同事务写入及 `updateIfVersion` 冲突复核逻辑（[已合入 main](https://github.com/KaiXu-SE/SE-Project-KaiXu/commit/b505ad54f2468805d08f1a693cd39cc91355c47e)）。 |
| 部署图与日志（#89） | 缺少独立部署图，初版只说明应用访问日志的处理。 | [#90](https://github.com/KaiXu-SE/SE-Project-KaiXu/pull/90) 补充[部署拓扑与网络边界](architecture.md)。按[评审意见](https://github.com/KaiXu-SE/SE-Project-KaiXu/pull/90#pullrequestreview-6521576093)增加代理与应用访问、错误日志的模拟票据检查，覆盖下载成功和拒绝访问。 |
| 附件存储（ADR-006） | 图中将容量预警写成直接迁移。 | [部署图修订](https://github.com/KaiXu-SE/SE-Project-KaiXu/commit/9ecc991)与正文统一为正文累计达到 5 GB 或数据盘余量低于 20% 时评估迁移。 |
| 事务回滚与定稿（#91） | M1 访客库用例误用了账号发件箱，前置 PR 状态需要更新。 | 按[首次复核](https://github.com/KaiXu-SE/SE-Project-KaiXu/pull/92#pullrequestreview-6521576084)分开 M1 本地写入失败和 M2 发件箱写入失败。按[后续意见](https://github.com/KaiXu-SE/SE-Project-KaiXu/pull/92#pullrequestreview-6527180709)补录 #90 合并依据、版本及修订历史。 |

## 十个构件的核对结果

对照 [SRS](../requirements/srs.md)、[需求追溯矩阵](../requirements/traceability-matrix.md)、[概要设计](overview.md)和 [ADR-001 至 ADR-007](adr/README.md)，按[调用契约](detailed-design.md#调用契约与追溯)核对下列约束。节号指详细设计正文。

| 构件与需求 | 章节 | 核对结果 |
| --- | --- | --- |
| 工作区 FR-W01–06 | §5 | 归档隐藏默认列表项，恢复复用原关系，不改变关联项目状态。 |
| 任务 FR-T01、02、04 | §2、§4 | 创建重试复用任务 ID，完成与本人时段变更共同提交，恢复不重建取消段。 |
| 日程 FR-S01–08、11 | §3 | 保存前按所有者复查冲突，重叠与超期分别确认。 |
| 资料 FR-R01–06 | §5 | 引用须同工作区，上传中断保留旧版，恢复历史附件生成新版本。 |
| 身份 FR-X01–02 | §6 | 换号关闭旧库与订阅，按会话代次隔离迟到回调。 |
| 协作 FR-C01–11 | §5、§6 | 交接双方角色共同提交，确认撤权后仅保留个人时段起止与本人备注。 |
| 同步 FR-X03–06 | §6 | 按操作号核对回执，仅 `APPLIED` 确认成功。权限查询超时暂停共享操作。 |
| 来源 FR-I01–08 | §7 | 先生成候选，确认时复核候选与目标版本。 |
| 排程 FR-S09–10 | §7 | 在快照上生成草案，接受前复查冲突，取消不改正式日程。 |
| 专注 FR-X07 | §7 | 按有效在线时长结算，重复结束返回原结果，任务状态与剩余估时不变。 |

## 定稿核对与后续验证

| 材料 | 设计结论 | 实现阶段验证 |
| --- | --- | --- |
| [构件与调用边界](detailed-design.md#1-构件与调用边界)及接口图 | 明确十个业务构件契约与依赖；Windows 游客/账号分库读写，Android 仅在线访问并在断网时收起业务视图。 | M1 验证桌面访客离线读写与重启；M2 验证账号切换清理与 Android 断网重连重读。 |
| [创建与读取、日程与完成事务](detailed-design.md#2-创建与读取任务) | 首次提交分配固定 ID 并合并重复点击；冲突检查按所有者串行复查并分离重叠与超期确认；完成事务以单次时钟截短执行中时段并按策略处理未来时段，失败全量回滚。 | M1 在访客库注入本地任务写入失败，确认未新增任务且保留输入供重试。访客库不写发件箱。另核对 120/121 个 UTF-16 单元的标题边界、冲突版本变化重查、14:35 截短及恢复不重建已取消时段。 |
| [登录、导入与同步](detailed-design.md#6-登录导入与同步) | 游客导入按依赖顺序分批（每批至多 100 条）本地提交并独立累计服务端回执；重连先调 `/sync/scopes`，超时暂停、明确撤权才清理受限数据并保留脱链个人时段。 | M2 在账号库注入发件箱写入失败，确认账号任务与发件箱写入在同一事务中回滚，两表均无新增记录。另验证 250 条分批中断续传、丢响应按原操作号查回执、旧版本冲突比较及撤权后旧会话拒访。 |
| [来源、排程与在线专注](detailed-design.md#7-来源排程与专注) | 来源适配器只产出候选，按候选版本与目标版本双校验写入；排程草案在快照副本生成、接受前复检；专注按有效片段结算，达标条件为 `有效秒数 × 10 ≥ 目标分钟数 × 60 × 7`。 | M3 验证 Canvas 重复拉取去重、附件上传中断保留旧版与恢复生成新版、草案新增会议拦截及 20 分钟目标 13/14 分钟边界。 |
| [体系结构与部署](architecture.md) | 公网仅暴露 Nginx `:443`（TLS 终止与 gzip），`kaixu-api:8000`、PostgreSQL `:5432`、Redis `:6379` 与 `kaixu-worker` 收敛于 Docker 私有内网；附件正文默认存 PostgreSQL，按 ADR-006 预留迁移。 | M2 起验证容器编排、`/api/v1/readyz` 就绪检查、内网端口隔离及部署后冒烟与回退演练。 |

上述核对限于构件规约、算法逻辑与部署拓扑约束。运行时并发、SQLite/PostgreSQL 事务回滚、网络故障恢复及性能指标由后续开发与测试阶段验证。
