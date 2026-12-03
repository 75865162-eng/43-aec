package com.aec.auth.client.config;

import org.apereo.cas.client.validation.Cas20ProxyTicketValidator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.cas.ServiceProperties;
import org.springframework.security.cas.authentication.CasAuthenticationProvider;
import org.springframework.security.cas.web.CasAuthenticationFilter;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.logout.LogoutFilter;

import com.aec.auth.client.shiro.GetCodeFilter;

/**
 * 认证配置（Spring Security 6 + CAS）。
 *
 * 迁移说明：原基于 Shiro 1.6.0(javax.servlet) 的 CAS 认证在 Boot3/jakarta 下无兼容版本
 * （shiro-cas 最高 1.13.0 仍为 javax），故重写为 Spring Security 6 + spring-security-cas。
 *
 * 行为保持：
 * - 保留原有 CAS 登录/登出 URL 计算方法与静态字段（LoginController 依赖）。
 * - 保留 LoginController 自管 Redis token(jsessionid) 登录态机制（真正的登录态不依赖本过滤器链）。
 * - 原 ShiroFilterChainDefinitionMap 仅对 /shiro-cas、/logout 等少数路径设过滤器，其余默认放行，
 *   因此此处 permitAll 除 CAS 回调，保持原有放行行为。
 *
 * 注意：本配置为编译级迁移，云电脑无 CAS Server，登录/CAS回调/登出需在测试环境端到端验证。
 */
@Configuration
public class ShiroConfig {
    // 保留原有静态字段（LoginController / 业务代码引用）
    public static String loginUrl;
    public static String uiserver;
    public static String casserver;
    public static String authserver;

    // 已移除 @Autowired private CasAuthenticationProvider casAuthenticationProvider 字段：
    // 该字段全项目零引用，且与本类 @Bean casAuthenticationProvider(...) 方法形成循环依赖，
    // Spring Boot 3 默认禁止循环引用导致启动失败。Provider 注入由 Spring Security 过滤器链按类型完成。

    @Value("${config.photo-server:}")
    private String photo_server;
    @Value("${config.photo-server-url:}")
    private String photo_server_url;
    @Value("${config.ui-server:}")
    private String ui_server;
    @Value("${config.authority-server:}")
    private String authority_server;
    @Value("${config.cas-server:}")
    private String cas_server;
    @Value("${config.websit:}")
    private String websit;
    @Value("${config.cas-filter-url-pattern:/shiro-cas}")
    private String urlpattern;

    public final String getCasLoginUrl() {
        casserver = cas_server;
        return cas_server + "/login";
    }
    public final String getCasLogoutUrl() {
        casserver = cas_server;
        return cas_server + "/logout";
    }
    public final String getLoginUrl() {
        loginUrl = getCasLoginUrl() + "?service=" + authority_server + urlpattern;
        authserver = authority_server;
        return loginUrl;
    }
    public final String getLogoutUrl() {
        return getCasLogoutUrl() + "?service=" + authority_server + "/mylogout";
    }
    public final String getLoginSuccessUrl() {
        uiserver = ui_server;
        return authority_server + "/getJSession";
    }
    public static final String unauthorizedUrl = "/403.html";

    /** CAS serviceProperties：service = authority_server + /shiro-cas
     *  显式命名 casServiceProperties，避免与 Seata 自动配置的
     *  org.apache.seata...ServiceProperties bean 同名冲突
     *  （BeanDefinitionOverrideException，导致 admin-boot 启动失败）。 */
    @Bean("casServiceProperties")
    public ServiceProperties serviceProperties() {
        ServiceProperties sp = new ServiceProperties();
        sp.setService(authority_server + urlpattern);
        sp.setSendRenew(false);
        return sp;
    }

    /** CAS ticket 校验器：对接 CAS Server 的 /serviceValidate */
    @Bean
    public Cas20ProxyTicketValidator cas20ProxyTicketValidator() {
        return new Cas20ProxyTicketValidator(cas_server);
    }

    /** CAS 认证提供者：验证 ticket → 构造 Authentication（用户名来自 CAS assertion） */
    @Bean
    public CasAuthenticationProvider casAuthenticationProvider(ServiceProperties sp,
                                                               Cas20ProxyTicketValidator validator) {
        CasAuthenticationProvider provider = new CasAuthenticationProvider();
        provider.setKey("AEC_CAS_PROVIDER_KEY");
        provider.setServiceProperties(sp);
        provider.setTicketValidator(validator);
        // 用户权限由 CAS assertion 的 principal 名构造；本系统不做细粒度角色授权（原 Shiro 0 处权限注解）
        provider.setAuthenticationUserDetailsService(authentication -> {
            org.apereo.cas.client.authentication.AttributePrincipal principal =
                    ((org.springframework.security.cas.authentication.CasAssertionAuthenticationToken) authentication)
                            .getAssertion().getPrincipal();
            return org.springframework.security.core.userdetails.User
                    .withUsername(principal.getName())
                    .password("")
                    .authorities("ROLE_USER")
                    .build();
        });
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(CasAuthenticationProvider provider) {
        return new ProviderManager(provider);
    }

    /** CAS 回调过滤器：处理 /shiro-cas?ticket=xxx */
    @Bean
    public CasAuthenticationFilter casAuthenticationFilter(ServiceProperties sp,
                                                           AuthenticationManager authenticationManager) {
        CasAuthenticationFilter filter = new CasAuthenticationFilter();
        filter.setServiceProperties(sp);
        filter.setFilterProcessesUrl(urlpattern);
        filter.setAuthenticationManager(authenticationManager);
        // 认证成功后跳转 /getJSession（与 Shiro successUrl 一致，保留 Redis token 登录态写入逻辑）
        filter.setAuthenticationSuccessHandler((request, response, authentication) -> {
            ShiroConfig.loginUrl = getCasLoginUrl() + "?service=" + authority_server + urlpattern;
            ShiroConfig.authserver = authority_server;
            response.sendRedirect(getLoginSuccessUrl());
        });
        return filter;
    }

    /** 主过滤器链：除 CAS 回调与登出外全部放行（与原 Shiro filterChainDefinitionMap 行为一致） */
    @Bean
    @Order(1)
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   CasAuthenticationFilter casAuthenticationFilter) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
            .addFilter(casAuthenticationFilter)
            .logout(logout -> logout.disable());
        return http.build();
    }

    /** 验证码过滤器注册（原 VCodeFilter，逻辑见 GetCodeFilter） */
    @Bean
    public org.springframework.boot.web.servlet.FilterRegistrationBean<GetCodeFilter> vCodeFilterRegistration() {
        org.springframework.boot.web.servlet.FilterRegistrationBean<GetCodeFilter> bean =
                new org.springframework.boot.web.servlet.FilterRegistrationBean<>(new GetCodeFilter());
        bean.addUrlPatterns("/getcode", "/getCode");
        return bean;
    }
}
