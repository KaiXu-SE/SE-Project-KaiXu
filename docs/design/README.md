# KaiXu 软件设计

本规约以“学生在 Windows 创建任务、安排两个时段，随后在手机上完成任务”为主线。先看数据保存在哪里，再看谁可以修改，最后核对一次提交能改变哪些记录。

| 评审材料 | 关注的问题 |
| --- | --- |
| [D02 重复固定事件](d02-event-exceptions.md) | 单次改期与取消、按原定日期切分、时区迁移、[验收样例 A–I](d02-event-exceptions.md#d02-cases) |
| [构件级详细设计 v1.0](detailed-design.md) | 构件接口、核心算法、事务边界与验证场景 |
| [概要设计规约 v1.0](overview.md) | 三个增量如何衔接，关键用例怎样验收 |
| [体系结构与部署](architecture.md) | 逻辑架构、部署图、网络拓扑与运行节点职责 |
| [数据库设计](database.md) | ER 图、表结构、键与事务约束 · [本地数据模型与升级验收](database.md#local-storage) |
| [接口设计](interfaces.md) · [OpenAPI 3.1](openapi.yaml) | 模块调用、在线请求、异常与重试 |
| [架构决策记录](adr/README.md) | 方案依据、替代方案和代价 |
| [概要设计评审单](overview-review.md) | 对照规约逐项记录问题、决定和复核结果 |
| [详细设计评审单](detailed-design-review.md) | 记录详细设计与部署图的评审结论、补充复核与后续验证 |

Windows 本地导入 ER 图内嵌在[数据库设计](database.md#游客导入与发件箱)中，采用 Mermaid。架构图、[部署图](diagrams/deployment.dot)、ER 图、构件图和类图采用 Graphviz DOT。进入 `docs/design/diagrams/` 后执行 `dot -Tpng architecture.dot -o architecture.png`，其余图按同名方式生成。图中的数据库关系按业务语义标注，字段约束见表结构说明。

[概要设计评审单](overview-review.md)记录了 #79 的起草、修改和批准过程，[详细设计评审单](detailed-design-review.md)汇总了 #84、#86、#88、#90 的批准与合并记录，以及 #92 的定稿依据。详细设计按[关键用例](overview.md)拆分构件，并沿用数据库事务与接口约束。

## 详细设计图源

[构件图](diagrams/components.dot)与[设计类图](diagrams/planning-classes.dot)按上面的 DOT 命令生成。四张顺序图的参与者、消息和分支集中在 [sequences.py](diagrams/sequences.py)。在安装 Pillow 和微软雅黑的 Windows 环境中，从仓库根目录执行 `python docs/design/diagrams/sequences.py` 即可更新预览。

[创建任务](diagrams/create-task.png) · [排期复查](diagrams/schedule-check.png) · [完成与恢复](diagrams/complete-task.png) · [重连与回执](diagrams/sync-retry.png)
