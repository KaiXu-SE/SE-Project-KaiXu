# 组件分工与依赖许可

[团队角色](team.md) · [体系结构与部署](../design/architecture.md) · [接口契约](../design/openapi.yaml) · [迭代与验收](../planning/iteration-plan.md)

## 组件边界

维护人负责接口变更、依赖选型、来源登记和本模块的回归验证。跨模块修改由发起人列出受影响的接口，相关维护人共同核对。原作者和版权归属按提交历史、原文件声明及授权材料记录。

| 组件 | 维护人 | 工作范围与交接点 |
| --- | --- | --- |
| Windows 启动与本地存储 | CAPTCHA-Ma | 桌面入口、导航、Room 建库与迁移。按会话指定的空间打开数据库，向业务层提供事务和查询 |
| 任务与进度 | CAPTCHA-Ma | 创建、编辑、完成、恢复、负责人和阻碍，维护任务与资料的引用。改变任务状态时与个人排期模块共同核对时段处理 |
| 工作区与资料 | CNnx686 | 课程、项目、概览、筛选、邀请与撤权、资料归档及附件版本。向任务提供按权限访问的资料标识 |
| 账号空间与导入 | CNnx686 | 访客导入、切换账号、草稿与队列隔离。以验证后的账号标识选择空间，退出时停止原空间订阅 |
| 服务端与同步 | 2637321927 | API、认证、所有权交接、数据迁移、离线补传、回执与冲突处理。复核权限和版本，向客户端返回操作结果 |
| 固定事件与移动端 | 2637321927 | 固定事件、周期例外、共享事件、Android 会话与专注计时。向日程提供有效事件和例外日期 |
| 个人排期 | tewrabbit | 本人时段、剩余估时、冲突与超期提示、撤权脱离和周排程。共享进度不返回私人安排 |
| 课表导入 | tewrabbit | 校验学期、课程和课次，预览并按批次提交。CAPTCHA-Ma 维护桌面导入入口，2637321927 复核课次与事件映射 |
| 外部来源 | CNnx686 | Canvas 授权、来源绑定、拉取及文件下载。CAPTCHA-Ma 维护候选核对、逐字段确认和可选的消息提取 |
| 持续集成与发布 | CNnx686 | 构建检查、接口契约与故障回归。tewrabbit 核对离线和性能结果，2637321927 维护部署与回退，CAPTCHA-Ma 汇总授权及发布记录 |

各业务模块目前以[详细设计](../design/detailed-design.md)和[数据模型](../design/database.md)为实现依据。首次交付时，维护人在关联 PR 中按下表记录来源。一个组件混用不同来源时按文件或目录分行，避免将第三方内容计入本地开发范围。

| 组件与文件范围 | 代码来源与版本 | 使用与署名依据 | 交付记录 |
| --- | --- | --- | --- |
| 仓内开发的文件 | 仓内路径、首次引入提交及发布标签 | 提交作者、权利归属和允许的发布范围 | 维护人、PR、验收结果 |
| 引用或改编的文件 | 原始链接、版本或提交、引入路径及改动 | 原作者、许可文件或授权凭证、须保留的声明 | 维护人、复核人、声明在产物中的位置 |

## 已使用的工具与样例

