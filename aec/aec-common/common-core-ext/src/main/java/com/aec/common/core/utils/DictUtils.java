package com.aec.common.core.utils;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 字典工具类（AEC 裁剪版）。
 * 来源：RuoYi 官方 DictUtils，移除了 SysDictData/Redis 依赖。
 * 业务 @Excel 未使用 dictType 翻译，仅保留 API 兼容：无缓存时返回原值。
 */
public class DictUtils
{
    public static final String SEPARATOR = ",";

    private static final Map<String, String> DICT_MAP = new ConcurrentHashMap<String, String>();

    public static void setDictCache(String key, String value)
    {
        DICT_MAP.put(key, value);
    }

    public static void removeDictCache(String key)
    {
        DICT_MAP.remove(key);
    }

    public static void clearDictCache()
    {
        DICT_MAP.clear();
    }

    public static String getDictLabel(String dictType, String dictValue, String separator)
    {
        String v = DICT_MAP.get(dictType + separator + dictValue);
        return v == null ? dictValue : v;
    }

    public static String getDictValue(String dictType, String dictLabel, String separator)
    {
        String v = DICT_MAP.get(dictType + separator + dictLabel);
        return v == null ? dictLabel : v;
    }

    public static String getDictLabels(String dictType)
    {
        return DICT_MAP.get(dictType);
    }
}
