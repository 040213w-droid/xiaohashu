package com.quanxiaoha.xiaoha.gateway.auth;

import cn.dev33.satoken.stp.StpInterface;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quanxiaoha.xiaoha.gateway.constant.RedisKeyConstants;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Custom Sa-Token permission provider.
 */
@Component
@Slf4j
public class StpInterfaceImpl implements StpInterface {

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    @Resource
    private ObjectMapper objectMapper;

    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        log.info("## 获取用户权限列表, loginId: {}", loginId);

        List<String> userRoleKeys = getRoleList(loginId, loginType);
        if (userRoleKeys.isEmpty()) {
            return Collections.emptyList();
        }

        List<String> rolePermissionsKeys = userRoleKeys.stream()
                .map(RedisKeyConstants::buildRolePermissionsKey)
                .toList();

        List<Object> rolePermissionsValues = redisTemplate.opsForValue().multiGet(rolePermissionsKeys);
        if (Objects.isNull(rolePermissionsValues) || rolePermissionsValues.isEmpty()) {
            return Collections.emptyList();
        }

        List<String> permissions = new ArrayList<>();
        rolePermissionsValues.stream()
                .filter(Objects::nonNull)
                .map(Object::toString)
                .filter(StringUtils::isNotBlank)
                .forEach(jsonValue -> {
                    try {
                        List<String> rolePermissions = objectMapper.readValue(jsonValue, new TypeReference<>() {
                        });
                        permissions.addAll(rolePermissions);
                    } catch (JsonProcessingException e) {
                        log.error("==> JSON 解析角色权限失败, value: {}", jsonValue, e);
                    }
                });

        return permissions;
    }

    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        log.info("## 获取用户角色列表, loginId: {}", loginId);

        String userRolesKey = RedisKeyConstants.buildUserRoleKey(Long.valueOf(loginId.toString()));
        Object userRolesValue = redisTemplate.opsForValue().get(userRolesKey);
        if (Objects.isNull(userRolesValue) || StringUtils.isBlank(userRolesValue.toString())) {
            return Collections.emptyList();
        }

        try {
            return objectMapper.readValue(userRolesValue.toString(), new TypeReference<>() {
            });
        } catch (JsonProcessingException e) {
            log.error("==> JSON 解析用户角色失败, key: {}, value: {}", userRolesKey, userRolesValue, e);
            return Collections.emptyList();
        }
    }
}
