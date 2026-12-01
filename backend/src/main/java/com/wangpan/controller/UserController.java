package com.wangpan.controller;

import com.wangpan.common.BizException;
import com.wangpan.common.Result;
import com.wangpan.dto.auth.UserMeResponse;
import com.wangpan.entity.Tenant;
import com.wangpan.entity.TenantMember;
import com.wangpan.entity.User;
import com.wangpan.mapper.TenantMapper;
import com.wangpan.mapper.TenantMemberMapper;
import com.wangpan.mapper.UserMapper;
import com.wangpan.security.TenantContext;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final UserMapper userMapper;
    private final TenantMapper tenantMapper;
    private final TenantMemberMapper tenantMemberMapper;

    @GetMapping("/me")
    public Result<UserMeResponse> me() {
        TenantContext.CurrentUser current = TenantContext.get();
        if (current == null) {
            throw BizException.of(401, "未登录");
        }
        User user = userMapper.selectById(current.getUserId());
        if (user == null) {
            throw BizException.of(401, "用户不存在");
        }

        UserMeResponse.UserMeResponseBuilder builder = UserMeResponse.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .nickname(user.getNickname())
                .email(user.getEmail())
                .admin(user.getIsAdmin() == 1);

        if (current.getTenantId() != null) {
            Tenant tenant = tenantMapper.selectById(current.getTenantId());
            if (tenant != null) {
                builder.tenantId(tenant.getId())
                        .tenantName(tenant.getName())
                        .capacityUsed(tenant.getCapacityUsed())
                        .capacityTotal(tenant.getCapacityTotal());
            }
            TenantMember membership = tenantMemberMapper.selectOne(
                    new LambdaQueryWrapper<TenantMember>()
                            .eq(TenantMember::getTenantId, current.getTenantId())
                            .eq(TenantMember::getUserId, user.getId())
                            .last("limit 1"));
            if (membership != null) {
                builder.role(membership.getRole());
            }
        }
        return Result.success(builder.build());
    }
}

