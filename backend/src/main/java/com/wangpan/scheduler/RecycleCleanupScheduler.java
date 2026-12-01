package com.wangpan.scheduler;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wangpan.entity.FileEntity;
import com.wangpan.mapper.FileMapper;
import com.wangpan.service.RecycleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class RecycleCleanupScheduler {

    private final FileMapper fileMapper;
    private final RecycleService recycleService;

    @Scheduled(cron = "${wangpan.recycle.cleanup-cron:0 0 3 * * ?}")
    public void cleanupExpired() {
        List<Object> values = fileMapper.selectObjs(new LambdaQueryWrapper<FileEntity>()
                .select(FileEntity::getTenantId)
                .eq(FileEntity::getStatus, FileEntity.STATUS_RECYCLED)
                .groupBy(FileEntity::getTenantId));
        for (Object value : values) {
            if (!(value instanceof Long tenantId)) {
                continue;
            }
            try {
                int removed = recycleService.purgeExpired(tenantId);
                if (removed > 0) {
                    log.info("回收站自动清理完成: tenantId={}, removed={}", tenantId, removed);
                }
            } catch (RuntimeException e) {
                log.error("回收站自动清理失败: tenantId={}", tenantId, e);
            }
        }
    }
}
