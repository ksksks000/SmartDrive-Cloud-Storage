package com.wangpan.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.wangpan.common.BizException;
import com.wangpan.common.ErrorCode;
import com.wangpan.dto.admin.AdminTenantVO;
import com.wangpan.dto.admin.AdminUserVO;
import com.wangpan.entity.Tenant;
import com.wangpan.entity.User;
import com.wangpan.mapper.TenantMapper;
import com.wangpan.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final UserMapper userMapper;
    private final TenantMapper tenantMapper;

    public Page<AdminUserVO> listUsers(String keyword, int page, int size) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<User>()
                .select(User::getId, User::getUsername, User::getEmail, User::getNickname,
                        User::getStatus, User::getIsAdmin, User::getCreatedAt, User::getUpdatedAt)
                .orderByDesc(User::getId);
        if (StringUtils.hasText(keyword)) {
            String normalized = keyword.trim();
            wrapper.and(query -> query.like(User::getUsername, normalized)
                    .or().like(User::getEmail, normalized)
                    .or().like(User::getNickname, normalized));
        }
        Page<User> result = userMapper.selectPage(new Page<>(page, size), wrapper);
        Page<AdminUserVO> vo = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        vo.setRecords(result.getRecords().stream().map(this::toUserVO).toList());
        return vo;
    }

    public void updateUserStatus(long currentUserId, Long id, Integer status) {
        if (id == null || id == currentUserId) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "不能修改自己的状态");
        }
        if (status == null || (status != 1 && status != 2)) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "用户状态无效");
        }
        User user = userMapper.selectById(id);
        if (user == null) {
            throw BizException.of(ErrorCode.NOT_FOUND, "用户不存在");
        }
        if (user.getIsAdmin() == 1) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "不能禁用管理员账号");
        }
        userMapper.update(null, new LambdaUpdateWrapper<User>()
                .eq(User::getId, id)
                .set(User::getStatus, status)
                .set(User::getUpdatedAt, LocalDateTime.now()));
    }

    public Page<AdminTenantVO> listTenants(int page, int size) {
        Page<Tenant> result = tenantMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<Tenant>().orderByDesc(Tenant::getId));
        List<Long> ownerIds = result.getRecords().stream()
                .map(Tenant::getOwnerUserId)
                .filter(id -> id != null && id > 0)
                .toList();
        Map<Long, String> ownerNames = ownerIds.isEmpty() ? Map.of() : userMapper.selectList(
                        new LambdaQueryWrapper<User>().in(User::getId, ownerIds))
                .stream().collect(Collectors.toMap(User::getId, User::getNickname, (a, b) -> a));
        Page<AdminTenantVO> vo = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        vo.setRecords(result.getRecords().stream().map(tenant -> toTenantVO(tenant, ownerNames)).toList());
        return vo;
    }

    public void updateTenantQuota(Long id, Long capacityTotal) {
        if (id == null) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "租户不存在");
        }
        if (capacityTotal == null || capacityTotal <= 0) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "租户配额必须大于0");
        }
        Tenant tenant = tenantMapper.selectById(id);
        if (tenant == null) {
            throw BizException.of(ErrorCode.NOT_FOUND, "租户不存在");
        }
        if (capacityTotal < tenant.getCapacityUsed()) {
            throw BizException.of(ErrorCode.BAD_REQUEST, "租户配额不能低于已用容量");
        }
        tenantMapper.update(null, new LambdaUpdateWrapper<Tenant>()
                .eq(Tenant::getId, id)
                .set(Tenant::getCapacityTotal, capacityTotal)
                .set(Tenant::getUpdatedAt, LocalDateTime.now()));
    }

    private AdminUserVO toUserVO(User user) {
        return AdminUserVO.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .nickname(user.getNickname())
                .status(user.getStatus())
                .admin(user.getIsAdmin() == 1)
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .build();
    }

    private AdminTenantVO toTenantVO(Tenant tenant, Map<Long, String> ownerNames) {
        return AdminTenantVO.builder()
                .id(tenant.getId())
                .name(tenant.getName())
                .ownerUserId(tenant.getOwnerUserId())
                .ownerName(ownerNames.get(tenant.getOwnerUserId()))
                .capacityUsed(tenant.getCapacityUsed())
                .capacityTotal(tenant.getCapacityTotal())
                .status(tenant.getStatus())
                .createdAt(tenant.getCreatedAt())
                .updatedAt(tenant.getUpdatedAt())
                .build();
    }
}
