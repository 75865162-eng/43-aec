package com.aec.common.core.utils.file;

/**
 * 文件类型工具类（AEC 精简版，来源 RuoYi 官方 FileTypeUtils）。
 * 仅保留 ExcelUtil 所需的 getFileExtendName。
 */
public class FileTypeUtils
{
    /** 获取文件扩展名（不含点） */
    public static String getFileExtendName(String fileName)
    {
        if (fileName == null)
        {
            return "";
        }
        int idx = fileName.lastIndexOf('.');
        return idx >= 0 && idx < fileName.length() - 1 ? fileName.substring(idx + 1) : "";
    }

    /** 从字节数组判断文件扩展名（RuoYi 原版：按文件头魔数识别图片类型） */
    public static String getFileExtendName(byte[] data)
    {
        if (data == null || data.length < 4)
        {
            return "";
        }
        // PNG: 89 50 4E 47
        if ((data[0] & 0xFF) == 0x89 && data[1] == 0x50 && data[2] == 0x4E && data[3] == 0x47)
        {
            return "png";
        }
        // JPEG: FF D8 FF
        if ((data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8 && (data[2] & 0xFF) == 0xFF)
        {
            return "jpg";
        }
        // GIF: 47 49 46
        if (data[0] == 0x47 && data[1] == 0x49 && data[2] == 0x46)
        {
            return "gif";
        }
        // BMP: 42 4D
        if (data[0] == 0x42 && data[1] == 0x4D)
        {
            return "bmp";
        }
        return "";
    }
}
