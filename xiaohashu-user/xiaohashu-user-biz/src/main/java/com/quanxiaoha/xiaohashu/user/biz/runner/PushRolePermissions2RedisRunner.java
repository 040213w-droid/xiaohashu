package com.quanxiaoha.xiaohashu.user.biz.runner;

import com.quanxiaoha.framework.common.util.JsonUtils;
import com.quanxiaoha.xiaohashu.user.biz.constant.RedisKeyConstants;
import com.quanxiaoha.xiaohashu.user.biz.domain.dataobject.PermissionDO;
import com.quanxiaoha.xiaohashu.user.biz.domain.dataobject.RoleDO;
import com.quanxiaoha.xiaohashu.user.biz.domain.dataobject.RolePermissionDO;
import com.quanxiaoha.xiaohashu.user.biz.domain.mapper.PermissionDOMapper;
import com.quanxiaoha.xiaohashu.user.biz.domain.mapper.RoleDOMapper;
import com.quanxiaoha.xiaohashu.user.biz.domain.mapper.RolePermissionDOMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 服务启动时将角色权限同步至 Redis，供网关鉴权读取。
 */
@Component
@Slf4j
public class PushRolePermissions2RedisRunner implements ApplicationRunner {

    private static final String PUSH_PERMISSION_FLAG = "push.permission.flag";

    @Resource private RoleDOMapper roleDOMapper;
    @Resource private PermissionDOMapper permissionDOMapper;
    @Resource private RolePermissionDOMapper rolePermissionDOMapper;
    @Resource private RedisTemplate<String, Object> redisTemplate;

    @Override
    public void run(ApplicationArguments args) {
        // 利用 Redis 原子写入保证一天内只由一个服务实例执行同步。
        Boolean canPush = redisTemplate.opsForValue().setIfAbsent(PUSH_PERMISSION_FLAG, "1", 1, TimeUnit.DAYS);
        if (!Boolean.TRUE.equals(canPush)) {
            return;
        }

        List<RoleDO> roles = roleDOMapper.selectAllEnable();
        if (roles == null || roles.isEmpty()) {
            return;
        }
        List<Long> roleIds = roles.stream().map(RoleDO::getId).toList();
        List<RolePermissionDO> relations = rolePermissionDOMapper.selectByRoleIds(roleIds);
        Map<Long, List<Long>> permissionIdsByRole = relations.stream().collect(Collectors.groupingBy(
                RolePermissionDO::getRoleId,
                Collectors.mapping(RolePermissionDO::getPermissionId, Collectors.toList())));
        Map<Long, PermissionDO> permissions = permissionDOMapper.selectAppEnabledList().stream()
                .collect(Collectors.toMap(PermissionDO::getId, permission -> permission));

        for (RoleDO role : roles) {
            List<String> permissionKeys = new ArrayList<>();
            for (Long permissionId : permissionIdsByRole.getOrDefault(role.getId(), List.of())) {
                PermissionDO permission = permissions.get(permissionId);
                if (permission != null) {
                    permissionKeys.add(permission.getPermissionKey());
                }
            }
            redisTemplate.opsForValue().set(RedisKeyConstants.buildRolePermissionsKey(role.getRoleKey()), JsonUtils.toJsonString(permissionKeys));
        }
        log.info("角色权限数据已同步至 Redis");
    }
}
