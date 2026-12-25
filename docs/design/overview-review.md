# 开序 KaiXu 概要设计评审单

[概要设计规约 v1.0](overview.md) · [起草任务 #75](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/75) · [定稿任务 #80](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/80)

## 评审结论与参与记录

2026-12-24，CNnx686 在 GitHub 上批准了 [PR #79](https://github.com/KaiXu-SE/SE-Project-KaiXu/pull/79)，随后合入 main（[877448a](https://github.com/KaiXu-SE/SE-Project-KaiXu/commit/877448a)）。三项评审意见均已落实到设计文档。以下链接记录起草与电子确认，批准范围为 #79，#80 的增补随定稿 PR 另行复核。

| 日期 | 参与人及角色 | 工作与确认依据 |
| --- | --- | --- |
| 2026-12-18 至 12-24 | CAPTCHA-Ma（Git 提交署名 POII09），起草人 | [起草总体方案](https://github.com/KaiXu-SE/SE-Project-KaiXu/commit/1eceeeb)，组织架构、数据、接口和 ADR，随后[补充游客导入、附件存储与评审单](https://github.com/KaiXu-SE/SE-Project-KaiXu/commit/e0f41d0)，提交 #79。 |
| 2026-12-24 | CNnx686，评审及修订 | 对照 SRS 和顺序图[提出三项意见](https://github.com/KaiXu-SE/SE-Project-KaiXu/pull/79#pullrequestreview-6490084737)，在 [df8c9f3](https://github.com/KaiXu-SE/SE-Project-KaiXu/commit/df8c9f3) 补齐写入条件，随后[批准 #79](https://github.com/KaiXu-SE/SE-Project-KaiXu/pull/79#pullrequestreview-6495406338)。 |

## 问题与复核

| 需求 | 原问题 | 修订结果与核对位置 |
| --- | --- | --- |
| FR-I03 | 核对候选后，另一端可能已修改目标任务。 | [候选确认](interfaces.md)要求更新时同时提交目标 ID 和版本。[写入事务](database.md)核对候选和目标，任一不符都保留输入并重新比较。 |
| FR-S05、FR-S06 | 仅超期时无法用重叠确认表示用户选择。 | [排期接口](interfaces.md)分别接收 confirmedOverlaps 和 confirmedDeadline。保存时复查，新增重叠需再次确认，保留超期时段不改变截止项。 |
| NFR-R03 | 省略版本时无法区分首次填写和更新。 | [Estimate](openapi.yaml)要求显式提交 baseVersion。首次填写传 null，修改或清空须匹配本人版本。清空保留记录并递增版本，同一版本的第二次独立写入返回 409。 |

## 定稿核对与后续验证

| 材料 | 设计结论 | 实现阶段验证 |
| --- | --- | --- |
| [体系结构](architecture.md)与 [ADR-001～005](adr/README.md) | Windows 按账号分库，Android 在线访问。重连先核权限，再补传、拉取。 | 切换账号、撤权重连及丢失回执后重试。 |
| [数据库](database.md)与[接口](interfaces.md) | 分开保存本人估时与共享任务。移除成员仅影响本人，删除任务影响全部关联成员。 | 先移除 B 再删除任务，核对 A、B 的时段和私人备注。 |
| ADR-006 附件存储 | 正文与版本同库提交，迁移核验后切换读取位置。 | 按部署容量复核预警值，验证失败回退和旧版下载。 |
| ADR-007 游客导入 | 本地保存清单与进度，服务端按操作号复用回执。 | 中断后重启，验证已确认项不重复导入，切换账号不串库。 |

上述核对限于规约和接口约束。运行时并发、数据库回滚和客户端恢复由后续开发测试验证。
