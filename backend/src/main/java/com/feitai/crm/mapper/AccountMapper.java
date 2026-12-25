package com.feitai.crm.mapper;

import java.util.List;

import com.feitai.crm.model.account.AccountEmployeeOption;
import com.feitai.crm.model.account.AccountView;
import org.apache.ibatis.annotations.Param;

public interface AccountMapper {

    long countAccounts(@Param("keyword") String keyword);

    List<AccountView> listAccounts(
            @Param("keyword") String keyword,
            @Param("offset") int offset,
            @Param("pageSize") int pageSize);

    AccountView findAccount(@Param("id") Long id);

    List<AccountEmployeeOption> listEmployeeOptions(@Param("keyword") String keyword);

    Integer countEligibleEmployee(@Param("employeeId") Long employeeId);

    Long findAccountIdByEmployee(@Param("employeeId") Long employeeId);

    Integer countUsername(
            @Param("username") String username,
            @Param("excludeId") Long excludeId);

    int insertAccount(
            @Param("employeeId") Long employeeId,
            @Param("username") String username,
            @Param("passwordHash") String passwordHash,
            @Param("status") Integer status);

    int updateAccount(
            @Param("id") Long id,
            @Param("username") String username,
            @Param("status") Integer status);

    int resetPassword(
            @Param("id") Long id,
            @Param("passwordHash") String passwordHash);

    int forceLogout(@Param("id") Long id);

    Long findAccountIdByUsername(@Param("username") String username);
}
