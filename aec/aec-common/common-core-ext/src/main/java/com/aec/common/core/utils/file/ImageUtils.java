package com.aec.common.core.utils.file;

import javax.imageio.ImageIO;
import java.io.ByteArrayOutputStream;
import java.awt.image.BufferedImage;

/**
 * 图片工具类（AEC 精简版，来源 RuoYi 官方 ImageUtils）。
 * 仅保留 ExcelUtil 图片导入所需的 getImage。
 */
public class ImageUtils
{
    /** 读取本地图片为字节数组（PNG 格式） */
    public static byte[] getImage(String imagePath)
    {
        try
        {
            BufferedImage image = ImageIO.read(new java.io.File(imagePath));
            if (image == null)
            {
                return null;
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        }
        catch (Exception e)
        {
            return null;
        }
    }
}
