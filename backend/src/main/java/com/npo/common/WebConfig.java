package com.npo.common;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** The whole API needs an administrator, except the endpoints listed here. */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new AdminInterceptor())
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                        "/api/health",
                        "/api/users/register", "/api/users/login", "/api/users/logout",
                        "/api/admin/**", "/api/facade/**");      // these go through the proxy in full
    }
}
