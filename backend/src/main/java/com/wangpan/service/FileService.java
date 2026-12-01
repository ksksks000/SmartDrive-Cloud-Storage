package com.wangpan.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wangpan.common.BizException;
import com.wangpan.common.ErrorCode;
import com.wangpan.dto.files.BreadcrumbItemVO;
import com.wangpan.dto.files.FileItemVO;
import com.wangpan.dto.files.MkdirRequest;
import com.wangpan.dto.files.MoveRequest;
import com.wangpan.dto.files.RenameRequest;
import com.wangpan.entity.FileEntity;
import com.wangpan.mapper.FileMapper;
import com.wangpan.storage.StorageService;
import com.wangpan.security.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class FileService {

    private static final Pattern NAME_PATTERN = Pattern.compile("^[^\\x00-\\x1f/\\\\<>:\"|?*]{1,255}$");
    private static final int MAX_PATH_DEPTH = 64;
    private static final Set<String> FILE_TYPE_KEYS = Set.of("image", "video", "audio", "doc", "archive", "other");

    private final FileMapper fileMapper;
    private final StorageService storage;

    public Page<FileItemVO> list(long tenantId, long parentId, int page, int size) {
        Page<FileEntity> result = fileMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<FileEntity>()
                        .eq(FileEntity::getTenantId, tenantId)
                        .eq(FileEntity::getParentId, parentId)
                        .eq(FileEntity::getStatus, FileEntity.STATUS_NORMAL)
                        .orderByAsc(FileEntity::getType)
                        .orderByAsc(FileEntity::getName));
        Page<FileItemVO> vo = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        vo.setRecords(result.getRecords().stream().map(f -> FileItemVO.builder()
                .id(f.getId())
                .parentId(f.getParentId())
                .name(f.getName())
                .type(f.getType())
                .size(f.getSize())
                .mimeType(f.getMimeType())
                .updatedAt(f.getUpdatedAt())
                .build()).toList());
        return vo;
    }

    public Page<FileItemVO> search(long tenantId, String keyword, String type, int page, int size) {
        String normalized = keyword == null ? "" : keyword.trim();
        if (normalized.isEmpty()) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "搜索关键字不能为空");
        }
        if (normalized.length() > 64) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "搜索关键字过长");
        }
        String selectedType = type == null || type.isBlank() ? null : type.toLowerCase();
        if (selectedType != null && !FILE_TYPE_KEYS.contains(selectedType)) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "文件类型无效");
        }
        List<FileEntity> matched = fileMapper.selectList(new LambdaQueryWrapper<FileEntity>()
                .eq(FileEntity::getTenantId, tenantId)
                .eq(FileEntity::getStatus, FileEntity.STATUS_NORMAL)
                .eq(FileEntity::getType, FileEntity.TYPE_FILE)
                .like(FileEntity::getName, likePattern(normalized))
                .orderByDesc(FileEntity::getUpdatedAt)
                .orderByDesc(FileEntity::getId));
        List<FileEntity> filtered = selectedType == null
                ? matched
                : matched.stream().filter(file -> selectedType.equals(extensionType(file.getName()))).toList();
        int fromIndex = (page - 1) * size;
        Page<FileItemVO> result = new Page<>(page, size, filtered.size());
        if (fromIndex >= filtered.size()) {
            result.setRecords(List.of());
            return result;
        }
        result.setRecords(filtered.subList(fromIndex, Math.min(fromIndex + size, filtered.size())).stream()
                .map(f -> FileItemVO.builder()
                        .id(f.getId())
                        .parentId(f.getParentId())
                        .name(f.getName())
                        .type(f.getType())
                        .size(f.getSize())
                        .mimeType(f.getMimeType())
                        .updatedAt(f.getUpdatedAt())
                        .build())
                .toList());
        return result;
    }

    public List<BreadcrumbItemVO> breadcrumb(long tenantId, long dirId) {
        List<BreadcrumbItemVO> path = new ArrayList<>();
        path.add(new BreadcrumbItemVO(0L, "全部文件"));
        if (dirId == 0) {
            return path;
        }
        FileEntity current = getOwned(tenantId, dirId);
        if (current.getType() != FileEntity.TYPE_DIRECTORY) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "目标不是目录");
        }
        List<BreadcrumbItemVO> chain = new ArrayList<>();
        int depth = 0;
        while (current != null) {
            if (depth++ >= MAX_PATH_DEPTH) {
                throw BizException.of(ErrorCode.BAD_REQUEST, "目录层级异常");
            }
            chain.add(new BreadcrumbItemVO(current.getId(), current.getName()));
            if (current.getParentId() == 0) {
                break;
            }
            current = getOwned(tenantId, current.getParentId());
        }
        for (int i = chain.size() - 1; i >= 0; i--) {
            path.add(chain.get(i));
        }
        return path;
    }

    public Long mkdir(long tenantId, long uploaderId, MkdirRequest request) {
        validateName(request.getName());
        if (request.getParentId() != 0) {
            FileEntity parent = getOwnedDir(tenantId, request.getParentId());
            requireStatusNormal(parent);
        }
        String name = uniqueName(tenantId, request.getParentId(), request.getName(), FileEntity.TYPE_DIRECTORY, null);
        FileEntity dir = new FileEntity();
        dir.setTenantId(tenantId);
        dir.setUploaderId(uploaderId);
        dir.setParentId(request.getParentId());
        dir.setName(name);
        dir.setType(FileEntity.TYPE_DIRECTORY);
        dir.setSize(0L);
        dir.setStatus(FileEntity.STATUS_NORMAL);
        fileMapper.insert(dir);
        return dir.getId();
    }

    public void rename(long tenantId, RenameRequest request) {
        validateName(request.getName());
        FileEntity file = getOwned(tenantId, request.getId());
        requireStatusNormal(file);
        if (file.getParentId() == 0) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "根目录不能重命名");
        }
        String name = uniqueName(tenantId, file.getParentId(), request.getName(), file.getType(), file.getId());
        file.setName(name);
        fileMapper.updateById(file);
    }

    public void move(long tenantId, MoveRequest request) {
        FileEntity file = getOwned(tenantId, request.getId());
        requireStatusNormal(file);
        if (file.getParentId() == 0) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "根目录不能移动");
        }
        if (request.getTargetParentId().equals(request.getId())) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "不能移动到自身");
        }
        if (request.getTargetParentId() != 0) {
            FileEntity target = getOwnedDir(tenantId, request.getTargetParentId());
            requireStatusNormal(target);
            if (file.getType() == FileEntity.TYPE_DIRECTORY) {
                long cursor = target.getParentId();
                int depth = 0;
                while (cursor != 0) {
                    if (depth++ >= MAX_PATH_DEPTH) {
                        throw BizException.of(ErrorCode.BAD_REQUEST, "目录层级异常");
                    }
                    if (cursor == file.getId()) {
                        throw BizException.of(ErrorCode.BAD_REQUEST, "不能移动到自身子目录");
                    }
                    cursor = getOwned(tenantId, cursor).getParentId();
                }
            }
        }
        String name = uniqueName(tenantId, request.getTargetParentId(), file.getName(), file.getType(), file.getId());
        file.setParentId(request.getTargetParentId());
        file.setName(name);
        fileMapper.updateById(file);
    }

    public void softDelete(long tenantId, Long id) {
        FileEntity file = getOwned(tenantId, id);
        requireStatusNormal(file);
        List<Long> ids = new ArrayList<>();
        ids.add(file.getId());
        if (file.getType() == FileEntity.TYPE_DIRECTORY) {
            List<Long> frontier = List.of(file.getId());
            while (!frontier.isEmpty()) {
                List<FileEntity> children = fileMapper.selectList(new LambdaQueryWrapper<FileEntity>()
                        .eq(FileEntity::getTenantId, tenantId)
                        .eq(FileEntity::getStatus, FileEntity.STATUS_NORMAL)
                        .in(FileEntity::getParentId, frontier));
                frontier = children.stream()
                        .filter(c -> c.getType() == FileEntity.TYPE_DIRECTORY)
                        .map(FileEntity::getId)
                        .toList();
                children.forEach(c -> ids.add(c.getId()));
            }
        }
        fileMapper.update(null, new LambdaUpdateWrapper<FileEntity>()
                .in(FileEntity::getId, ids)
                .set(FileEntity::getStatus, FileEntity.STATUS_RECYCLED)
                .set(FileEntity::getDeletedAt, java.time.LocalDateTime.now())
                .setSql("original_parent_id = parent_id"));
    }

    public FileEntity getOwned(long tenantId, Long id) {
        FileEntity file = fileMapper.selectById(id);
        if (file == null || !file.getTenantId().equals(tenantId)) {
            throw BizException.of(ErrorCode.NOT_FOUND, "文件不存在");
        }
        return file;
    }

    public FileEntity getOwnedDir(long tenantId, Long id) {
        FileEntity file = getOwned(tenantId, id);
        if (file.getType() != FileEntity.TYPE_DIRECTORY) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "目标不是目录");
        }
        return file;
    }

    public FileEntity getDownloadable(long tenantId, Long id) {
        FileEntity file = getOwned(tenantId, id);
        if (file.getType() != FileEntity.TYPE_FILE || file.getStatus() != FileEntity.STATUS_NORMAL) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "文件不可下载");
        }
        return file;
    }

    private void requireStatusNormal(FileEntity file) {
        if (file.getStatus() != FileEntity.STATUS_NORMAL) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "文件不可用");
        }
    }

    public void validateName(String name) {
        if (name == null || !NAME_PATTERN.matcher(name).matches() || name.equals(".") || name.equals("..")) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "名称包含非法字符或为空");
        }
    }

    public String uniqueName(long tenantId, long parentId, String desired, int type, Long excludeId) {
        String candidate = desired;
        int seq = 1;
        while (nameExists(tenantId, parentId, candidate, type, excludeId)) {
            candidate = withSeq(desired, seq++);
        }
        return candidate;
    }

    private boolean nameExists(long tenantId, long parentId, String name, int type, Long excludeId) {
        LambdaQueryWrapper<FileEntity> wrapper = new LambdaQueryWrapper<FileEntity>()
                .eq(FileEntity::getTenantId, tenantId)
                .eq(FileEntity::getParentId, parentId)
                .eq(FileEntity::getType, type)
                .eq(FileEntity::getStatus, FileEntity.STATUS_NORMAL)
                .eq(FileEntity::getName, name);
        if (excludeId != null) {
            wrapper.ne(FileEntity::getId, excludeId);
        }
        return fileMapper.selectCount(wrapper) > 0;
    }

    private String withSeq(String desired, int seq) {
        int dot = desired.lastIndexOf('.');
        String suffix = " (" + seq + ")";
        if (dot > 0) {
            return desired.substring(0, dot) + suffix + desired.substring(dot);
        }
        return desired + suffix;
    }

    private String likePattern(String keyword) {
        return "%" + keyword.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }

    private String extensionType(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0) {
            return "other";
        }
        String extension = fileName.substring(dot + 1).toLowerCase();
        return switch (extension) {
            case "jpg", "jpeg", "png", "gif", "webp", "svg", "bmp" -> "image";
            case "mp4", "mov", "avi", "mkv", "webm" -> "video";
            case "mp3", "wav", "flac", "m4a", "ogg" -> "audio";
            case "doc", "docx", "xls", "xlsx", "ppt", "pptx", "pdf", "txt", "md", "csv" -> "doc";
            case "zip", "rar", "7z", "tar", "gz" -> "archive";
            default -> "other";
        };
    }
}

