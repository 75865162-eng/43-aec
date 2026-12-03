package com.aec.auth.client.shiro;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 验证码过滤器（原 Shiro AccessControlFilter → Spring OncePerRequestFilter）。
 *
 * 行为保持：生成验证码图片写入响应，验证码文本存入 session 的 "validateCode" 属性，
 * 返回 false 终止链（原 Shiro 语义）。在 OncePerRequestFilter 中通过不再调用 chain.doFilter 实现等价终止。
 */
public class GetCodeFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest httpRequest, HttpServletResponse httpResponse,
                                    FilterChain filterChain) throws ServletException, IOException {
        httpResponse.setContentType("image/jpeg");
        // 禁止图像缓存
        httpResponse.setHeader("Pragma", "no-cache");
        httpResponse.setHeader("Cache-Control", "no-cache");
        httpResponse.setDateHeader("Expires", 0);

        Code vCode = new Code(90, 33, 4, 30);
        vCode.write(httpResponse.getOutputStream());
        httpResponse.flushBuffer();

        HttpSession session = httpRequest.getSession();
        session.setAttribute("validateCode", vCode.getCode());
        // 不调用 filterChain.doFilter —— 与原 Shiro onAccessDenied 返回 false 等价，终止后续过滤链
    }
}
