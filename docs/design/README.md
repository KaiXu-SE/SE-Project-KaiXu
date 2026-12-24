# KaiXu 概要设计 · 第 6 课评审稿

本次评审以“学生在 Windows 创建任务、安排两个时段，随后在手机上完成任务”为主线。先看数据保存在哪里，再看谁可以修改，最后核对一次提交能改变哪些记录。

| 评审材料 | 关注的问题 |
| --- | --- |
| [概要设计草稿](overview-draft.md) | 三个增量如何衔接，关键用例怎样验收 |
| [体系结构与部署](architecture.md) | 客户端、服务端与外部系统的职责 |
| [数据库设计](database.md) | ER 图、表结构、键与事务约束 |
| [接口设计](interfaces.md) · [OpenAPI 3.1](openapi.yaml) | 模块调用、在线请求、异常与重试 |
| [架构决策记录](adr/README.md) | 方案依据、替代方案和代价 |
| [概要设计评审单](overview-review.md) | 对照规约逐项记录问题、决定和复核结果 |

Windows 本地导入 ER 图内嵌在[数据库设计](database.md#游客导入与发件箱)中，采用 Mermaid。其余图源采用 Graphviz DOT。进入 `docs/design/diagrams/` 后执行 `dot -Tpng architecture.dot -o architecture.png`，其余图按同名方式生成。图中的数据库关系按业务语义标注，字段约束见表结构说明。

本稿待课堂讨论。正式评审时记录日期、参与人、问题、处理结论与签字，并关联设计文档 PR。
