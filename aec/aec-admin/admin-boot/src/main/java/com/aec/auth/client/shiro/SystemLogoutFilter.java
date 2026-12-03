package com.aec.auth.client.shiro;



import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.apache.shiro.subject.Subject;
import org.apache.shiro.web.filter.authc.LogoutFilter;
import org.springframework.data.redis.core.StringRedisTemplate;

import cn.hutool.extra.spring.SpringUtil;
import com.aec.common.CacheConstants;


public class SystemLogoutFilter extends LogoutFilter {
	    @Override
	    protected boolean preHandle(ServletRequest request, ServletResponse response) throws Exception {
		    HttpSession session = ((HttpServletRequest)request).getSession();
			String jsessionid = session.getId();
			StringRedisTemplate stringRedisTemplate=SpringUtil.getBean("stringRedisTemplate");
			stringRedisTemplate.delete(CacheConstants.LOGIN_TOKEN_KEY + jsessionid);
	        Subject subject = getSubject(request, response);
	        String redirectUrl = getRedirectUrl(request, response, subject);
	        try {
	            subject.logout();
	        } catch (Exception ise) {
	            ise.printStackTrace();
	        }
	        issueRedirect(request, response, redirectUrl);
	        return false;
	    }
}