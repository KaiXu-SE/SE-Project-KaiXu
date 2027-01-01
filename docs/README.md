# 文档目录索引

本目录按软件工程课程阶段存放项目文档与过程记录。

## 目录结构

| 路径 | 存放内容 | 当前状态 |
| --- | --- | --- |
| `docs/governance/` | 项目章程、过程模型选型、团队分工与协作制度 | 已建立 |
| `docs/requirements/` | 调研计划、访谈记录、竞品分析、调研报告、用户故事、SRS 与追溯矩阵 | [SRS v1.0 已发布](https://github.com/KaiXu-SE/SE-Project-KaiXu/releases/tag/srs-v1.0)，需求追溯矩阵 v1 已定稿 |
| `docs/models/` | 需求分析模型与图源文件（用例图、类图、状态图、顺序图等） | 第 4 课定稿包含 18 张图和 25 张分析类 CRC 卡。后续变更的补充图与走查见[分析模型索引](models/analysis-draft.md#图源与预览) |
| [`docs/design/`](design/README.md) | 概要设计、详细设计、部署图、数据库、接口契约、ADR 与评审单 | 概要与详细设计 v1.0 |
| [`docs/planning/`](planning/iteration-plan.md) | 开发迭代计划、任务分工与里程碑验收标准 | #83 组内评审稿，2026-12-25 至 2027-01-07 |
| [`docs/testing/`](testing/m1-offline-tasks.md) | 测试计划、测试用例与测试报告 | M1 Windows 离线任务验收步骤及核对工具 |
| [`docs/iterations/`](iterations/m1-a.md) | 迭代计划、回顾报告与会议/课堂反馈记录 | M1 A 轮离线任务验证记录，待实测 |
| `docs/ai/` | AI 使用台账、开发问题与 AI 使用实践记录目录及期末《AI 使用报告》 | 持续维护 |

## 当前已建文档

### 团队与治理

- [KaiXu 项目章程](governance/project-charter.md)
- [KaiXu 软件开发过程模型选型](governance/process-model.md)
- [团队成员与角色分工](governance/team.md)
- [开发迭代计划与里程碑验收标准（评审稿）](planning/iteration-plan.md)
- [开发任务分解（T01–T42）](planning/development-backlog.md)
- [需求与设计变更登记表（D01–D12）](planning/change-register.md)

### 需求调研与分析
- [调研计划表](requirements/research-plan.md)
- [用户访谈记录](requirements/interviews.md)
- [竞品分析](requirements/competitive-analysis.md)
- [需求调研报告](requirements/research-report.md)
- [用户故事清单](requirements/user-stories.md)
- [软件需求规格说明书（SRS）](requirements/srs.md)
- [需求追溯矩阵 v1](requirements/traceability-matrix.md)
- [需求评审方案](requirements/review-proposals.md)
- [用例图与关键场景](models/use-cases.md)
- [KaiXu 分析模型](models/analysis-draft.md)
- [KaiXu 分析类 CRC 卡](models/crc-cards.md#crc-卡索引)

### 概要与详细设计

- [概要设计规约 v1.0](design/overview.md) · [概要设计评审单](design/overview-review.md)
- [构件级详细设计 v1.0](design/detailed-design.md) · [详细设计评审单](design/detailed-design-review.md)
- [体系结构与部署](design/architecture.md) · [数据库设计与 ER 图](design/database.md)
- [D02 重复固定事件规则与验收样例](design/d02-event-exceptions.md)
- [接口设计](design/interfaces.md) · [OpenAPI 契约](design/openapi.yaml)
- [架构决策记录](design/adr/README.md)

### AI 使用记录

- [AI 使用台账](ai/usage-log.md)
- [开发问题与 AI 使用实践记录目录](ai/dev-logs/README.md)
- [个人记录模板](ai/dev-logs/_template.md)
