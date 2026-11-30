package com.wimoor.common.service.util;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import com.wimoor.common.service.ObjectHandler;

import cn.hutool.core.util.StrUtil;
import lombok.Setter;

/**
 * 本地磁盘存储后端。
 *
 * 作为不依赖 OSS/MinIO/FTP 的兜底方案：当 local.enabled=true 时，
 * StorageService 会优先使用它，把图片等对象写到服务器本地目录，
 * 由 nginx 以静态目录对外暴露（location 前缀对应 local.urlPrefix）。
 *
 * 以后要切回 OSS，只需把 local.enabled=false 并配置真实的 aliyun.* 即可。
 */
@Component
@ConfigurationProperties(prefix = "local")
public class LocalDiskApiUtil {

    /** 是否启用本地磁盘存储 */
    @Setter
    private Boolean enabled;

    /** 本地根目录，例如 /home/ubuntu/wimoor-files */
    @Setter
    private String baseDir;

    /** 对象子目录（bucket 名），例如 localdisk；注意不要包含 "photo" 子串 */
    @Setter
    private String bucketName = "localdisk";

    /** 对外访问前缀，例如 https://esmorah.com/photo */
    @Setter
    private String urlPrefix;

    public boolean isRun() {
        return Boolean.TRUE.equals(enabled) && StrUtil.isNotBlank(baseDir);
    }

    /**
     * 计算对象在磁盘上的绝对路径，并阻止 ../ 路径穿越。
     */
    private Path resolve(String bucketName, String objectName) throws IOException {
        Path root = Paths.get(baseDir).toAbsolutePath().normalize();
        String safeObject = objectName == null ? "" : objectName.replace('\\', '/');
        while (safeObject.startsWith("/")) {
            safeObject = safeObject.substring(1);
        }
        Path target = root.resolve(bucketName == null ? "" : bucketName).resolve(safeObject).normalize();
        if (!target.startsWith(root)) {
            throw new IOException("Illegal object path: " + objectName);
        }
        return target;
    }

    public Boolean putObject(String bucketName, String objectName, InputStream stream) {
        if (!isRun()) {
            return false;
        }
        try {
            Path target = resolve(bucketName, objectName);
            Path parent = target.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.copy(stream, target, StandardCopyOption.REPLACE_EXISTING);
            return Files.exists(target) && Files.size(target) >= 0;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    public void removeObject(String bucketName, String objectName) {
        if (!isRun()) {
            return;
        }
        try {
            Path target = resolve(bucketName, objectName);
            Files.deleteIfExists(target);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void getObject(String bucketName, String objectName, ObjectHandler handler, Map<String, Object> param) {
        if (!isRun()) {
            return;
        }
        try {
            Path target = resolve(bucketName, objectName);
            if (!Files.exists(target)) {
                return;
            }
            try (InputStream in = new FileInputStream(target.toFile())) {
                handler.treatReader(in, param);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public String getBucketName() {
        return bucketName;
    }

    public String getBucketPath() {
        return urlPrefix;
    }
}
