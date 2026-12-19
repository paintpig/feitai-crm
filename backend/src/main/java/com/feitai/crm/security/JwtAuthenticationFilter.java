package com.feitai.crm.security;

import java.io.IOException;
import java.util.stream.Collectors;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.feitai.crm.common.ApiException;
import com.feitai.crm.model.common.MessageResponse;
import com.feitai.crm.service.AccessService;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final AccessService accessService;
    private final ObjectMapper objectMapper;

    public JwtAuthenticationFilter(
            JwtService jwtService,
            AccessService accessService,
            ObjectMapper objectMapper) {
        this.jwtService = jwtService;
        this.accessService = accessService;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization != null && authorization.startsWith("Bearer ")) {
            try {
                JwtService.ParsedToken parsedToken = jwtService.parseToken(authorization.substring(7));
                CurrentUser user = accessService.loadCurrentUser(parsedToken.getUserId());
                if (parsedToken.getTokenVersion() != user.tokenVersion) {
                    throw new ApiException(
                            org.springframework.http.HttpStatus.UNAUTHORIZED,
                            "登录状态已失效，请重新登录");
                }
                UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                        user,
                        null,
                        user.permissions.stream().map(SimpleGrantedAuthority::new).collect(Collectors.toList()));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (ApiException exception) {
                SecurityContextHolder.clearContext();
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/json;charset=UTF-8");
                objectMapper.writeValue(
                        response.getOutputStream(),
                        new MessageResponse(exception.getMessage()));
                return;
            }
        }
        filterChain.doFilter(request, response);
    }
}

