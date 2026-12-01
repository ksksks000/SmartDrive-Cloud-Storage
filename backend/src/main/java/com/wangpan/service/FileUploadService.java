package com.wangpan.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.wangpan.common.BizException;
import com.wangpan.common.ErrorCode;
import com.wangpan.config.UploadProperties;
import com.wangpan.dto.files.InitUploadResponse;
import com.wangpan.entity.FileEntity;
import com.wangpan.entity.Tenant;
import com.wangpan.mapper.FileMapper;
import com.wangpan.mapper.TenantMapper;
import com.wangpan.storage.StorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.DigestUtils;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.DigestInputStream;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class FileUploadService {

    private static final Set<String> BLOCKED_EXTENSIONS = Set.of("exe", "bat", "cmd", "sh");
    private static final String UPLOAD_KEY_PREFIX = "wangpan:upload:";
    private static final String UPLOAD_IDX_PREFIX = "wangpan:upload:idx:";
    private static final Duration UPLOAD_TTL = Duration.ofHours(24);
    private static final Duration UPLOAD_LOCK_TTL = Duration.ofMinutes(10);
    private static final Pattern UPLOAD_ID_PATTERN = Pattern.compile("^[a-f0-9]{32}$");

    private final FileMapper fileMapper;
    private final TenantMapper tenantMapper;
    private final StorageService storage;
    private final StringRedisTemplate redis;
    private final UploadProperties uploadProperties;
    private final FileService fileService;
    private final TransactionTemplate transactionTemplate;

    public Long directUpload(long tenantId, long uploaderId, long parentDirId, String fileName, String md5, MultipartFile part) {
        fileService.validateName(fileName);
        if (part.getSize() <= 0) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "文件内容为空");
        }
        validateParentAndType(tenantId, parentDirId, fileName);
        if (part.getSize() > uploadProperties.getSmallFileThresholdBytes()) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "文件超过直传大小上限，请使用分片上传");
        }
        String md5Hex = StringUtils.hasText(md5) ? md5.toLowerCase() : null;
        Long instantId = tryInstantCreate(tenantId, uploaderId, parentDirId, fileName, md5Hex, part.getSize());
        if (instantId != null) {
            return instantId;
        }
        if (md5Hex == null) {
            try {
                md5Hex = DigestUtils.md5DigestAsHex(part.getInputStream());
            } catch (IOException e) {
                throw new IllegalStateException("读取上传内容失败", e);
            }
        }
        String relativePath = buildStoragePath(tenantId, extractExtension(fileName));
        try {
            storage.store(part.getInputStream(), relativePath);
        } catch (IOException e) {
            throw new IllegalStateException("读取上传内容失败", e);
        }
        try {
            return createRecordInTransaction(tenantId, uploaderId, parentDirId, fileName, md5Hex, part.getSize(), relativePath);
        } catch (RuntimeException e) {
            storage.delete(relativePath);
            throw e;
        }
    }

    public InitUploadResponse initUpload(long tenantId, long uploaderId, Long parentDirId, String fileName, long size, String md5) {
        fileService.validateName(fileName);
        if (size <= 0) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "文件内容为空");
        }
        validateParentAndType(tenantId, parentDirId, fileName);
        if (size > uploadProperties.getMaxFileSizeBytes()) {
            throw BizException.of(ErrorCode.FILE_TOO_LARGE, "文件超过单文件上限5GB");
        }
        String md5Hex = StringUtils.hasText(md5) ? md5.toLowerCase() : null;

        Long instantId = tryInstantCreate(tenantId, uploaderId, parentDirId, fileName, md5Hex, size);
        if (instantId != null) {
            return InitUploadResponse.builder()
                    .instant(true)
                    .fileId(instantId)
                    .chunkSize(uploadProperties.getChunkSizeBytes())
                    .uploadedChunks(List.of())
                    .build();
        }

        if (md5Hex != null) {
            String idxKey = UPLOAD_IDX_PREFIX + tenantId + ":" + md5Hex + ":" + size;
            String existingUploadId = redis.opsForValue().get(idxKey);
            if (existingUploadId != null) {
                if (Boolean.TRUE.equals(redis.hasKey(UPLOAD_KEY_PREFIX + existingUploadId))) {
                    Set<String> done = redis.opsForSet().members(UPLOAD_KEY_PREFIX + existingUploadId + ":done");
                    List<Integer> chunks = done == null ? List.of() : done.stream().map(Integer::parseInt).sorted().toList();
                    return InitUploadResponse.builder()
                            .uploadId(existingUploadId)
                            .instant(false)
                            .chunkSize(uploadProperties.getChunkSizeBytes())
                            .uploadedChunks(chunks)
                            .build();
                }
                redis.delete(idxKey);
            }
        }

        long totalChunks = totalChunks(size);
        String uploadId = UUID.randomUUID().toString().replace("-", "");
        Map<String, String> task = new HashMap<>();
        task.put("fileName", fileName);
        task.put("size", String.valueOf(size));
        task.put("totalChunks", String.valueOf(totalChunks));
        task.put("md5", md5Hex == null ? "" : md5Hex);
        task.put("tenantId", String.valueOf(tenantId));
        task.put("uploaderId", String.valueOf(uploaderId));
        task.put("parentDirId", String.valueOf(parentDirId));
        redis.opsForHash().putAll(UPLOAD_KEY_PREFIX + uploadId, task);
        redis.expire(UPLOAD_KEY_PREFIX + uploadId, UPLOAD_TTL);
        if (md5Hex != null) {
            redis.opsForValue().set(UPLOAD_IDX_PREFIX + tenantId + ":" + md5Hex + ":" + size, uploadId, UPLOAD_TTL);
        }
        return InitUploadResponse.builder()
                .uploadId(uploadId)
                .instant(false)
                .chunkSize(uploadProperties.getChunkSizeBytes())
                .uploadedChunks(List.of())
                .build();
    }

    public void chunkUpload(long tenantId, String uploadId, int index, MultipartFile part) {
        requireValidUploadId(uploadId);
        Map<Object, Object> task = loadTask(tenantId, uploadId);
        long totalChunks = Long.parseLong((String) task.get("totalChunks"));
        if (index < 0 || index >= totalChunks) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "分片序号超出范围");
        }
        if (part.getSize() > uploadProperties.getChunkSizeBytes()) {
            throw BizException.of(ErrorCode.FILE_TOO_LARGE, "单片大小超过上限");
        }
        try {
            storage.store(part.getInputStream(), "tmp/" + uploadId + "/" + index);
        } catch (IOException e) {
            throw new IllegalStateException("读取分片内容失败", e);
        }
        redis.opsForSet().add(UPLOAD_KEY_PREFIX + uploadId + ":done", String.valueOf(index));
        redis.expire(UPLOAD_KEY_PREFIX + uploadId, UPLOAD_TTL);
        redis.expire(UPLOAD_KEY_PREFIX + uploadId + ":done", UPLOAD_TTL);
    }

    public Long mergeUpload(long tenantId, String uploadId) {
        requireValidUploadId(uploadId);
        Map<Object, Object> task = loadTask(tenantId, uploadId);
        int totalChunks = Integer.parseInt((String) task.get("totalChunks"));
        Set<String> done = redis.opsForSet().members(UPLOAD_KEY_PREFIX + uploadId + ":done");
        int doneCount = done == null ? 0 : done.size();
        if (doneCount < totalChunks) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "分片未上传完整，已传 " + doneCount + "/" + totalChunks);
        }

        String fileName = (String) task.get("fileName");
        long size = Long.parseLong((String) task.get("size"));
        long uploaderId = Long.parseLong((String) task.get("uploaderId"));
        long parentDirId = Long.parseLong((String) task.get("parentDirId"));
        String md5Hex = (String) task.get("md5");

        String lockKey = UPLOAD_KEY_PREFIX + uploadId + ":lock";
        Boolean locked = redis.opsForValue().setIfAbsent(lockKey, "1", UPLOAD_LOCK_TTL);
        if (!Boolean.TRUE.equals(locked)) {
            throw BizException.of(ErrorCode.CONFLICT, "合并请求正在处理，请勿重复提交");
        }
        try {
            return mergeInLock(uploadId, tenantId, totalChunks, fileName, size, uploaderId, parentDirId, md5Hex);
        } finally {
            redis.delete(lockKey);
        }
    }

    private Long mergeInLock(String uploadId, long tenantId, int totalChunks, String fileName,
                             long size, long uploaderId, long parentDirId, String md5Hex) {
        String relativePath = buildStoragePath(tenantId, extractExtension(fileName));
        try {
            InputStream source = new ChunkedInputStream(uploadId, totalChunks);
            MessageDigest digest = null;
            if (StringUtils.hasText(md5Hex)) {
                digest = MessageDigest.getInstance("MD5");
                source = new DigestInputStream(source, digest);
            }
            storage.store(source, relativePath);
            if (digest != null && !HexFormat.of().formatHex(digest.digest()).equals(md5Hex)) {
                throw BizException.of(ErrorCode.BAD_REQUEST, "文件MD5校验失败");
            }
            if (storage.sizeOf(relativePath) != size) {
                throw BizException.of(ErrorCode.BAD_REQUEST, "文件大小校验失败");
            }
            return createRecordInTransaction(tenantId, uploaderId, parentDirId, fileName,
                    StringUtils.hasText(md5Hex) ? md5Hex : null, size, relativePath);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        } catch (RuntimeException e) {
            storage.delete(relativePath);
            throw e;
        } finally {
            cleanupTask(uploadId, totalChunks, tenantId, md5Hex, size);
        }
    }

    private void requireValidUploadId(String uploadId) {
        if (uploadId == null || !UPLOAD_ID_PATTERN.matcher(uploadId).matches()) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "上传任务ID非法");
        }
    }

    private Map<Object, Object> loadTask(long tenantId, String uploadId) {
        String taskKey = UPLOAD_KEY_PREFIX + uploadId;
        Map<Object, Object> task = redis.opsForHash().entries(taskKey);
        if (task.isEmpty()) {
            throw BizException.of(ErrorCode.NOT_FOUND, "上传任务不存在或已过期");
        }
        if (!String.valueOf(tenantId).equals(task.get("tenantId"))) {
            throw BizException.of(ErrorCode.FORBIDDEN, "无权访问该上传任务");
        }
        return task;
    }

    private Long createRecordInTransaction(long tenantId, long uploaderId, long parentDirId,
                                           String fileName, String md5Hex, long size, String relativePath) {
        return transactionTemplate.execute(status -> {
            allocateQuota(tenantId, size);
            FileEntity record = new FileEntity();
            record.setTenantId(tenantId);
            record.setUploaderId(uploaderId);
            record.setParentId(parentDirId);
            record.setName(fileService.uniqueName(tenantId, parentDirId, fileName, FileEntity.TYPE_FILE, null));
            record.setType(FileEntity.TYPE_FILE);
            record.setSize(size);
            record.setStoragePath(relativePath);
            record.setMd5(md5Hex);
            record.setMimeType(guessMimeType(fileName));
            record.setStatus(FileEntity.STATUS_NORMAL);
            fileMapper.insert(record);
            return record.getId();
        });
    }

    private Long tryInstantCreate(long tenantId, long uploaderId, long parentDirId, String fileName, String md5Hex, long size) {
        if (md5Hex == null) {
            return null;
        }
        FileEntity source = fileMapper.selectOne(new LambdaQueryWrapper<FileEntity>()
                .eq(FileEntity::getTenantId, tenantId)
                .eq(FileEntity::getMd5, md5Hex)
                .eq(FileEntity::getType, FileEntity.TYPE_FILE)
                .eq(FileEntity::getStatus, FileEntity.STATUS_NORMAL)
                .eq(FileEntity::getSize, size)
                .isNotNull(FileEntity::getStoragePath)
                .last("limit 1"));
        if (source == null) {
            return null;
        }
        return transactionTemplate.execute(status -> {
            allocateQuota(tenantId, size);
            FileEntity record = new FileEntity();
            record.setTenantId(tenantId);
            record.setUploaderId(uploaderId);
            record.setParentId(parentDirId);
            record.setName(fileService.uniqueName(tenantId, parentDirId, fileName, FileEntity.TYPE_FILE, null));
            record.setType(FileEntity.TYPE_FILE);
            record.setSize(size);
            record.setStoragePath(source.getStoragePath());
            record.setMd5(md5Hex);
            record.setMimeType(source.getMimeType());
            record.setStatus(FileEntity.STATUS_NORMAL);
            fileMapper.insert(record);
            return record.getId();
        });
    }

    private void allocateQuota(long tenantId, long size) {
        int updated = tenantMapper.update(null, new LambdaUpdateWrapper<Tenant>()
                .setSql("capacity_used = capacity_used + " + size)
                .eq(Tenant::getId, tenantId)
                .apply("capacity_used + {0} <= capacity_total", size));
        if (updated == 0) {
            throw BizException.of(ErrorCode.QUOTA_EXCEEDED, "租户容量不足");
        }
    }

    private void validateParentAndType(long tenantId, long parentDirId, String fileName) {
        fileService.getOwnedDir(tenantId, parentDirId);
        String ext = extractExtension(fileName);
        if (BLOCKED_EXTENSIONS.contains(ext)) {
            throw BizException.of(ErrorCode.TYPE_FORBIDDEN, "不允许上传该类型文件");
        }
    }

    private long totalChunks(long size) {
        long chunkSize = uploadProperties.getChunkSizeBytes();
        return (size + chunkSize - 1) / chunkSize;
    }

    private String buildStoragePath(long tenantId, String ext) {
        String month = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        String name = UUID.randomUUID().toString().replace("-", "");
        return tenantId + "/" + month + "/" + name + (ext.isEmpty() ? "" : "." + ext);
    }

    private String extractExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot <= 0 || dot == fileName.length() - 1) {
            return "";
        }
        String ext = fileName.substring(dot + 1).toLowerCase();
        return ext.matches("[a-z0-9]{1,16}") ? ext : "bin";
    }

    private String guessMimeType(String fileName) {
        String guess = URLConnection.guessContentTypeFromName(fileName);
        return guess == null ? "application/octet-stream" : guess;
    }

    private void cleanupTask(String uploadId, int totalChunks, long tenantId, String md5Hex, long size) {
        List<String> keys = new ArrayList<>();
        keys.add(UPLOAD_KEY_PREFIX + uploadId);
        keys.add(UPLOAD_KEY_PREFIX + uploadId + ":done");
        for (int i = 0; i < totalChunks; i++) {
            storage.delete("tmp/" + uploadId + "/" + i);
        }
        if (StringUtils.hasText(md5Hex)) {
            keys.add(UPLOAD_IDX_PREFIX + tenantId + ":" + md5Hex + ":" + size);
        }
        redis.delete(keys);
    }

    private class ChunkedInputStream extends InputStream {

        private final String uploadId;
        private final int totalChunks;
        private int index;
        private InputStream current;

        private ChunkedInputStream(String uploadId, int totalChunks) {
            this.uploadId = uploadId;
            this.totalChunks = totalChunks;
        }

        @Override
        public int read() throws IOException {
            while (true) {
                if (current == null) {
                    if (index >= totalChunks) {
                        return -1;
                    }
                    current = storage.open("tmp/" + uploadId + "/" + index++);
                }
                int b = current.read();
                if (b != -1) {
                    return b;
                }
                closeCurrent();
            }
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            while (true) {
                if (current == null) {
                    if (index >= totalChunks) {
                        return -1;
                    }
                    current = storage.open("tmp/" + uploadId + "/" + index++);
                }
                int n = current.read(buffer, offset, length);
                if (n != -1) {
                    return n;
                }
                closeCurrent();
            }
        }

        @Override
        public void close() throws IOException {
            closeCurrent();
        }

        private void closeCurrent() throws IOException {
            if (current != null) {
                current.close();
                current = null;
            }
        }
    }
}

