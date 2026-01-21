package com.example.demo;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FilterConfig {

    private final JwtFilter jwtFilter;

    public FilterConfig(JwtFilter jwtFilter) {
        this.jwtFilter = jwtFilter;
    }

    @Bean
    public FilterRegistrationBean<JwtFilter> jwtFilterRegistration() {
        FilterRegistrationBean<JwtFilter> registrationBean = new FilterRegistrationBean<>();
        registrationBean.setFilter(jwtFilter);
        
        // Add protected URL patterns
        registrationBean.addUrlPatterns("/api/rls-test/setup");
        registrationBean.addUrlPatterns("/api/rls-test/documents/*");
        registrationBean.addUrlPatterns("/api/rls-test/context/*");
        registrationBean.addUrlPatterns("/api/documents/*");
        
        registrationBean.setOrder(1);
        
        return registrationBean;
    }
}
/*
 * ALTERNATIVE APPROACH: Exclude specific paths instead of including
 *
 * To apply JWT filter to ALL paths EXCEPT certain ones, replace the
 * FilterRegistrationBean configuration with this approach:
 *
 * @Bean
 * public FilterRegistrationBean<JwtFilter> jwtFilterRegistration() {
 *     FilterRegistrationBean<JwtFilter> registrationBean = new FilterRegistrationBean<>();
 *     registrationBean.setFilter(jwtFilter);
 *
 *     // Apply to all paths
 *     registrationBean.addUrlPatterns("/*");
 *
 *     registrationBean.setOrder(1);
 *
 *     return registrationBean;
 * }
 *
 * Then modify JwtFilter.shouldNotFilter() method to exclude paths:
 *
 * @Override
 * protected boolean shouldNotFilter(HttpServletRequest request) {
 *     String path = request.getRequestURI();
 *     return path.startsWith("/api/auth/") ||  // Skip auth endpoints
 *            path.equals("/health") ||          // Skip health checks
 *            path.startsWith("/public/");       // Skip public resources
 * }
 *
 * This approach is better when you have MORE protected paths than open paths.
 * Current approach (explicit addUrlPatterns) is better when you have FEWER protected paths.
 */
