# 12 — Java 重复代码与死代码清理报告

> 性质：只读分析 + 候选清单。**未擅自删除/重构业务代码**（任务书：优先识别重复实现，不强行抽象，不改接口/字段/DB）。
> 事实来源：云电脑源码静态分析。

---

## 1. 后端代码量基线

| 指标 | 值 |
|---|---|
| Java 文件 | 4,683 个 |
| Java 总行数 | 599,205 行 |
| Controller | 297 个 |
| ServiceImpl | 519 个 |
| 工具类（Util/Utils） | 60 个 |

## 2. 重复类名识别（同名类，不一定是重复代码）

| 类名 | 出现次数 | 判断 |
|---|---|---|
| Item.java | 7 | 多为各模块 DTO，需区分是否真重复 |
| Address.java | 7 | 同上 |
| **UUIDUtil.java** | **6** | 高概率重复工具，可评估抽取 |
| DataSourceConfig.java | 5 | 多为各模块配置，谨慎 |
| BaseEntity.java | 5 | 基类，可能是各模块独立定义 |
| StringUtil.java | 3 | 候选抽取 |

### UUIDUtil 分布（6 处）
```
aec-quote/quote-api/.../util/UUIDUtil.java
aec-erp/erp-boot/.../util/UUIDUtil.java
aec-admin/admin-boot/.../util/UUIDUtil.java
aec-amazon/amazon-boot/.../util/UUIDUtil.java
aec-common/common-mybatis/.../com/aec/util/UUIDUtil.java  ← 已有公共版本
aec-amazon-adv/amazon-adv-boot/.../utils/UUIDUtil.java
```
**发现**：`common-mybatis` 已有公共 UUIDUtil，其他 5 处可能是副本。可评估统一，但需逐文件比对实现是否一致（可能各模块有定制）。

## 3. 已完成的清理（上一轮，安全）

| 项 | 类型 | 状态 |
|---|---|---|
| `aec-quote/quote-api/bin/pom.xml` | 历史残留 pom（父坐标 aec-api 不存在，无 module 引用） | 已删除 |
| `tray.png` | 未引用图片资源 | 已删除 |

## 4. 死代码候选（需调用关系验证，本轮不删）

- 无调用 private 方法 / 无用字段 / 重复 SQL / 重复异常处理——这些需要 IDE 级调用分析（LSP）逐模块扫描。
- 核心业务（订单/库存/财务/物流）**禁止在未完整回归前改动**。

## 5. 处理原则

1. **不为了抽象而抽象**：仅当多份实现完全一致且无定制时才抽取。
2. **不改契约**：接口名、字段名、数据库结构一律不动。
3. **必做回归**：任何清理后对订单/库存/财务/物流做完整回归。
4. **审计留痕**：每项清理记录原因、影响模块、测试结果。

## 6. 建议后续动作（需专项）
- 用 LSP/IDE 数据流分析扫描 6 处 UUIDUtil 的实现差异。
- 对 3 处 StringUtil 做同样比对。
- 逐步统一到 common 模块，每次一个模块 + 回归。

## 7. 验收状态
| 项 | 状态 |
|---|---|
| 代码量统计 | 完成 |
| 重复类名识别 | 完成 |
| UUIDUtil 公共版本存在性 | 确认 |
| 安全清理（残留 pom/图片） | 已完成（上一轮） |
| 死代码删除 | 未执行（需调用分析 + 回归，避免破坏业务） |

**当前状态：识别完成（B），大规模清理属于高风险，未执行。**
