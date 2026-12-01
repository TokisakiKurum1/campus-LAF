package com.campusmarket.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * 安全配置：无状态 JWT + 方法级权限。
 *
 * <ul>
 *   <li>不创建 session、不渲染登录页，所有身份都来自请求头里的 Bearer 令牌；</li>
 *   <li>{@link EnableMethodSecurity} 打开 {@code @PreAuthorize}，接口权限写在 Controller 方法上；</li>
 *   <li>未认证与权限不足分别由 {@link RestAuthenticationEntryPoint}、{@link RestAccessDeniedHandler} 返回 JSON。</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    /**
     * 密码统一使用 BCrypt（strength 10），库里只存哈希，任何环节都不落明文。
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   JwtAuthenticationFilter jwtAuthenticationFilter,
                                                   RestAuthenticationEntryPoint authenticationEntryPoint,
                                                   RestAccessDeniedHandler accessDeniedHandler) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/health", "/api/auth/register", "/api/auth/login").permitAll()
                        // 浏览类接口对游客开放：列表只返回公开信息，详情已脱敏
                        .requestMatchers(HttpMethod.GET, "/api/items", "/api/items/*").permitAll()
                        // 某人收到的评价是公开信息，不含联系方式
                        .requestMatchers(HttpMethod.GET, "/api/users/*/reviews").permitAll()
                        // 上传目录是公开的静态资源，图片本身不含隐私信息；路径用 UUID，不可枚举
                        .requestMatchers("/uploads/**").permitAll()
                        .anyRequest().authenticated())
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler));
        return http.build();
    }
}
