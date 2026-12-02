-- AI 模型配置表：前台「AI 模型配置」窗口保存的 apiKey/endpoint/model。
-- 库：db_ai；全局单条 scope='default'。apiKey 为服务端持有，前端读取视图脱敏。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
CREATE TABLE IF NOT EXISTS ai_model_settings (
  scope       VARCHAR(32)  NOT NULL COMMENT '配置域，固定 default',
  api_key     VARCHAR(2048) NOT NULL DEFAULT '' COMMENT '模型 API Key（服务端持有，前端脱敏）',
  model       VARCHAR(128) NOT NULL DEFAULT '' COMMENT '模型名，如 gpt-4o-mini',
  provider    VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '供应商标识',
  wire_api    VARCHAR(32)  NOT NULL DEFAULT 'chat_completions' COMMENT 'chat_completions 或 responses',
  endpoint    VARCHAR(1024) NOT NULL DEFAULT '' COMMENT '模型 API 完整 URL',
  updated_at  BIGINT       NOT NULL COMMENT '更新时间 epoch ms',
  PRIMARY KEY (scope)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI 模型配置（条条ERP迁移补齐）';