核对范围为[主线快照 1a1d74c](https://github.com/KaiXu-SE/SE-Project-KaiXu/tree/1a1d74c11e50140ba5d0a25281d97b215314dcdc)。下列仓内文件均可按该提交检索。当前没有客户端或服务端构建清单、锁文件及安装包。

| 来源与版本 | 用途和核对结果 | 使用依据与维护人 |
| --- | --- | --- |
| [文档 CI](../../.github/workflows/docs-ci.yml) · [actions/checkout v7](https://github.com/actions/checkout/tree/3d3c42e5aac5ba805825da76410c181273ba90b1) | 在 ubuntu-latest 上检出文件并运行[文档检查](../../scripts/check_repository_docs.py)及 Git 空白检查。工作流仅声明 contents 读权限，未引用私有密钥。所链接的提交为核对时的标签指向 | CNnx686。checkout 按 [MIT](https://github.com/actions/checkout/blob/3d3c42e5aac5ba805825da76410c181273ba90b1/LICENSE) 使用。脚本只用 Python 3 标准库，实际解释器和 Git 版本以运行环境为准。均不随应用打包 |
| [顺序图生成脚本](../design/diagrams/sequences.py) | 本机 Python 3.13.9、[Pillow 12.0.0](https://pypi.org/project/pillow/12.0.0/)，脚本未锁版本。读取系统微软雅黑字体，仓内未附字体文件 | 2637321927。Pillow 依其 [MIT-CMU 声明](https://github.com/python-pillow/Pillow/blob/12.0.0/LICENSE)使用。仅输出图像，不复制字体文件 |
| [API 契约](../design/openapi.yaml)与[课表样例](../requirements/examples/timetable-sample.csv) | 服务路径为相对路径，操作示例使用枚举值。课表共四行，采用 DEMO 课程编号，含一行重复数据供去重验证 | 2637321927 维护接口，tewrabbit 维护合成课表。沿用仓内评审与提交记录，样例不含真实学生身份或登录材料 |

对该快照的文本文件检查了私钥头、常见访问令牌、带口令的连接串、明文凭据赋值、个人邮箱和手机号模式，未发现匹配。核对范围不含图片内文字、历史提交或外部运行环境。团队名册仅用于协作，不作为测试数据或应用资源。

## 应用依赖选型

下表用于首次构建选型。版本表示拟验证的组合，实际交付以对应提交的依赖解析结果和镜像摘要为准。维护人在引入或升级时记录包坐标、来源链接、锁定版本、许可文件、修改内容和分发位置。构建工具、随包运行库、独立部署服务分开核对。

### 客户端

| 用途 | 依赖来源及候选版本 | 许可与维护人 |
| --- | --- | --- |
| 构建与代码生成 | [Gradle 8.13](https://gradle.org/releases/)、[Kotlin 2.2.20](https://github.com/JetBrains/kotlin/releases/tag/v2.2.20)、[KSP 2.2.20-2.0.4](https://github.com/google/ksp/releases/tag/2.2.20-2.0.4)、[Android Gradle Plugin 8.11.1](https://developer.android.com/build/releases/past-releases/agp-8-11-0-release-notes) | Apache-2.0。CAPTCHA-Ma 维护共享构建，2637321927 核对 Android 插件和 SDK 条款 |
| 共享数据与异步任务 | [Room 2.8.4](https://developer.android.com/jetpack/androidx/releases/room)、[SQLite Bundled 2.6.2](https://developer.android.com/jetpack/androidx/releases/sqlite)、[Coroutines 1.10.2](https://github.com/Kotlin/kotlinx.coroutines)、[Serialization JSON 1.8.1](https://github.com/Kotlin/kotlinx.serialization) | CAPTCHA-Ma。上述库按 Apache-2.0 核对，[SQLite 核心](https://sqlite.org/copyright.html)为公有领域，封装库单独保留声明 |
| 界面与导航 | [Compose Multiplatform 1.9.3](https://github.com/JetBrains/compose-multiplatform/releases/tag/v1.9.3)、[Lifecycle 2.9.5 与 Navigation 2.9.1](https://central.sonatype.com/namespace/org.jetbrains.androidx)、[Activity Compose 1.10.1](https://developer.android.com/jetpack/androidx/releases/activity) | Apache-2.0。CAPTCHA-Ma 核对桌面端，2637321927 核对移动端 |
| Windows 平台与内容解析 | [JBR API 1.5.0](https://central.sonatype.com/artifact/org.jetbrains.runtime/jbr-api/1.5.0)、[JNA Platform 5.17.0](https://central.sonatype.com/artifact/net.java.dev.jna/jna-platform/5.17.0)、[jsoup 1.21.2](https://jsoup.org/download) | CAPTCHA-Ma。JBR API 为 Apache-2.0，JNA 可选 Apache-2.0 或 LGPL-2.1-or-later，拟按前者使用。jsoup 为 MIT |
| JVM 工具链与桌面运行时 | JDK 21，拟采用 [JetBrains Runtime 21](https://github.com/JetBrains/JetBrainsRuntime) | CAPTCHA-Ma。核对具体发行包的 GPL-2.0、Classpath Exception 适用范围、源码提供方式及附带组件声明。保留运行时 legal 目录 |

### 服务与部署

| 用途 | 依赖来源及候选版本 | 许可与维护人 |
| --- | --- | --- |
| API 与配置 | [Python 3.12](https://docs.python.org/3.12/license.html)、[FastAPI 0.166.0](https://pypi.org/project/fastapi/0.166.0/)、[Pydantic 2.14.4](https://pypi.org/project/pydantic/2.14.4/)、[pydantic-settings 2.16.4](https://pypi.org/project/pydantic-settings/2.16.4/)、[Uvicorn 0.56.0](https://pypi.org/project/uvicorn/0.56.0/) | 2637321927。Python 保留 PSF 及附带声明，Uvicorn 为 BSD-3-Clause，其余为 MIT |
| 身份验证 | [argon2-cffi 25.1.0](https://pypi.org/project/argon2-cffi/25.1.0/)、[PyJWT 2.15.1](https://pypi.org/project/PyJWT/2.15.1/)、[cryptography 51.0.1](https://pypi.org/project/cryptography/51.0.1/) | 2637321927。前两项为 MIT，cryptography 可选 Apache-2.0 或 BSD-3-Clause，另核对随包原生库 |
| 数据访问与迁移 | [SQLAlchemy 2.1.10](https://pypi.org/project/sqlalchemy/2.1.10/)、[Alembic 1.20.1](https://pypi.org/project/alembic/1.20.1/)、[asyncpg 0.32.0](https://pypi.org/project/asyncpg/0.32.0/)、[tzdata 2026.6](https://pypi.org/project/tzdata/2026.6/) | 2637321927。前两项为 MIT，后两项为 Apache-2.0。tzdata 用于 Windows 时区数据 |
| 后台作业与来源访问 | [redis-py 5.3.1](https://pypi.org/project/redis/5.3.1/)、[arq 0.28.0](https://pypi.org/project/arq/0.28.0/)、[HTTPX 0.29.0](https://pypi.org/project/httpx/0.29.0/) | 2637321927 维护 arq 与 redis-py，两者均为 MIT。CNnx686 维护 HTTPX，BSD-3-Clause |
| 服务节点 | [PostgreSQL 16](https://www.postgresql.org/about/licence/)、[Redis 7](https://redis.io/legal/licenses/)、[NGINX](https://nginx.org/LICENSE)、[Docker Compose](https://github.com/docker/compose) | 2637321927。分别按 PostgreSQL License、Redis 具体发行版条款、BSD-2-Clause 和 Apache-2.0 核对。镜像基础层另计 |

## 待确认事项

| 时点 | 处理人 | 核对内容与处置 |
| --- | --- | --- |
| 首次引入代码或素材前 | 各组件维护人，CAPTCHA-Ma 汇总 | 仓内尚无统一对外授权声明。对拟复用文件登记原始地址、提交或版本、原作者、权利人许可及修改范围。缺少分发依据的文件暂不引入，取得授权或更换实现后复核。维护人变更不改变原署名 |
| 首次构建时 | CAPTCHA-Ma、2637321927 | 分别导出客户端依赖树和服务端锁文件，核对直接及传递依赖、原生库和工具链的版本与许可。对未列出的随包组件逐项补登记，版本冲突先调整选型再回归 |
| 首次打包与部署前 | 2637321927、CAPTCHA-Ma | 固定 Python、PostgreSQL、Redis、NGINX 和 Compose 的具体发行版本及适用镜像摘要。Redis 7.2 及以前的 BSD-3-Clause 与 7.4 的 RSALv2 或 SSPLv1 分开审核。确认桌面运行时的发行来源、构建号和再分发材料，无法满足条件时替换或取消随包分发 |
| 接入外部数据前 | CNnx686、tewrabbit、CAPTCHA-Ma | 分别验证 Canvas 只读授权、课表样本使用范围及消息读取和模型处理授权。仅留脱敏证据。授权未确认时使用合成样例，禁止将真实内容写入仓库、日志或发布包 |
| 每次发布前 | CNnx686 | 检查构建脚本、环境变量示例、截图、测试夹具和产物。配置仅留变量名与占位值。发现凭据立即停止分发、撤销或轮换并清理，发现私人数据则移除并重新检查 |

## 发布清单

由发布负责人逐项核对，结果随对应标签归档。未通过的项目记录责任人和处置结果，未获授权的内容不得进入交付包。

- [ ] 列出本次发布的安装包、镜像、脚本和样例，记录版本、提交、构建记录、文件摘要及维护人。
- [ ] 对照实际产物核对依赖清单。保留原作者、版权行、许可全文和适用的修改声明，记录第三方声明文件在包内的位置。
- [ ] MIT、BSD 和 PostgreSQL 组件保留版权、条件与免责声明。Apache-2.0 组件附许可全文，保留适用的 NOTICE 内容并标明修改过的文件。双许可组件注明采用的条款。
- [ ] 检查运行时、镜像及原生库的附带声明、源码提供和再分发条件。解包核验声明文件可读，发布页链接对应材料。
- [ ] 复核配置和数据检查结果。按 [NFR-M04](../requirements/srs.md#nfr-m04) 从[需求矩阵](../requirements/traceability-matrix.md)关联用例、构建、缺陷及复测记录，在相应功能交付时保留 UC-21 权限和 UC-22 重复请求、版本冲突的自动化运行证据。
