package com.aec.common.mvc.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

 

@SuppressWarnings("deprecation")
@Configuration
public class CustomWebMvcConfigurer implements WebMvcConfigurer {
    // Spring6 移除了 WebMvcConfigurerAdapter，改为直接实现 WebMvcConfigurer（不要继承 WebMvcConfigurationSupport，否则覆盖静态资源配置）
    @Override
    public void configurePathMatch(PathMatchConfigurer pathMatchConfigurer) {
        //是否是后缀模式匹配,如果是true,请求download.* 可以映射到download
        pathMatchConfigurer.setUseSuffixPatternMatch(true);
    }
 
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
         registry.addResourceHandler("/**").addResourceLocations("classpath:/resources/");
         // 解决静态资源无法访问（可选）
         registry.addResourceHandler("/**").addResourceLocations("classpath:/static/");
         // 直接在浏览器访问：根目录/swagger-ui.html
         registry.addResourceHandler("/swagger-ui.html").addResourceLocations("classpath:/META-INF/resources/");
         // 需要用到的webjars（包含js、css等）
         registry.addResourceHandler("/webjars/**").addResourceLocations("classpath:/META-INF/resources/webjars/");
         // Knife4j 页面访问
         registry.addResourceHandler("/doc.html").addResourceLocations("classpath:/META-INF/resources/");
    }
 
    
    

}
 
