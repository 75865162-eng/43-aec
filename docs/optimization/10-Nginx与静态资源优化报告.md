# 10 — Nginx 与静态资源优化报告

> 性质：只读分析 + 优化模板（**未修改生产 Nginx**）。事实来源：2026-12-03 生产采集 + 前端 package.json。

---

## 1. Nginx 部署现状

- 容器：`wm-p0-nginx`，端口 `0.0.0.0:443`、`0.0.0.0:8080`（8080→容器 80），**绑定所有网卡**。
- 配置：`/etc/nginx/nginx.conf` + `/etc/nginx/conf.d/default.conf`。
- HTTP(80) 不强制跳 HTTPS（注释说明：避免影响 HTTP 访问与证书续期验证）。
- HTTPS(443) `server_name esmorah.com www.esmorah.com`，TLSv1.2/1.3，http2。

### 现有反代路由
- `/photo/` → alias `/data/aec-files/localdisk/`，`expires 7d` + `Cache-Control: public`。
- `/api/`、`/(admin|erp|amazon|...)/api` → `http://host.docker.internal:8099`（网关）。
- `/ai/api` → `http://host.docker.internal:8110`。
- `location /actuator` → 反代到网关，**无任何访问限制**。

## 2. 问题清单

| 问题 | 事实 | 风险 |
|---|---|---|
| **gzip 关闭** | `nginx.conf` 第29行 `#gzip on;` | 前端 JS/CSS 未压缩传输，体积大 |
| **Actuator 无访问限制** | `location /actuator` 仅 proxy_pass | 管理端点可能暴露敏感信息 |
| **端口绑定所有网卡** | 0.0.0.0:443/8080 | 暴露面大 |
| 静态资源缓存单一 | 仅 `/photo/` 有 expires 7d，`/` 静态资源无差异化缓存 | JS/CSS/图片缓存策略粗放 |
| 未见 Brotli | 无 brotli 模块配置 | 可选优化 |
| vendor chunk 大 | 前端 vendor ~5MB（excel-vendor 964K / element-plus 928K / echarts 888K） | 首屏加载慢 |

## 3. gzip 优化模板（待审批）

```nginx
# nginx.conf http 块
gzip on;
gzip_vary on;
gzip_proxied any;
gzip_comp_level 6;
gzip_min_length 1024;
gzip_types text/plain text/css application/json application/javascript
           application/x-javascript text/xml application/xml application/xml+rss
           text/javascript image/svg+xml;
```

> `gzip_proxied any` 确保对反代响应也压缩。需确认容器 nginx 含 gzip 模块（标准 nginx 均含）。

## 4. Actuator 访问限制（待审批）

```nginx
location /actuator {
    # 方案A：限制内网
    allow 127.0.0.1;
    allow 10.0.0.0/8;
    deny all;
    proxy_pass http://host.docker.internal:8099;
}
```
或更稳妥：在 Spring Boot 侧限制 `management.endpoints.web.exposure.include` 仅暴露 health/info，并独立端口。

## 5. 静态资源缓存策略（待审批）

```nginx
# 带 hash 的静态资源长期缓存
location ~* \.(js|css|woff2?|ttf|eot|svg)$ {
    expires 30d;
    add_header Cache-Control "public, immutable";
}
# 图片
location ~* \.(png|jpg|jpeg|gif|webp|avif|ico)$ {
    expires 7d;
    add_header Cache-Control "public";
}
```

## 6. 端口绑定加固（待审批）
- 若有前置 CDN/负载均衡，可将 443/8080 限制到特定来源 IP。
- 当前注释说明源站直连（灰云 DNS Only），需评估后再收紧，避免误断。

## 7. 前端资源优化（详见 P2-1 / 11 文档）
- Vite `manualChunks` 拆分 vendor。
- 大图片压缩 + WebP/AVIF（company-service.png 1.12M、login-bg.png 948K）。
- 路由懒加载、图片懒加载。
- TinyMCE 手工 vendor 保留。

## 8. 验证与回滚
- 用匹配版本 nginx（`nginx -t`）验证配置模板。
- 压测对比 gzip 前后传输体积与首屏时间。
- 回滚：保留原 `nginx.conf`/`default.conf` 副本。

## 9. 验收状态
| 项 | 状态 |
|---|---|
| gzip 开启 | C（模板待审批） |
| Actuator 限制 | C |
| 缓存策略 | C |
| 前端资源优化 | P2 阶段执行 |

**当前状态：分析完成（C），生产 Nginx 未改。**
