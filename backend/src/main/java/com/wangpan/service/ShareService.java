package com.wangpan.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wangpan.common.BizException;
import com.wangpan.common.ErrorCode;
import com.wangpan.dto.shares.CreateShareRequest;
import com.wangpan.dto.shares.CreateShareResponse;
import com.wangpan.dto.shares.PublicShareVO;
import com.wangpan.dto.shares.ShareVO;
import com.wangpan.entity.FileEntity;
import com.wangpan.entity.Share;
import com.wangpan.mapper.FileMapper;
import com.wangpan.mapper.ShareMapper;
import com.wangpan.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ShareService {

    private static final Set<Integer> ALLOWED_EXPIRE_DAYS = Set.of(0, 1, 7, 30);

    private final ShareMapper shareMapper;
    private final FileMapper fileMapper;
    private final StorageService storage;

    public CreateShareResponse create(long tenantId, long sharerId, CreateShareRequest request) {
        if (request.getFileId() == null || request.getExpireDays() == null
                || !ALLOWED_EXPIRE_DAYS.contains(request.getExpireDays())) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "分享参数无效");
        }
        FileEntity file = fileMapper.selectById(request.getFileId());
        if (file == null || !file.getTenantId().equals(tenantId)) {
            throw BizException.of(ErrorCode.NOT_FOUND, "文件不存在");
        }
        if (file.getType() != FileEntity.TYPE_FILE || file.getStatus() != FileEntity.STATUS_NORMAL) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "文件不可分享");
        }
        String extractCode = StringUtils.hasText(request.getExtractCode())
                ? request.getExtractCode().trim() : null;
        if (extractCode != null && (extractCode.length() < 4 || extractCode.length() > 8)) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "提取码长度须为4-8位");
        }
        Share share = new Share();
        share.setTenantId(tenantId);
        share.setSharerId(sharerId);
        share.setFileId(file.getId());
        share.setShareCode(UUID.randomUUID().toString().replace("-", ""));
        share.setExtractCode(extractCode);
        share.setExpireAt(request.getExpireDays() == 0 ? null : LocalDateTime.now().plusDays(request.getExpireDays()));
        share.setStatus(Share.STATUS_ACTIVE);
        shareMapper.insert(share);
        return CreateShareResponse.builder()
                .shareCode(share.getShareCode())
                .shareUrl("/s/" + share.getShareCode())
                .extractCode(extractCode)
                .build();
    }

    public List<ShareVO> list(long tenantId, long sharerId) {
        List<Share> shares = shareMapper.selectList(new LambdaQueryWrapper<Share>()
                .eq(Share::getTenantId, tenantId)
                .eq(Share::getSharerId, sharerId)
                .orderByDesc(Share::getCreatedAt)
                .orderByDesc(Share::getId));
        Map<Long, FileEntity> fileMap = fileIds(shares).stream()
                .collect(Collectors.toMap(Function.identity(), fileMapper::selectById, (a, b) -> a));
        return shares.stream().map(share -> toVO(share, fileMap.get(share.getFileId()))).toList();
    }

    public void cancel(long tenantId, long sharerId, Long id) {
        Share share = getOwned(tenantId, sharerId, id);
        shareMapper.update(null, new LambdaUpdateWrapper<Share>()
                .eq(Share::getId, share.getId())
                .set(Share::getStatus, Share.STATUS_CANCELLED));
    }

    public void delete(long tenantId, long sharerId, Long id) {
        Share share = getOwned(tenantId, sharerId, id);
        shareMapper.deleteById(share.getId());
    }

    public int clearRemoved(long tenantId, long sharerId) {
        LocalDateTime now = LocalDateTime.now();
        List<Share> removed = shareMapper.selectList(new LambdaQueryWrapper<Share>()
                .eq(Share::getTenantId, tenantId)
                .eq(Share::getSharerId, sharerId)
                .and(query -> query.eq(Share::getStatus, Share.STATUS_CANCELLED)
                        .or().isNotNull(Share::getExpireAt).lt(Share::getExpireAt, now)));
        if (removed.isEmpty()) {
            return 0;
        }
        shareMapper.deleteBatchIds(removed.stream().map(Share::getId).toList());
        return removed.size();
    }

    public Share getAvailableByCode(String shareCode) {
        Share share = shareMapper.selectOne(new LambdaQueryWrapper<Share>().eq(Share::getShareCode, shareCode));
        if (share == null || !isAvailable(share)) {
            throw BizException.of(ErrorCode.NOT_FOUND, "分享不存在或已失效");
        }
        return share;
    }

    public FileEntity getSharedFile(Share share) {
        FileEntity file = fileMapper.selectById(share.getFileId());
        if (file == null || file.getStatus() != FileEntity.STATUS_NORMAL) {
            throw BizException.of(ErrorCode.NOT_FOUND, "分享文件不存在或已失效");
        }
        return file;
    }

    public PublicShareVO getPublicInfo(String shareCode) {
        Share share = getAvailableByCode(shareCode);
        FileEntity file = getSharedFile(share);
        return PublicShareVO.builder()
                .fileName(file.getName())
                .size(file.getSize())
                .mimeType(file.getMimeType())
                .extractRequired(StringUtils.hasText(share.getExtractCode()))
                .expireAt(share.getExpireAt())
                .status("ACTIVE")
                .build();
    }

    public ResponseEntity<InputStreamResource> download(String shareCode, String extractCode) {
        Share share = getAvailableByCode(shareCode);
        if (StringUtils.hasText(share.getExtractCode())) {
            if (extractCode == null || !share.getExtractCode().equals(extractCode.trim())) {
                throw BizException.of(ErrorCode.BAD_REQUEST, "提取码不正确");
            }
        }
        FileEntity file = getSharedFile(share);
        String encodedName = URLEncoder.encode(file.getName(), StandardCharsets.UTF_8).replace("+", "%20");
        String asciiName = file.getName().replaceAll("[^\\x20-\\x7e]", "_");
        MediaType mediaType;
        try {
            mediaType = MediaType.parseMediaType(file.getMimeType());
        } catch (Exception e) {
            mediaType = MediaType.APPLICATION_OCTET_STREAM;
        }
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + asciiName + "\"; filename*=UTF-8''" + encodedName)
                .contentLength(file.getSize())
                .body(new InputStreamResource(storage.open(file.getStoragePath())));
    }

    private List<Long> fileIds(List<Share> shares) {
        return shares.stream().map(Share::getFileId).toList();
    }

    private ShareVO toVO(Share share, FileEntity file) {
        String status = share.getStatus() == Share.STATUS_CANCELLED ? "CANCELLED" : "ACTIVE";
        if (file == null || file.getStatus() != FileEntity.STATUS_NORMAL
                || (share.getExpireAt() != null && share.getExpireAt().isBefore(LocalDateTime.now()))) {
            status = "EXPIRED";
        }
        return ShareVO.builder()
                .id(share.getId())
                .fileId(share.getFileId())
                .fileName(file == null ? null : file.getName())
                .shareCode(share.getShareCode())
                .extractCode(share.getExtractCode())
                .expireAt(share.getExpireAt())
                .createdAt(share.getCreatedAt())
                .status(status)
                .build();
    }

    private boolean isAvailable(Share share) {
        if (share.getStatus() != Share.STATUS_ACTIVE
                || (share.getExpireAt() != null && share.getExpireAt().isBefore(LocalDateTime.now()))) {
            return false;
        }
        FileEntity file = fileMapper.selectById(share.getFileId());
        return file != null && file.getStatus() == FileEntity.STATUS_NORMAL
                && share.getTenantId().equals(file.getTenantId());
    }

    private Share getOwned(long tenantId, long sharerId, Long id) {
        Share share = shareMapper.selectById(id);
        if (share == null || !share.getTenantId().equals(tenantId) || share.getSharerId() != sharerId) {
            throw BizException.of(ErrorCode.NOT_FOUND, "分享不存在");
        }
        return share;
    }
}
