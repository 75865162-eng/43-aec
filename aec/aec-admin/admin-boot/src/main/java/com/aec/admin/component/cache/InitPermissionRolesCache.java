package com.aec.admin.component.cache;

import com.aec.admin.service.ISysPermissionService;

import lombok.AllArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 容器启动完成时加载角色权限规则至Redis缓存
 * @author haoxr
 * 隔离诊断开关：默认执行（生产行为不变）；诊断时传 -Daec.init.perm-cache=false 跳过，
 * 避免临时诊断进程写入生产 Redis 权限缓存。
 */
@Component
@ConditionalOnProperty(name = "aec.init.perm-cache", havingValue = "true", matchIfMissing = true)
@AllArgsConstructor
public class InitPermissionRolesCache implements CommandLineRunner {

    private ISysPermissionService iSysPermissionService;

    @Override
    public void run(String... args) {
        iSysPermissionService.refreshPermRolesRules();
    }
}
