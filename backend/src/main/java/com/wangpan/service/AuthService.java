package com.wangpan.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wangpan.common.BizException;
import com.wangpan.config.TenantProperties;
import com.wangpan.dto.auth.LoginRequest;
import com.wangpan.dto.auth.LoginResponse;
import com.wangpan.dto.auth.RefreshRequest;
import com.wangpan.dto.auth.RegisterRequest;
import com.wangpan.entity.Tenant;
import com.wangpan.entity.TenantMember;
import com.wangpan.entity.User;
import com.wangpan.mapper.TenantMapper;
import com.wangpan.mapper.TenantMemberMapper;
import com.wangpan.mapper.UserMapper;
import com.wangpan.security.JwtProperties;
import com.wangpan.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String REFRESH_KEY_PREFIX = "wangpan:refresh:";

    private final UserMapper userMapper;
    private final TenantMapper tenantMapper;
    private final TenantMemberMapper tenantMemberMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final JwtProperties jwtProperties;
    private final TenantProperties tenantProperties;
    private final StringRedisTemplate redisTemplate;

    @Transactional
    public void register(RegisterRequest request) {
        boolean usernameExists = userMapper.selectCount(
                new LambdaQueryWrapper<User>().eq(User::getUsername, request.getUsername())) > 0;
        if (usernameExists) {
            throw BizException.of(409, "用户名已存在");
        }
        boolean emailExists = userMapper.selectCount(
                new LambdaQueryWrapper<User>().eq(User::getEmail, request.getEmail())) > 0;
        if (emailExists) {
            throw BizException.of(409, "邮箱已被注册");
        }

        User user = new User();
        user.setUsername(request.getUsername());
        user.setEmail(request.getEmail());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setNickname(StringUtils.hasText(request.getNickname()) ? request.getNickname() : request.getUsername());
        user.setStatus(1);
        user.setIsAdmin(0);
        userMapper.insert(user);

        Tenant tenant = new Tenant();
        tenant.setName(user.getNickname() + "的空间");
        tenant.setOwnerUserId(user.getId());
        tenant.setCapacityUsed(0L);
        tenant.setCapacityTotal(tenantProperties.getDefaultQuotaBytes());
        tenant.setStatus(1);
        tenantMapper.insert(tenant);

        TenantMember member = new TenantMember();
        member.setTenantId(tenant.getId());
        member.setUserId(user.getId());
        member.setRole("OWNER");
        tenantMemberMapper.insert(member);
    }

    public LoginResponse login(LoginRequest request) {
        User user = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getUsername, request.getUsername()));
        if (user == null) {
            throw BizException.of(404, "该账号未注册，请先注册");
        }
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw BizException.of(401, "用户名或密码错误");
        }
        if (user.getStatus() == 0) {
            throw BizException.of(403, "账号已被禁用");
        }
        TenantMember membership = tenantMemberMapper.selectOne(
                new LambdaQueryWrapper<TenantMember>()
                        .eq(TenantMember::getUserId, user.getId())
                        .orderByAsc(TenantMember::getJoinedAt)
                        .last("limit 1"));
        if (membership == null) {
            throw BizException.of(500, "用户未加入任何租户");
        }
        Tenant tenant = tenantMapper.selectById(membership.getTenantId());
        if (tenant == null || tenant.getStatus() == 0) {
            throw BizException.of(403, "租户已被禁用");
        }

        String refreshToken = UUID.randomUUID().toString().replace("-", "")
                + UUID.randomUUID().toString().replace("-", "");
        redisTemplate.opsForValue().set(
                REFRESH_KEY_PREFIX + refreshToken,
                user.getId() + ":" + tenant.getId(),
                Duration.ofDays(jwtProperties.getRefreshExpireDays()));

        String accessToken = jwtUtil.createAccessToken(
                user.getId(), user.getUsername(), user.getIsAdmin() == 1, tenant.getId());

        return LoginResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .expiresIn(jwtUtil.getAccessExpireSeconds())
                .user(LoginResponse.UserBrief.builder()
                        .userId(user.getId())
                        .username(user.getUsername())
                        .nickname(user.getNickname())
                        .tenantId(tenant.getId())
                        .tenantName(tenant.getName())
                        .admin(user.getIsAdmin() == 1)
                        .build())
                .build();
    }

    public LoginResponse refresh(RefreshRequest request) {
        String key = REFRESH_KEY_PREFIX + request.getRefreshToken();
        String value = redisTemplate.opsForValue().get(key);
        if (value == null) {
            throw BizException.of(401, "登录已过期，请重新登录");
        }
        String[] parts = value.split(":");
        if (parts.length != 2) {
            throw BizException.of(401, "登录状态异常，请重新登录");
        }
        long userId = Long.parseLong(parts[0]);
        long tenantId = Long.parseLong(parts[1]);

        User user = userMapper.selectById(userId);
        if (user == null || user.getStatus() == 0) {
            throw BizException.of(401, "账号不可用，请重新登录");
        }

        redisTemplate.delete(key);
        String newRefreshToken = UUID.randomUUID().toString().replace("-", "")
                + UUID.randomUUID().toString().replace("-", "");
        redisTemplate.opsForValue().set(
                REFRESH_KEY_PREFIX + newRefreshToken,
                userId + ":" + tenantId,
                Duration.ofDays(jwtProperties.getRefreshExpireDays()));

        String accessToken = jwtUtil.createAccessToken(
                user.getId(), user.getUsername(), user.getIsAdmin() == 1, tenantId);
        return LoginResponse.builder()
                .accessToken(accessToken)
                .refreshToken(newRefreshToken)
                .expiresIn(jwtUtil.getAccessExpireSeconds())
                .user(LoginResponse.UserBrief.builder()
                        .userId(user.getId())
                        .username(user.getUsername())
                        .nickname(user.getNickname())
                        .tenantId(tenantId)
                        .admin(user.getIsAdmin() == 1)
                        .build())
                .build();
    }

    public void logout(String refreshToken) {
        if (StringUtils.hasText(refreshToken)) {
            redisTemplate.delete(REFRESH_KEY_PREFIX + refreshToken);
        }
    }
}

