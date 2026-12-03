package com.aec.common.core.utils.file;

import java.io.IOException;

/**
 * 文件工具类（AEC 精简版，来源 RuoYi 官方 FileUtils）。
 * 仅保留 ExcelUtil 图片导入所需的 writeImportBytes；移除 RuoYi 上传配置/异常类依赖。
 */
public class FileUtils
{
    /**
     * 写入导入的字节数据到临时文件，返回临时文件绝对路径。
     * 使用 JDK Files.createTempFile，行为等价于 RuoYi writeImportBytes。
     */
    public static String writeImportBytes(byte[] data) throws IOException
    {
        java.io.File tmp = java.io.File.createTempFile("aec-import-", ".tmp");
        java.nio.file.Files.write(tmp.toPath(), data);
        return tmp.getAbsolutePath();
    }
}
