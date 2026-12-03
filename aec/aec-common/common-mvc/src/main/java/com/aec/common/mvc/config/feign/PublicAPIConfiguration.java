package com.aec.common.mvc.config.feign;

import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.util.Timeout;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

@Configuration
public class PublicAPIConfiguration {
    @LoadBalanced
    @Bean(value="restTemplateApi")
    RestTemplate restTemplateApi() {
        // Spring 6 (HttpClient5) 移除了 setReadTimeout；read timeout 由 RequestConfig.responseTimeout 承载。
        // 保留原有语义：连接请求 6000ms、连接 60000ms、读取 60000ms。
        RequestConfig requestConfig = RequestConfig.custom()
                .setConnectionRequestTimeout(Timeout.ofMilliseconds(6000))
                .setConnectTimeout(Timeout.ofMilliseconds(60000))
                .setResponseTimeout(Timeout.ofMilliseconds(60000))
                .build();
        HttpComponentsClientHttpRequestFactory httpRequestFactory =
                new HttpComponentsClientHttpRequestFactory(
                        HttpClients.custom().setDefaultRequestConfig(requestConfig).build());
        return new RestTemplate(httpRequestFactory);
    }
}