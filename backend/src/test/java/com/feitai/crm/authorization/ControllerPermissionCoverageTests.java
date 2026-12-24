package com.feitai.crm.authorization;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

class ControllerPermissionCoverageTests {

    private static final Set<String> AUTHENTICATION_ONLY_ENDPOINTS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "/api/health",
                    "/api/auth/login",
                    "/api/auth/me",
                    "/api/auth/change-password")));

    @Test
    void everyProtectedControllerEndpointHasExplicitPermission() throws Exception {
        ClassPathScanningCandidateComponentProvider scanner =
                new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));

        int endpointCount = 0;
        for (BeanDefinition beanDefinition :
                scanner.findCandidateComponents("com.feitai.crm.controller")) {
            Class<?> controller = Class.forName(beanDefinition.getBeanClassName());
            String[] basePaths = pathsOf(controller.getAnnotation(RequestMapping.class));
            for (Method method : controller.getDeclaredMethods()) {
                RequestMapping mapping =
                        AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping.class);
                if (mapping == null) {
                    continue;
                }
                for (String basePath : basePaths) {
                    for (String methodPath : pathsOf(mapping)) {
                        String fullPath = join(basePath, methodPath);
                        endpointCount++;
                        if (AUTHENTICATION_ONLY_ENDPOINTS.contains(fullPath)) {
                            continue;
                        }
                        PreAuthorize permission = AnnotatedElementUtils.findMergedAnnotation(
                                method, PreAuthorize.class);
                        assertNotNull(
                                permission,
                                "接口缺少 @PreAuthorize: "
                                        + controller.getSimpleName() + "." + method.getName()
                                        + " " + fullPath);
                        assertTrue(
                                permission.value().matches(
                                        "has(Any)?Authority\\(.+"),
                                "接口权限表达式不符合要求: " + fullPath
                                        + " -> " + permission.value());
                    }
                }
            }
        }

        assertTrue(
                endpointCount >= 170,
                "权限覆盖扫描到的接口数量异常，仅发现 " + endpointCount + " 个");
    }

    private String[] pathsOf(RequestMapping mapping) {
        if (mapping == null || mapping.value().length == 0) {
            return new String[]{""};
        }
        return mapping.value();
    }

    private String join(String basePath, String methodPath) {
        String base = basePath.endsWith("/")
                ? basePath.substring(0, basePath.length() - 1)
                : basePath;
        String child = methodPath.startsWith("/") ? methodPath : "/" + methodPath;
        return (base + child).replaceAll("/+", "/");
    }
}
