package com.aec.common.core.config;

/**
 * 全局配置（AEC 精简版，来源 RuoYi 官方 RuoYiConfig）。
 * 仅保留默认路径常量，去除 Spring @Configuration 绑定（避免与 AEC 配置体系冲突）。
 */
public class RuoYiConfig
{
    private static String profile = System.getProperty("java.io.tmpdir");

    public static String getProfile() { return profile; }
    public static void setProfile(String p) { profile = p; }
    public static String getDownloadPath() { return profile + "/download/"; }
    public static String getImportPath() { return profile + "/import/"; }
}
