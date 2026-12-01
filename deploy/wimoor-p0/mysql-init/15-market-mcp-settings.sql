-- 市场数据源 MCP 配置表：卖家精灵 / 西柚的 MCP 连接配置（条条 ERP 迁移补齐）。
-- 库：db_ai；按 provider 区分（sellersprite / xiyou）。密钥为服务端持有，前端读取视图脱敏。
-- 全限定 db_ai. 前缀：migrate.sh 会对 db_admin 与 db_ai 都执行本目录脚本，
-- 全限定确保在对 db_admin 执行时也只操作 db_ai 且幂等成功。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
CREATE TABLE IF NOT EXISTS db_ai.ai_market_mcp_settings (
  provider         VARCHAR(32)   NOT NULL COMMENT '来源标识：sellersprite / xiyou',
  enabled          TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '是否启用',
  server_url       VARCHAR(1024) NOT NULL DEFAULT '' COMMENT 'MCP 端点 URL',
  api_key          VARCHAR(2048) NOT NULL DEFAULT '' COMMENT '密钥（secret-key / MCP Token，服务端持有）',
  marketplace      VARCHAR(16)   NOT NULL DEFAULT 'US' COMMENT '默认站点',
  timeout_seconds  INT           NOT NULL DEFAULT 30 COMMENT '超时秒数',
  protocol_version VARCHAR(32)   NOT NULL DEFAULT 'streamableHttp' COMMENT '协议版本',
  updated_at       BIGINT        NOT NULL COMMENT '更新时间 epoch ms',
  PRIMARY KEY (provider)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='市场数据源MCP配置（卖家精灵/西柚，条条ERP迁移补齐）';
