package com.aec.common.core.utils.uuid;

import java.util.UUID;

/**
 * ID生成器工具类（AEC 版，来源 RuoYi 官方 IdUtils）。
 * 使用 JDK java.util.UUID，替代 RuoYi 自研 UUID 类。
 */
public class IdUtils
{
    /** 获取随机UUID */
    public static String randomUUID()
    {
        return UUID.randomUUID().toString();
    }

    /** 简化的UUID，去掉横线 */
    public static String simpleUUID()
    {
        return UUID.randomUUID().toString().replace("-", "");
    }

    /** 简化的UUID（fastUUID 兼容别名） */
    public static String fastUUID()
    {
        return simpleUUID();
    }

    /** 获取 randomly based UUID without hyphens */
    public static String getUUID()
    {
        return simpleUUID();
    }
}
