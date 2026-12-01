package com.wangpan.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wangpan.common.BizException;
import com.wangpan.common.ErrorCode;
import com.wangpan.config.RecycleProperties;
import com.wangpan.dto.files.RecycleItemVO;
import com.wangpan.entity.FileEntity;
import com.wangpan.entity.Tenant;
import com.wangpan.mapper.FileMapper;
import com.wangpan.mapper.TenantMapper;
import com.wangpan.storage.StorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecycleService {

    private final FileMapper fileMapper;
    private final TenantMapper tenantMapper;
    private final StorageService storage;
    private final FileService fileService;
    private final RecycleProperties recycleProperties;
    private final TransactionTemplate transactionTemplate;

    public Page<RecycleItemVO> list(long tenantId, String keyword, int page, int size) {
        Set<Long> recycledIds = recycledIdSet(tenantId);
        Page<FileEntity> result = fileMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<FileEntity>()
                        .eq(FileEntity::getTenantId, tenantId)
                        .eq(FileEntity::getStatus, FileEntity.STATUS_RECYCLED)
                        .notIn(!recycledIds.isEmpty(), FileEntity::getParentId, recycledIds)
                        .like(StringUtils.hasText(keyword), FileEntity::getName, keyword)
                        .orderByDesc(FileEntity::getDeletedAt)
                        .orderByDesc(FileEntity::getId));
        Page<RecycleItemVO> vo = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        Map<Long, String> parentNames = parentNamesOf(tenantId, result.getRecords());
        vo.setRecords(result.getRecords().stream()
                .map(f -> toVO(f, parentNames))
                .toList());
        return vo;
    }

    public RecycleRestoreResult restore(long tenantId, Long id) {
        FileEntity root = requireRecycled(tenantId, id);
        List<FileEntity> descendants = collectRecycledDescendants(tenantId, root.getId());
        long targetParentId = resolveTargetParent(tenantId, root.getOriginalParentId());
        List<Long> restoredIds = new ArrayList<>();
        restoredIds.add(root.getId());
        descendants.forEach(d -> restoredIds.add(d.getId()));

        String topName = fileService.uniqueName(tenantId, targetParentId, root.getName(), root.getType(), root.getId());
        transactionTemplate.execute(status -> {
            root.setName(topName);
            root.setParentId(targetParentId);
            applyRestored(root);
            fileMapper.update(null, restoreWrapper(root));
            for (FileEntity descendant : descendants) {
                applyRestored(descendant);
                fileMapper.update(null, restoreWrapper(descendant));
            }
            return null;
        });
        return new RecycleRestoreResult(restoredIds.size(), targetParentId);
    }

    public void purge(long tenantId, Long id) {
        FileEntity root = requireRecycled(tenantId, id);
        purgeRoot(tenantId, root);
    }

    public int clear(long tenantId) {
        int removed = 0;
        List<FileEntity> roots = topRecycledItems(tenantId, null);
        for (FileEntity root : roots) {
            List<FileEntity> descendants = collectRecycledDescendants(tenantId, root.getId());
            removed += 1 + descendants.size();
            purgeRoot(tenantId, root);
        }
        return removed;
    }

    public int purgeExpired(long tenantId) {
        LocalDateTime threshold = LocalDateTime.now().minusDays(recycleProperties.getRetentionDays());
        List<FileEntity> expired = fileMapper.selectList(new LambdaQueryWrapper<FileEntity>()
                .eq(FileEntity::getTenantId, tenantId)
                .eq(FileEntity::getStatus, FileEntity.STATUS_RECYCLED)
                .lt(FileEntity::getDeletedAt, threshold));
        int removed = 0;
        for (FileEntity item : expired) {
            removed += 1 + collectRecycledDescendants(tenantId, item.getId()).size();
            purgeRoot(tenantId, item);
        }
        return removed;
    }

    private void purgeRoot(long tenantId, FileEntity root) {
        List<FileEntity> descendants = collectRecycledDescendants(tenantId, root.getId());
        List<FileEntity> targets = new ArrayList<>();
        targets.add(root);
        targets.addAll(descendants);
        List<Long> targetIds = targets.stream().map(FileEntity::getId).toList();
        long sizeSum = targets.stream()
                .filter(t -> t.getType() == FileEntity.TYPE_FILE)
                .mapToLong(FileEntity::getSize)
                .sum();
        List<String> paths = targets.stream()
                .filter(t -> t.getType() == FileEntity.TYPE_FILE && StringUtils.hasText(t.getStoragePath()))
                .map(FileEntity::getStoragePath)
                .distinct()
                .toList();
        List<String> deletable = paths.stream()
                .filter(path -> !isReferenced(tenantId, path, targetIds))
                .toList();
        transactionTemplate.execute(status -> {
            if (sizeSum > 0) {
                tenantMapper.update(null, new LambdaUpdateWrapper<Tenant>()
                        .eq(Tenant::getId, tenantId)
                        .setSql("capacity_used = GREATEST(capacity_used - " + sizeSum + ", 0)"));
            }
            fileMapper.deleteBatchIds(targetIds);
            return null;
        });
        deletable.forEach(path -> {
            try {
                storage.delete(path);
            } catch (RuntimeException e) {
                log.warn("回收站物理文件删除失败: {}", path, e);
            }
        });
    }

    private boolean isReferenced(long tenantId, String path, List<Long> excludeIds) {
        return fileMapper.selectCount(new LambdaQueryWrapper<FileEntity>()
                .eq(FileEntity::getTenantId, tenantId)
                .eq(FileEntity::getStoragePath, path)
                .in(FileEntity::getStatus, FileEntity.STATUS_NORMAL, FileEntity.STATUS_RECYCLED)
                .notIn(FileEntity::getId, excludeIds)) > 0;
    }

    private void applyRestored(FileEntity file) {
        file.setStatus(FileEntity.STATUS_NORMAL);
        file.setDeletedAt(null);
        file.setOriginalParentId(null);
    }

    private LambdaUpdateWrapper<FileEntity> restoreWrapper(FileEntity file) {
        LambdaUpdateWrapper<FileEntity> wrapper = new LambdaUpdateWrapper<FileEntity>()
                .eq(FileEntity::getId, file.getId())
                .eq(FileEntity::getTenantId, file.getTenantId())
                .set(FileEntity::getStatus, FileEntity.STATUS_NORMAL)
                .set(FileEntity::getDeletedAt, null)
                .set(FileEntity::getOriginalParentId, null);
        if (file.getName() != null) {
            wrapper.set(FileEntity::getName, file.getName());
        }
        if (file.getParentId() != null) {
            wrapper.set(FileEntity::getParentId, file.getParentId());
        }
        return wrapper;
    }

    private long resolveTargetParent(long tenantId, Long originalParentId) {
        if (originalParentId == null || originalParentId <= 0) {
            return 0;
        }
        FileEntity parent = fileMapper.selectById(originalParentId);
        if (parent == null || !parent.getTenantId().equals(tenantId)
                || parent.getStatus() != FileEntity.STATUS_NORMAL
                || parent.getType() != FileEntity.TYPE_DIRECTORY) {
            return 0;
        }
        return parent.getId();
    }

    private FileEntity requireRecycled(long tenantId, Long id) {
        FileEntity file = fileMapper.selectById(id);
        if (file == null || !file.getTenantId().equals(tenantId)) {
            throw BizException.of(ErrorCode.NOT_FOUND, "文件不存在");
        }
        if (file.getStatus() != FileEntity.STATUS_RECYCLED) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "文件不在回收站中");
        }
        return file;
    }

    private List<FileEntity> collectRecycledDescendants(long tenantId, Long rootId) {
        List<FileEntity> all = new ArrayList<>();
        List<Long> frontier = List.of(rootId);
        while (!frontier.isEmpty()) {
            List<FileEntity> children = fileMapper.selectList(new LambdaQueryWrapper<FileEntity>()
                    .eq(FileEntity::getTenantId, tenantId)
                    .eq(FileEntity::getStatus, FileEntity.STATUS_RECYCLED)
                    .in(FileEntity::getParentId, frontier));
            frontier = children.stream().map(FileEntity::getId).toList();
            all.addAll(children);
        }
        return all;
    }

    private Set<Long> recycledIdSet(long tenantId) {
        return fileMapper.selectList(new LambdaQueryWrapper<FileEntity>()
                        .eq(FileEntity::getTenantId, tenantId)
                        .eq(FileEntity::getStatus, FileEntity.STATUS_RECYCLED)
                        .select(FileEntity::getId))
                .stream().map(FileEntity::getId).collect(Collectors.toSet());
    }

    private List<FileEntity> topRecycledItems(long tenantId, String keyword) {
        Set<Long> recycledIds = recycledIdSet(tenantId);
        return fileMapper.selectList(new LambdaQueryWrapper<FileEntity>()
                .eq(FileEntity::getTenantId, tenantId)
                .eq(FileEntity::getStatus, FileEntity.STATUS_RECYCLED)
                .notIn(!recycledIds.isEmpty(), FileEntity::getParentId, recycledIds)
                .like(StringUtils.hasText(keyword), FileEntity::getName, keyword)
                .orderByDesc(FileEntity::getDeletedAt));
    }

    private RecycleItemVO toVO(FileEntity file, Map<Long, String> parentNames) {
        return RecycleItemVO.builder()
                .id(file.getId())
                .name(file.getName())
                .type(file.getType())
                .size(file.getSize())
                .mimeType(file.getMimeType())
                .originalParentId(file.getOriginalParentId())
                .originalParentName(file.getOriginalParentId() == null ? null : parentNames.get(file.getOriginalParentId()))
                .deletedAt(file.getDeletedAt())
                .remainingDays(remainingDays(file.getDeletedAt()))
                .build();
    }

    private Map<Long, String> parentNamesOf(long tenantId, List<FileEntity> pageRecords) {
        Set<Long> parentIds = pageRecords.stream()
                .map(FileEntity::getOriginalParentId)
                .filter(pid -> pid != null && pid > 0)
                .collect(Collectors.toSet());
        if (parentIds.isEmpty()) {
            return Map.of();
        }
        return fileMapper.selectList(new LambdaQueryWrapper<FileEntity>()
                        .eq(FileEntity::getTenantId, tenantId)
                        .eq(FileEntity::getType, FileEntity.TYPE_DIRECTORY)
                        .eq(FileEntity::getStatus, FileEntity.STATUS_NORMAL)
                        .in(FileEntity::getId, parentIds))
                .stream().collect(Collectors.toMap(FileEntity::getId, FileEntity::getName, (a, b) -> a));
    }

    private long remainingDays(LocalDateTime deletedAt) {
        if (deletedAt == null) {
            return 0;
        }
        long used = ChronoUnit.DAYS.between(deletedAt, LocalDateTime.now());
        return Math.max(0, recycleProperties.getRetentionDays() - used);
    }

    public record RecycleRestoreResult(int restoredCount, long targetParentId) {
    }
}
