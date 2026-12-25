package com.feitai.crm.config;

import java.util.List;

import com.feitai.crm.mapper.AdminBootstrapMapper;
import com.feitai.crm.model.access.LoginUser;
import com.feitai.crm.security.PasswordPolicy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Component
public class AdminAccountBootstrap implements ApplicationRunner {

    private static final String EXAMPLE_BOOTSTRAP_PASSWORD =
            "replace-with-one-time-admin-password";

    private final AdminBootstrapMapper mapper;
    private final PasswordEncoder passwordEncoder;
    private final String bootstrapAdminPassword;

    public AdminAccountBootstrap(
            AdminBootstrapMapper mapper,
            PasswordEncoder passwordEncoder,
            @Value("${app.bootstrap.admin-password:}") String bootstrapAdminPassword) {
        this.mapper = mapper;
        this.passwordEncoder = passwordEncoder;
        this.bootstrapAdminPassword = bootstrapAdminPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        long companyId = required(
                mapper.findOrganizationId("FEITAI"),
                "系统缺少根组织，请确认数据库迁移已执行");
        long adminOrgId = required(
                mapper.findOrganizationId("ADMIN"),
                "系统缺少综合管理部，请确认数据库迁移已执行");
        long adminPositionId = required(
                mapper.findPositionId("ADMIN"),
                "系统缺少系统管理员岗位，请确认数据库迁移已执行");
        long adminRoleId = required(
                mapper.findRoleId("SUPER_ADMIN"),
                "系统缺少超级管理员角色，请确认数据库迁移已执行");

        long adminEmployeeId = ensureAdminEmployee(adminOrgId, adminPositionId);
        long adminUserId = ensureAdminUser(adminEmployeeId);
        Integer grants = mapper.countGrant(adminUserId, adminRoleId);
        if (grants == null || grants == 0) {
            mapper.insertGrant(adminUserId, adminRoleId, companyId);
        }
    }

    private long ensureAdminEmployee(long orgId, long positionId) {
        List<Long> ids = mapper.findAdminEmployees();
        long employeeId;
        if (ids.isEmpty()) {
            mapper.insertAdminEmployee();
            employeeId = required(
                    mapper.findAdminEmployeeId(),
                    "系统管理员员工账号初始化失败");
        } else {
            employeeId = ids.get(0);
        }
        Integer assignmentCount = mapper.countEmployeeAssignment(employeeId);
        if (assignmentCount == null || assignmentCount == 0) {
            mapper.insertEmployeeAssignment(employeeId, orgId, positionId);
        }
        return employeeId;
    }

    private long ensureAdminUser(long employeeId) {
        LoginUser existing = mapper.findAdminUser();
        if (existing != null) {
            long userId = existing.getId();
            if (PasswordPolicy.matchesLegacyDefault(existing.getPasswordHash(), passwordEncoder)) {
                mapper.updateAdminPassword(
                        userId,
                        passwordEncoder.encode(requireBootstrapPassword()));
            }
            return userId;
        }
        mapper.insertAdminUser(
                employeeId,
                passwordEncoder.encode(requireBootstrapPassword()));
        return required(mapper.findAdminUserId(), "系统管理员登录账号初始化失败");
    }

    private String requireBootstrapPassword() {
        if (!StringUtils.hasText(bootstrapAdminPassword)) {
            throw new IllegalStateException(
                    "首次创建或轮换管理员密码时必须配置 FEITAI_BOOTSTRAP_ADMIN_PASSWORD");
        }
        if (!PasswordPolicy.hasValidLength(bootstrapAdminPassword)) {
            throw new IllegalStateException("FEITAI_BOOTSTRAP_ADMIN_PASSWORD 长度必须为 12-72 位");
        }
        if (PasswordPolicy.isLegacyDefault(bootstrapAdminPassword)
                || EXAMPLE_BOOTSTRAP_PASSWORD.equals(bootstrapAdminPassword)) {
            throw new IllegalStateException("管理员一次性密码不能使用历史默认密码");
        }
        return bootstrapAdminPassword;
    }

    private long required(Number value, String message) {
        if (value == null) {
            throw new IllegalStateException(message);
        }
        return value.longValue();
    }
}
