# KaiXu 开发任务分解

**2026-12-31 评审稿** · [原迭代计划](iteration-plan.md) · [变更登记表](change-register.md) · [需求追溯矩阵](../requirements/traceability-matrix.md)

[原计划第 2 节](iteration-plan.md#2-六轮迭代与开发-issue-清单)按 A–F 六轮列出 29 项交付安排。本表将实现、联调、测试和发布拆成 42 项可分别跟踪的工作。沿用原日历与验收条件。表内分解供组内复核，原计划保留当时的估算，按任务实际认领及评审结果更新本表。

| 目标版本 | 迭代与任务 | 发布核对 |
| --- | --- | --- |
| [M1](https://github.com/KaiXu-SE/SE-Project-KaiXu/milestone/1) · 13 项 | [A 轮](#round-a) T01–T07、[B 轮](#round-b) T08–T13 | [T13](#t13) · Windows 安装包与离线验收 |
| [M2](https://github.com/KaiXu-SE/SE-Project-KaiXu/milestone/2) · 15 项 | [C 轮](#round-c) T14–T19、[D 轮](#round-d) T20–T28 | [T28](#t28) · 双端同步、权限与服务部署 |
| [M3](https://github.com/KaiXu-SE/SE-Project-KaiXu/milestone/3) · 14 项 | [E 轮](#round-e) T29–T33、T41–T42，[F 轮](#round-f) T34–T40 | [T40](#t40) · 全量回归、发布与回退 |

## 读表与建单

- **原计划**标明对应的交付项。例如 D2 是第 D 轮第 2 项，[D02](change-register.md#d02) 是周期事件变更，[T02](#t02) 是桌面启动任务，[#99](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/99) 是 T02 的 GitHub Issue。D、T 均保留前导零，后续按各自序列追加。
- **变更前置**列出建单前应核对的决定。涉及已确认基线时，按评审结果修订相关文档、故事与验收条件，关联已合入的文档 PR。部分批准或延期需调整任务范围。发布和回归任务逐项核对变更处理结果，不要求所有候选方案均获采纳。
- **联调依赖**列出验证时需要的其他成果。已有接口约定时可并行开发。**主责**参考[组件分工](../governance/components-and-dependencies.md)拟定，实际认领以 Issue 为准。优先级沿用原计划。联调和发布等跨模块任务按主要验收场景归类。
- **GitHub** 列用「—」表示尚未匹配到实施单。其他列的「—」表示无此项依赖。每个编号先查重再建单，标题用 `[任务] [Txx] 动作与对象`，正文写明需求、用例、验收标准及前置事项。创建后回填真实编号，分支和 PR 引用 GitHub 编号。

**走查示例**　B2 的固定事件功能由 [T09](#t09) 处理课次，[T10](#t10) 统一入口。查看故事 [#18](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/18) 和 [UC-05](../requirements/srs.md#uc-05-管理固定事件和查看日程)，核对 [D01](change-register.md#d01)、[D02](change-register.md#d02) 的结论。联调时依赖 [T02](#t02) 的访客库与 [T04](#t04) 的课程筛选。将一节课跨周改期再取消，检查日程、冲突及提醒，结果交给 [T13](#t13) 验收。

<a name="round-a"></a>

## M1 · A 轮 · Windows 离线任务

[查看原计划](iteration-plan.md#plan-a)　在同一构建上完成创建、查看、完成、恢复与重启复验。将 [A 轮实测](../iterations/m1-a.md)与失败复现步骤交给下一轮。

| 实施任务 | 原计划 | 主责 / 优先级 | 变更前置 | 联调依赖 | 关联用例 | GitHub |
| --- | --- | --- | --- | --- | --- | --- |
| <a name="t01"></a>**T01** 核定组件边界、依赖版本与使用许可 | A1、A6 | CAPTCHA-Ma / P0 | — | — | [组件规范](../governance/components-and-dependencies.md) | [#98](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/98) 已关闭，[#105](https://github.com/KaiXu-SE/SE-Project-KaiXu/pull/105) 已合入 |
| <a name="t02"></a>**T02** 支持 Windows 首次离线启动与访客库持久化 | A1 | CAPTCHA-Ma / P0 | [D01](change-register.md#d01) | [T01](#t01) | [UC-02](../requirements/srs.md#uc-02-创建和维护任务)、[UC-26](../requirements/srs.md#uc-26-验证本地库升级和回退) | [#99](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/99)，[#107](https://github.com/KaiXu-SE/SE-Project-KaiXu/pull/107) 待合入 |
| <a name="t03"></a>**T03** 在推送和 PR 中执行共享层与桌面测试 | A6 | CNnx686 / P0 | — | [T02](#t02) | [UC-26](../requirements/srs.md#uc-26-验证本地库升级和回退) | — |
| <a name="t04"></a>**T04** 按课程筛选任务并打开原始记录 | A3 | CNnx686 / P0 | [D01](change-register.md#d01) | [T02](#t02) | [UC-01](../requirements/srs.md#uc-01-管理课程与项目工作区)、[UC-02](../requirements/srs.md#uc-02-创建和维护任务)、[UC-24](../requirements/srs.md#uc-24-查看工作区概览) | — |
| <a name="t05"></a>**T05** 支持创建、编辑、完成和恢复个人任务 | A2、A4 | CAPTCHA-Ma / P0 | [D01](change-register.md#d01) | [T02](#t02)、[T04](#t04) | [UC-02](../requirements/srs.md#uc-02-创建和维护任务)、[UC-08](../requirements/srs.md#uc-08-提交任务完成与剩余估时)、[UC-23](../requirements/srs.md#uc-23-验证快速录入和资料打开步数) | [#106](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/106) 待分配 |
| <a name="t06"></a>**T06** 验证离线任务在进程重启和写入失败后的状态 | A5、A8 | tewrabbit / P0 | — | [T03](#t03)、[T04](#t04)、[T05](#t05) | [UC-02](../requirements/srs.md#uc-02-创建和维护任务)、[UC-22](../requirements/srs.md#uc-22-验证保存重试与版本一致性)、[UC-23](../requirements/srs.md#uc-23-验证快速录入和资料打开步数) | [#102](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/102)，[#103](https://github.com/KaiXu-SE/SE-Project-KaiXu/pull/103) 用例已合入，待实测 |
| <a name="t07"></a>**T07** 核实 Canvas 授权范围和课表字段样本 | A7 | CNnx686 / P1 | — | — | [UC-04](../requirements/srs.md#uc-04-拉取并确认-canvas-作业)、[UC-19](../requirements/srs.md#uc-19-预览并导入标准课表) | — |

<a name="round-b"></a>

## M1 · B 轮 · 个人工作区与排期

[查看原计划](iteration-plan.md#plan-b)　核对跨周改期、冲突、完成与恢复，再用干净环境安装候选包。T13 汇总 A、B 两轮证据和 5 名用户的任务定位结果。

| 实施任务 | 原计划 | 主责 / 优先级 | 变更前置 | 联调依赖 | 关联用例 | GitHub |
| --- | --- | --- | --- | --- | --- | --- |
| <a name="t08"></a>**T08** 支持个人项目、工作区概览、资料与归档 | B1 | CNnx686 / P1 | [D01](change-register.md#d01) | [T04](#t04)、[T05](#t05) | [UC-01](../requirements/srs.md#uc-01-管理课程与项目工作区)、[UC-09](../requirements/srs.md#uc-09-维护工作区资料并关联任务)、[UC-24](../requirements/srs.md#uc-24-查看工作区概览) | — |
| <a name="t09"></a>**T09** 支持固定事件、周期课次和单次例外 | B2 | 2637321927 / P0 | [D01](change-register.md#d01)、[D02](change-register.md#d02) | [T02](#t02)、[T04](#t04) | [UC-05](../requirements/srs.md#uc-05-管理固定事件和查看日程) | [#118](https://github.com/KaiXu-SE/SE-Project-KaiXu/issues/118) |
| <a name="t10"></a>**T10** 统一首页、日历和工作区的记录导航 | B1、B2 | CAPTCHA-Ma / P0 | [D01](change-register.md#d01)、[D02](change-register.md#d02) | [T05](#t05)、[T09](#t09) | [UC-05](../requirements/srs.md#uc-05-管理固定事件和查看日程)、[UC-24](../requirements/srs.md#uc-24-查看工作区概览) | — |
| <a name="t11"></a>**T11** 为任务安排多个时段并提示冲突和超期 | B3 | tewrabbit / P0 | [D01](change-register.md#d01)、[D02](change-register.md#d02) | [T05](#t05)、[T09](#t09) | [UC-06](../requirements/srs.md#uc-06-将任务安排到多个私人时段)、[UC-07](../requirements/srs.md#uc-07-发现排期冲突与超期) | — |
| <a name="t12"></a>**T12** 在完成和删除任务时一致地更新个人时段 | B4 | tewrabbit / P0 | [D01](change-register.md#d01)、[D02](change-register.md#d02) | [T05](#t05)、[T11](#t11) | [UC-02](../requirements/srs.md#uc-02-创建和维护任务)、[UC-08](../requirements/srs.md#uc-08-提交任务完成与剩余估时) | — |
| <a name="t13"></a>**T13** 验收 Windows 离线工作区并发布 v0.1.0 | B1、B2、B3、B4 | 2637321927 / P0 | [D01](change-register.md#d01)、[D02](change-register.md#d02) | [T06](#t06)、[T07](#t07)、[T08](#t08)、[T10](#t10)、[T11](#t11)、[T12](#t12) | [M1 验收](iteration-plan.md#4-各轮退出条件与里程碑签收) | — |

<a name="round-c"></a>

## M2 · C 轮 · 登录与离线补传

[查看原计划](iteration-plan.md#plan-c)　分别验证切换账号和导入数据。D04 未决时保留 C2 验收要求。模拟丢回执和版本冲突，核对记录、版本与队列。

| 实施任务 | 原计划 | 主责 / 优先级 | 变更前置 | 联调依赖 | 关联用例 | GitHub |
| --- | --- | --- | --- | --- | --- | --- |
| <a name="t14"></a>**T14** 部署 FastAPI 服务并初始化 PostgreSQL | C1 | 2637321927 / P0 | [D03](change-register.md#d03) | [T01](#t01) | [UC-13](../requirements/srs.md#uc-13-管理登录和桌面离线同步)、[UC-21](../requirements/srs.md#uc-21-验证服务端权限与私密数据隔离) | — |
| <a name="t15"></a>**T15** 支持注册、登录、退出与会话恢复 | C1 | 2637321927 / P0 | [D01](change-register.md#d01)、[D03](change-register.md#d03)、[D04](change-register.md#d04) | [T02](#t02)、[T14](#t14) | [UC-13](../requirements/srs.md#uc-13-管理登录和桌面离线同步)、[UC-21](../requirements/srs.md#uc-21-验证服务端权限与私密数据隔离) | — |
| <a name="t16"></a>**T16** 按账号隔离本地数据库、草稿和同步队列 | C1、C3 | CNnx686 / P0 | [D01](change-register.md#d01)、[D03](change-register.md#d03)、[D04](change-register.md#d04) | [T02](#t02)、[T15](#t15) | [UC-13](../requirements/srs.md#uc-13-管理登录和桌面离线同步)、[UC-26](../requirements/srs.md#uc-26-验证本地库升级和回退) | — |
| <a name="t17"></a>**T17** 核对账号隔离，按 D04 结论验证访客导入范围 | C2 | CNnx686 / P1 | [D01](change-register.md#d01)、[D03](change-register.md#d03)、[D04](change-register.md#d04) | [T08](#t08)、[T16](#t16)、[T18](#t18) | [UC-13](../requirements/srs.md#uc-13-管理登录和桌面离线同步) | — |
| <a name="t18"></a>**T18** 支持离线补传、操作回执与版本冲突处理 | C3、C4 | 2637321927 / P0 | [D01](change-register.md#d01)、[D03](change-register.md#d03)、[D04](change-register.md#d04) | [T15](#t15)、[T16](#t16) | [UC-13](../requirements/srs.md#uc-13-管理登录和桌面离线同步)、[UC-22](../requirements/srs.md#uc-22-验证保存重试与版本一致性) | — |
| <a name="t19"></a>**T19** 将 API 契约和离线故障回归纳入 CI | C4 | CNnx686 / P0 | [D03](change-register.md#d03)、[D04](change-register.md#d04) | [T14](#t14)、[T17](#t17)、[T18](#t18) | [UC-13](../requirements/srs.md#uc-13-管理登录和桌面离线同步)、[UC-22](../requirements/srs.md#uc-22-验证保存重试与版本一致性) | — |

<a name="round-d"></a>

## M2 · D 轮 · 协作与移动端

[查看原计划](iteration-plan.md#plan-d)　用两个账号检查邀请、撤权和私人时段隔离。T28 核对 C、D 两轮的真机记录、部署与回退结果。

| 实施任务 | 原计划 | 主责 / 优先级 | 变更前置 | 联调依赖 | 关联用例 | GitHub |
| --- | --- | --- | --- | --- | --- | --- |
| <a name="t20"></a>**T20** 管理项目共享预览、邀请和撤权 | D1 | CNnx686 / P0 | [D03](change-register.md#d03) | [T08](#t08)、[T15](#t15)、[T18](#t18) | [UC-01](../requirements/srs.md#uc-01-管理课程与项目工作区)、[UC-10](../requirements/srs.md#uc-10-邀请成员和撤回访问)、[UC-21](../requirements/srs.md#uc-21-验证服务端权限与私密数据隔离)、[UC-24](../requirements/srs.md#uc-24-查看工作区概览) | — |
| <a name="t21"></a>**T21** 交接项目所有权并限制归档权限 | D1 | 2637321927 / P0 | [D03](change-register.md#d03) | [T20](#t20) | [UC-18](../requirements/srs.md#uc-18-交接所有权并管理项目生命周期)、[UC-21](../requirements/srs.md#uc-21-验证服务端权限与私密数据隔离) | — |
| <a name="t22"></a>**T22** 在共享任务和进度页同步负责人、状态与阻碍 | D2 | CAPTCHA-Ma / P0 | [D03](change-register.md#d03) | [T18](#t18)、[T20](#t20) | [UC-11](../requirements/srs.md#uc-11-维护共享任务与共同事件)、[UC-25](../requirements/srs.md#uc-25-查看和汇报共享进度) | — |
| <a name="t23"></a>**T23** 同步共同事件并提示共享任务截止变更 | D2 | 2637321927 / P0 | [D02](change-register.md#d02)、[D03](change-register.md#d03) | [T09](#t09)、[T20](#t20) | [UC-11](../requirements/srs.md#uc-11-维护共享任务与共同事件)、[UC-12](../requirements/srs.md#uc-12-保留并隔离私人安排)、[UC-25](../requirements/srs.md#uc-25-查看和汇报共享进度) | — |
| <a name="t24"></a>**T24** 按当前成员权限读写项目资料 | D2 | CNnx686 / P0 | [D03](change-register.md#d03) | [T08](#t08)、[T20](#t20) | [UC-09](../requirements/srs.md#uc-09-维护工作区资料并关联任务)、[UC-11](../requirements/srs.md#uc-11-维护共享任务与共同事件)、[UC-21](../requirements/srs.md#uc-21-验证服务端权限与私密数据隔离) | — |
| <a name="t25"></a>**T25** 在共享任务完成和撤权时保护私人排期 | D3 | tewrabbit / P0 | [D01](change-register.md#d01)、[D03](change-register.md#d03) | [T12](#t12)、[T18](#t18)、[T20](#t20)、[T22](#t22) | [UC-08](../requirements/srs.md#uc-08-提交任务完成与剩余估时)、[UC-12](../requirements/srs.md#uc-12-保留并隔离私人安排)、[UC-13](../requirements/srs.md#uc-13-管理登录和桌面离线同步)、[UC-21](../requirements/srs.md#uc-21-验证服务端权限与私密数据隔离)、[UC-22](../requirements/srs.md#uc-22-验证保存重试与版本一致性) | — |
| <a name="t26"></a>**T26** 验证 Android 在线操作，按 D05 结论确定离线范围 | D4 | 2637321927 / P1 | [D01](change-register.md#d01)、[D03](change-register.md#d03)、[D05](change-register.md#d05) | [T11](#t11)、[T15](#t15)、[T18](#t18) | [UC-14](../requirements/srs.md#uc-14-处理-android-在线日常操作)、[UC-23](../requirements/srs.md#uc-23-验证快速录入和资料打开步数) | — |
| <a name="t27"></a>**T27** 通过 Actions 部署测试服务并验证回退 | D1、D2、D3、D4 | 2637321927 / P0 | [D03](change-register.md#d03) | [T14](#t14)、[T19](#t19) | [UC-21](../requirements/srs.md#uc-21-验证服务端权限与私密数据隔离)、[UC-26](../requirements/srs.md#uc-26-验证本地库升级和回退) | — |
| <a name="t28"></a>**T28** 验收双端同步和项目协作并发布 v0.2.0 | D1、D2、D3、D4 | CAPTCHA-Ma / P0 | [D01](change-register.md#d01)、[D02](change-register.md#d02)、[D03](change-register.md#d03)、[D04](change-register.md#d04)、[D05](change-register.md#d05) | [T13](#t13)、[T19](#t19)、[T20](#t20)、[T21](#t21)、[T22](#t22)、[T23](#t23)、[T24](#t24)、[T25](#t25)、[T26](#t26)、[T27](#t27) | [M2 验收](iteration-plan.md#4-各轮退出条件与里程碑签收) | — |

T27 支撑 D 轮全部双端联调，部署与回退按原计划第 4 节验收。T28 汇总 D1–D4 的逐项验证结果。

<a name="round-e"></a>

## M3 · E 轮 · 外部接入、资料与附件

[查看原计划](iteration-plan.md#plan-e)　用授权样本核对重复导入和失败重试。T41、T42 归入本轮，编号不表示执行先后。

| 实施任务 | 原计划 | 主责 / 优先级 | 变更前置 | 联调依赖 | 关联用例 | GitHub |
| --- | --- | --- | --- | --- | --- | --- |
| <a name="t29"></a>**T29** 接入 Canvas 课程、作业刷新和授权文件下载 | E1 | CNnx686 / P0 | [D03](change-register.md#d03)、[D08](change-register.md#d08) | [T07](#t07)、[T14](#t14)、[T27](#t27)、[T28](#t28) | [UC-04](../requirements/srs.md#uc-04-拉取并确认-canvas-作业)、[UC-21](../requirements/srs.md#uc-21-验证服务端权限与私密数据隔离) | — |
| <a name="t30"></a>**T30** 逐字段核对外部候选并确认更新 | E1 | CAPTCHA-Ma / P0 | [D03](change-register.md#d03)、[D08](change-register.md#d08) | [T05](#t05)、[T28](#t28)、[T29](#t29)、[T41](#t41) | [UC-03](../requirements/srs.md#uc-03-核对群消息提取候选)、[UC-04](../requirements/srs.md#uc-04-拉取并确认-canvas-作业)、[UC-22](../requirements/srs.md#uc-22-验证保存重试与版本一致性) | — |
| <a name="t31"></a>**T31** 预览学期课表并按批次保存课程和课次 | E2 | tewrabbit / P0 | [D01](change-register.md#d01)、[D02](change-register.md#d02)、[D10](change-register.md#d10) | [T07](#t07)、[T08](#t08)、[T09](#t09)、[T28](#t28) | [UC-19](../requirements/srs.md#uc-19-预览并导入标准课表) | — |
| <a name="t32"></a>**T32** 关联任务资料并阻止删除仍在使用的资料 | E3 | CAPTCHA-Ma / P1 | [D01](change-register.md#d01)、[D03](change-register.md#d03)、[D06](change-register.md#d06) | [T05](#t05)、[T08](#t08)、[T24](#t24)、[T28](#t28) | [UC-09](../requirements/srs.md#uc-09-维护工作区资料并关联任务)、[UC-23](../requirements/srs.md#uc-23-验证快速录入和资料打开步数)、[UC-22](../requirements/srs.md#uc-22-验证保存重试与版本一致性) | — |
| <a name="t33"></a>**T33** 验证附件存储、授权下载和版本恢复 | E4 | CNnx686 / P1 | [D03](change-register.md#d03)、[D07](change-register.md#d07) | [T24](#t24)、[T27](#t27)、[T28](#t28) | [UC-09](../requirements/srs.md#uc-09-维护工作区资料并关联任务)、[UC-16](../requirements/srs.md#uc-16-管理附件版本与授权下载)、[UC-21](../requirements/srs.md#uc-21-验证服务端权限与私密数据隔离)、[UC-22](../requirements/srs.md#uc-22-验证保存重试与版本一致性) | — |
| <a name="t41"></a>**T41** 按 D08 结论处理来源绑定与动态 | E1 | CNnx686 / P0 | [D03](change-register.md#d03)、[D08](change-register.md#d08) | [T28](#t28)、[T29](#t29) | [UC-03](../requirements/srs.md#uc-03-核对群消息提取候选)、[UC-04](../requirements/srs.md#uc-04-拉取并确认-canvas-作业)、[UC-21](../requirements/srs.md#uc-21-验证服务端权限与私密数据隔离) | — |
| <a name="t42"></a>**T42** 在 Windows 预览并确认教务课表导入 | E2 | CAPTCHA-Ma / P0 | [D01](change-register.md#d01)、[D02](change-register.md#d02)、[D10](change-register.md#d10) | [T28](#t28)、[T31](#t31) | [UC-19](../requirements/srs.md#uc-19-预览并导入标准课表) | — |

<a name="round-f"></a>

## M3 · F 轮 · 排程、专注与发布

[查看原计划](iteration-plan.md#plan-f)　T38 核对 26 个用例的状态，至少 20 项留有实测记录（含 2 项非功能验证），并汇总核心模块覆盖率和抽样代码评审，T39 归档人工审核记录及 AI 使用报告，T40 关联演示脚本、部署与回退记录。

| 实施任务 | 原计划 | 主责 / 优先级 | 变更前置 | 联调依赖 | 关联用例 | GitHub |
| --- | --- | --- | --- | --- | --- | --- |
| <a name="t34"></a>**T34** 生成周排程草案并保留已锁定时段 | F1 | tewrabbit / P0 | [D01](change-register.md#d01)、[D02](change-register.md#d02)、[D10](change-register.md#d10)、[D12](change-register.md#d12) | [T11](#t11)、[T12](#t12)、[T31](#t31) | [UC-15](../requirements/srs.md#uc-15-查看并确认规则排程草案) | — |
| <a name="t35"></a>**T35** 核对专注时长与达标边界，按 D11 结论验证暂停与恢复 | F2 | 2637321927 / P1 | [D03](change-register.md#d03)、[D05](change-register.md#d05)、[D11](change-register.md#d11) | [T25](#t25)、[T26](#t26) | [UC-17](../requirements/srs.md#uc-17-记录-android-在线番茄钟)、[UC-23](../requirements/srs.md#uc-23-验证快速录入和资料打开步数)、[UC-21](../requirements/srs.md#uc-21-验证服务端权限与私密数据隔离) | — |
| <a name="t36"></a>**T36** 按授权范围验证群消息 AI 提取 | F3 | CAPTCHA-Ma / P2 | [D03](change-register.md#d03)、[D08](change-register.md#d08)、[D09](change-register.md#d09) | [T28](#t28)、[T30](#t30)、[T41](#t41) | [UC-03](../requirements/srs.md#uc-03-核对群消息提取候选)、[UC-21](../requirements/srs.md#uc-21-验证服务端权限与私密数据隔离) | — |
| <a name="t37"></a>**T37** 测量日程、资料检索与在线保存的响应时间 | F4 | tewrabbit / P0 | [D03](change-register.md#d03)、[D05](change-register.md#d05)、[D06](change-register.md#d06) | [T10](#t10)、[T18](#t18)、[T23](#t23)、[T32](#t32) | [UC-20](../requirements/srs.md#uc-20-测量常用操作性能)、[UC-23](../requirements/srs.md#uc-23-验证快速录入和资料打开步数) | — |
| <a name="t38"></a>**T38** 执行跨版本回归并核对发布风险 | F4 | CNnx686 / P0 | [D01–D12](change-register.md) | [T28](#t28)、[T29](#t29)、[T30](#t30)、[T31](#t31)、[T32](#t32)、[T33](#t33)、[T34](#t34)、[T35](#t35)、[T36](#t36)、[T37](#t37)、[T41](#t41)、[T42](#t42) | [全部用例](../requirements/traceability-matrix.md) | — |
| <a name="t39"></a>**T39** 整理发布记录、组件责任和人工审核依据 | F5 | CAPTCHA-Ma / P1 | [D01–D12](change-register.md) | [T28](#t28)、[T33](#t33)、[T34](#t34)、[T35](#t35)、[T36](#t36)、[T37](#t37) | [AI 台账](../ai/usage-log.md) | — |
| <a name="t40"></a>**T40** 发布 v0.3.0 并复核部署和回退能力 | F4、F5 | 2637321927 / P0 | [D01–D12](change-register.md) | [T27](#t27)、[T38](#t38)、[T39](#t39) | [UC-26](../requirements/srs.md#uc-26-验证本地库升级和回退) | — |

## 交付记录

每轮按[完成定义](iteration-plan.md#4-各轮退出条件与里程碑签收)在 `docs/iterations/` 留下实际分工、构建、交叉评审、未通过项和下一轮调整。测试原始结果放入 `docs/testing/`。关联 Issue、PR 和版本时区分用例已编写、测试已执行、产品已验收三种进度。

T13、T28、T40 分别汇总对应两轮的记录。每个版本从同一验收提交生成 Tag、Release 和运行说明。发生延期时注明原计划、实际进度、影响和补验安排。
