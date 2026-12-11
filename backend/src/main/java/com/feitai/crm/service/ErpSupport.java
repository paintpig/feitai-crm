package com.feitai.crm.service;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

import com.feitai.crm.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.util.StringUtils;

final class ErpSupport {

    private static final DateTimeFormatter DOCUMENT_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private ErpSupport() {
    }

    static Date dateOrToday(String value) {
        return StringUtils.hasText(value) ? parseDate(value) : new Date(System.currentTimeMillis());
    }

    static Date parseDate(String value) {
        try {
            return Date.valueOf(value);
        } catch (IllegalArgumentException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "日期格式应为 yyyy-MM-dd");
        }
    }

    static BigDecimal decimal(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    static String documentNo(String prefix) {
        String random = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        return prefix + LocalDateTime.now().format(DOCUMENT_TIME) + random;
    }

    static String text(String value) {
        return value == null ? "" : value.trim();
    }
}
