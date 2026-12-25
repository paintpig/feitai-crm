package com.feitai.crm.service;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.common.PageParams;
import com.feitai.crm.common.PageResult;
import com.feitai.crm.dto.ApiDtos;
import com.feitai.crm.mapper.AccountMapper;
import com.feitai.crm.mapper.EmployeeMapper;
import com.feitai.crm.model.account.AccountEmployeeOption;
import com.feitai.crm.model.account.AccountView;
import com.feitai.crm.model.account.ResetPasswordResponse;
import com.feitai.crm.security.CurrentUser;
import com.feitai.crm.security.PasswordPolicy;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class AccountService {

    private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String LOWER = "abcdefghijkmnopqrstuvwxyz";
    private static final String DIGITS = "23456789";
    private static final String SYMBOLS = "@#$%&*!";
    private static final String ALL = UPPER + LOWER + DIGITS + SYMBOLS;

    private final AccountMapper accountMapper;
    private final EmployeeMapper employeeMapper;
    private final PasswordEncoder passwordEncoder;
    private final AuthorizationCacheService authorizationCache;
    private final SecureRandom secureRandom = new SecureRandom();

    public AccountService(
            AccountMapper accountMapper,
            EmployeeMapper employeeMapper,
            PasswordEncoder passwordEncoder,
            AuthorizationCacheService authorizationCache) {
        this.accountMapper = accountMapper;
        this.employeeMapper = employeeMapper;
        this.passwordEncoder = passwordEncoder;
        this.authorizationCache = authorizationCache;
    }

    public PageResult<AccountView> list(
            String keyword,
            Integer requestedPage,
            Integer requestedPageSize) {
        int page = PageParams.page(requestedPage);
        int pageSize = PageParams.pageSize(requestedPageSize);
        String search = searchPattern(keyword);
        long total = accountMapper.countAccounts(search);
        List<AccountView> items = accountMapper.listAccounts(
                search,
                PageParams.offset(page, pageSize),
                pageSize);
        return new PageResult<>(items, total, page, pageSize);
    }

    public List<AccountEmployeeOption> employeeOptions(String keyword) {
        return accountMapper.listEmployeeOptions(searchPattern(keyword));
    }

    @Transactional
    public AccountView create(
            ApiDtos.AccountCreateRequest request,
            CurrentUser currentUser) {
        Integer eligible = accountMapper.countEligibleEmployee(request.employeeId);
        if (eligible == null || eligible == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "员工不存在或已离职");
        }
        requireManageCapability(request.employeeId, currentUser);
        if (accountMapper.findAccountIdByEmployee(request.employeeId) != null) {
            throw new ApiException(HttpStatus.CONFLICT, "该员工已开通登录账号");
        }
        String username = request.username.trim();
        requireUsernameAvailable(username, null);
        validatePassword(request.initialPassword, "初始密码");
        int status = normalizeStatus(request.status);
        accountMapper.insertAccount(
                request.employeeId,
                username,
                passwordEncoder.encode(request.initialPassword),
                status);
        Long accountId = accountMapper.findAccountIdByUsername(username);
        authorizationCache.invalidateAllAfterCommit();
        if (accountId == null) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "登录账号创建失败");
        }
        return get(accountId);
    }

    @Transactional
    public AccountView update(
            Long id,
            ApiDtos.AccountUpdateRequest request,
            CurrentUser currentUser) {
        AccountView account = get(id);
        if (id.equals(currentUser.userId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "请在个人中心维护当前账号");
        }
        requireManageCapability(account.getEmployeeId(), currentUser);
        String username = request.username.trim();
        requireUsernameAvailable(username, id);
        int status = normalizeStatus(request.status);
        if (accountMapper.updateAccount(id, username, status) == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "账号不存在");
        }
        authorizationCache.invalidateAfterCommit(id);
        return get(id);
    }

    @Transactional
    public ResetPasswordResponse resetPassword(Long id, CurrentUser currentUser) {
        AccountView account = get(id);
        if (id.equals(currentUser.userId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "请在个人中心修改当前账号密码");
        }
        requireManageCapability(account.getEmployeeId(), currentUser);
        String temporaryPassword = generateTemporaryPassword();
        validatePassword(temporaryPassword, "临时密码");
        if (accountMapper.resetPassword(id, passwordEncoder.encode(temporaryPassword)) == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "账号不存在");
        }
        authorizationCache.invalidateAfterCommit(id);
        return new ResetPasswordResponse(temporaryPassword);
    }

    @Transactional
    public void forceLogout(Long id, CurrentUser currentUser) {
        AccountView account = get(id);
        if (id.equals(currentUser.userId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "当前账号请使用退出登录");
        }
        requireManageCapability(account.getEmployeeId(), currentUser);
        if (accountMapper.forceLogout(id) == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "账号不存在");
        }
        authorizationCache.invalidateAfterCommit(id);
    }

    private AccountView get(Long id) {
        AccountView account = accountMapper.findAccount(id);
        if (account == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "账号不存在");
        }
        return account;
    }

    private void requireUsernameAvailable(String username, Long excludeId) {
        Integer count = accountMapper.countUsername(username, excludeId);
        if (count != null && count > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "登录账号已存在");
        }
    }

    private void requireManageCapability(Long employeeId, CurrentUser operator) {
        if (operator.roles.contains("SUPER_ADMIN")) {
            return;
        }
        if ("admin".equals(employeeMapper.findEmployeeUsername(employeeId))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "不能维护系统引导管理员账号");
        }
        List<String> targetPermissions =
                employeeMapper.findEmployeePermissionCodes(employeeId);
        if (!operator.permissions.containsAll(targetPermissions)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "不能维护权限高于当前账号的登录账号");
        }
    }

    private int normalizeStatus(Integer status) {
        return status != null && status == 0 ? 0 : 1;
    }

    private String searchPattern(String keyword) {
        return StringUtils.hasText(keyword) ? "%" + keyword.trim() + "%" : null;
    }

    private void validatePassword(String password, String label) {
        if (!StringUtils.hasText(password) || !PasswordPolicy.hasValidLength(password)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, label + "长度必须为 12-72 位");
        }
        if (PasswordPolicy.isLegacyDefault(password)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, label + "不能使用历史默认密码");
        }
    }

    private String generateTemporaryPassword() {
        List<Character> characters = new ArrayList<>();
        characters.add(UPPER.charAt(secureRandom.nextInt(UPPER.length())));
        characters.add(LOWER.charAt(secureRandom.nextInt(LOWER.length())));
        characters.add(DIGITS.charAt(secureRandom.nextInt(DIGITS.length())));
        characters.add(SYMBOLS.charAt(secureRandom.nextInt(SYMBOLS.length())));
        while (characters.size() < 16) {
            characters.add(ALL.charAt(secureRandom.nextInt(ALL.length())));
        }
        Collections.shuffle(characters, secureRandom);
        StringBuilder result = new StringBuilder(characters.size());
        for (Character character : characters) {
            result.append(character);
        }
        return result.toString();
    }
}
