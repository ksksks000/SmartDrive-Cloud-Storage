package com.wangpan.storage;

import com.wangpan.config.UploadProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

@Slf4j
@Service
public class LocalStorageService implements StorageService {

    private final Path baseDir;

    public LocalStorageService(UploadProperties properties) {
        this.baseDir = Paths.get(properties.getBaseDir()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(baseDir);
        } catch (IOException e) {
            throw new IllegalStateException("无法创建存储目录: " + baseDir, e);
        }
    }

    @Override
    public String store(InputStream in, String relativePath) {
        Path target = resolveSafe(relativePath);
        try (InputStream input = in) {
            Files.createDirectories(target.getParent());
            Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new IllegalStateException("文件落盘失败: " + relativePath, e);
        }
        return relativePath;
    }

    @Override
    public InputStream open(String relativePath) {
        try {
            return Files.newInputStream(resolveSafe(relativePath));
        } catch (IOException e) {
            throw new IllegalStateException("文件读取失败: " + relativePath, e);
        }
    }

    @Override
    public void delete(String relativePath) {
        try {
            Files.deleteIfExists(resolveSafe(relativePath));
        } catch (IOException e) {
            log.warn("文件删除失败(留给对账清理): {}", relativePath, e);
        }
    }

    @Override
    public boolean exists(String relativePath) {
        return Files.exists(resolveSafe(relativePath));
    }

    @Override
    public long sizeOf(String relativePath) {
        try {
            return Files.size(resolveSafe(relativePath));
        } catch (IOException e) {
            throw new IllegalStateException("读取文件大小失败: " + relativePath, e);
        }
    }

    private Path resolveSafe(String relativePath) {
        if (relativePath == null || relativePath.isBlank()
                || relativePath.contains("..") || relativePath.contains("\\")
                || relativePath.startsWith("/") || relativePath.length() > 512) {
            throw new IllegalArgumentException("非法的存储路径");
        }
        Path target = baseDir.resolve(relativePath).normalize();
        if (!target.startsWith(baseDir)) {
            throw new IllegalArgumentException("非法的存储路径");
        }
        return target;
    }
}

