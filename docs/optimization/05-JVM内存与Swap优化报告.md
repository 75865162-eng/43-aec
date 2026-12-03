# 05 — JVM 内存与 Swap 优化报告

> 性质：只读分析 + 优化建议（**未调整生产 JVM 参数，未重启服务**）。
> 事实来源：2026-12-03 18:37 生产采集（`prod-audit/02`）。

---

## 1. 服务器硬件与内存现状

| 指标 | 值 |
|---|---|
| CPU | 4 核 |
| 物理内存 | 7.5 GiB |
| 已用 | 6.6 GiB |
| free | 140 MiB |
| buff/cache | 1.0 GiB |
| **available** | **885 MiB** |
| Swap 总量 | 1.9 GiB |
| **Swap 已用** | **1.4 GiB** |
| load average | 0.35 / 0.28 / 0.35 |
| vmstat | si=15~72, so=0~41（存在 swap in/out） |

**判断**：available 仅 885M + Swap 用掉 1.4G，系统处于明显内存压力。不能把 Java RSS 简单相加认定真实占用（RSS 含共享库/文件缓存），但常驻 service 的堆是真实占用。

---

## 2. JVM 进程资源表（按 VmRSS 排序）

| 进程 | 角色 | JDK | 堆参数 | GC | VmRSS | VmSize | Threads |
|---|---|---|---|---|---|---|---|
| Maven 构建 | CI 构建 | 17 | - | - | 1033MB | 5615MB | 30 |
| amazon-boot | 业务 | 11 | -Xmx480m | SerialGC | 772MB | 3538MB | 240 |
| Nacos | 注册中心 | **8** | -Xms1g -Xmx1g -Xmn512m | CMS | 711MB | 5145MB | 332 |
| amazon-adv-boot | 业务 | 11 | -Xms256m -Xmx1024m | G1GC | 678MB | 4051MB | 89 |
| admin-boot | 业务 | 11 | -Xmx480m | SerialGC | 531MB | 3347MB | 85 |
| erp-boot | 业务 | 11 | -Xmx480m | SerialGC | 528MB | 3338MB | 74 |
| gateway | 网关 | 11 | -Xmx480m | SerialGC | 360MB | 3322MB | 70 |
| quote-boot | 业务 | 11 | -Xmx480m | SerialGC | 323MB | 3304MB | 71 |
| finance | 业务 | 11 | -Xmx480m | SerialGC | 281MB | 3293MB | 63 |
| gen | 业务 | 11 | -Xmx480m | SerialGC | 262MB | 3277MB | 60 |
| data | 业务 | 11 | -Xmx480m | SerialGC | 249MB | 3271MB | 60 |
| ai | 业务 | 11 | -Xmx480m | SerialGC | 147MB | 3197MB | 31 |
| mysqld | MySQL | - | buffer pool 512M | - | 482MB | - | - |
| redis | Redis | - | - | - | 4MB | - | - |
| nginx (4 worker) | 网关 | - | - | - | ~17MB | - | - |

> 注：Maven 构建进程为采集时正在执行的部署构建（JDK17），属临时进程，构建完即释放。

---

## 3. 内存构成分析（避免 RSS 简单相加）

Java 进程真实占用 = Heap（Xmx 上限） + Metaspace（180m/256m） + Direct Memory + Thread Stack（ Threads × 1M 默认） + Code Cache + Native + 共享库。

- **VmSize 普遍 3.2–5.6GB 是虚拟地址空间**，不代表物理占用，不能相加。
- **VmRSS 才是常驻物理内存**。10 个 service RSS 合计约 3.9G（含 Nacos 711MB）。
- Nacos 用 JDK8 + CMS + Xmx1g，Threads 高达 332，是单进程内存与线程大头。
- amazon-boot _threads=240、RSS 772MB，明显偏高（可能线程池/连接未收敛）。
- 所有 service VmSize ≈ 3.3G 但 Xmx 仅 480m——因为 JVM 预留大地址空间（metaspace/code cache/线程栈/direct），属正常，不必恐慌。

---

## 4. 风险结论

| 风险 | 等级 | 依据 |
|---|---|---|
| Swap 重度使用 | 高 | 1.9G Swap 用 1.4G，available 885M |
| OOM 风险 | 中高 | 内存余量不足，若构建+业务并发可能触顶 |
| Nacos 内存过高 | 中 | standalone 却 Xmx1g + 332 线程 |
| GC 策略混杂 | 低 | SerialGC/G1GC/CMS 混用，未统一 |

---

## 5. JVM 参数优化建议（待审批，需实测验证）

| 服务 | 现状 | 建议 | 理由 |
|---|---|---|---|
| Nacos | Xmx1g CMS | Xmx512m，线程数调优 | standalone 小规模足够，省 ~500M |
| amazon-boot | Xmx480m SerialGC | 保持或微调，排查 240 线程 | 线程偏高需定位 |
| amazon-adv | Xmx1024m G1GC | 评估降至 640m | 与其他服务不一致，是内存大头 |
| 其余 8 服务 | Xmx480m SerialGC | 维持 | 已较紧凑 |
| 全局 | Metaspace 180m | Boot3 迁移后复测（Jakarta 元空间可能增大） | 避免升级后 Metaspace OOM |

### 内存预算目标
- 释放 Nacos ~500M + amazon-adv ~384M ≈ 释放 ~900M。
- 目标：Swap 使用归零，available 回升至 ≥1.5G。
- **注意**：boot3 迁移后需重新压测确定 Xmx，不能直接套用旧值。

---

## 6. 优化前后对比（预估）

| 指标 | 优化前 | 优化后（预估） |
|---|---|---|
| Java 常驻内存合计 | ~3.9G | ~3.0G |
| Swap 使用 | 1.4G | ~0 |
| available | 885M | ≥1.5G |
| OOM 风险 | 中高 | 低 |

---

## 7. 执行约束

- 未经批准，**不得调整生产 JVM 参数或重启服务**。
- 所有建议需先在测试环境压测验证，再分批在生产窗口执行。
- 每次调整保留回滚参数。

**当前状态：分析完成（C），参数未调整。**
