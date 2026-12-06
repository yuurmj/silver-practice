package com.silverpractice.backend.config;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.silverpractice.backend.common.ErrorResponse;

import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.ObjectMapper;

/**
 * 보안 설정.
 * - 로그인하면 서버가 세션을 만들고 브라우저에 JSESSIONID 쿠키를 준다. 이후 요청은 이 쿠키로 사용자를 알아본다.
 * - /api/v1/instructor/** 는 강사만, /api/v1/learner/** 는 학습자만 쓸 수 있다.
 * - 로그인 안 함 → 401, 역할이 다름 → 403. 둘 다 { code, message, details } JSON으로 응답한다.
 * - CSRF 토큰은 쓰지 않는다. 대신 쿠키를 SameSite=Lax로 내보내 다른 사이트에서 보낸 요청에는 쿠키가 붙지 않게 한다.
 */
@Configuration
public class SecurityConfig {

	private final ObjectMapper objectMapper;

	public SecurityConfig(ObjectMapper objectMapper) {
		this.objectMapper = objectMapper;
	}

	@Bean
	public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		http
				.csrf(AbstractHttpConfigurer::disable)
				.cors(Customizer.withDefaults())
				.httpBasic(AbstractHttpConfigurer::disable)
				.formLogin(AbstractHttpConfigurer::disable)
				.logout(AbstractHttpConfigurer::disable)
				.requestCache(AbstractHttpConfigurer::disable)
				// H2 콘솔 화면(개발용)은 frame을 쓰므로 같은 출처 frame만 허용
				.headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
				.securityContext(context -> context.securityContextRepository(securityContextRepository()))
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
				.authorizeHttpRequests(auth -> auth
						.requestMatchers("/api/v1/auth/login", "/api/v1/auth/session").permitAll()
						.requestMatchers("/actuator/health", "/h2-console/**", "/error").permitAll()
						.requestMatchers("/api/v1/instructor/**").hasRole("INSTRUCTOR")
						.requestMatchers("/api/v1/learner/**").hasRole("LEARNER")
						.anyRequest().authenticated())
				.exceptionHandling(ex -> ex
						.authenticationEntryPoint((request, response, e) -> writeError(response, HttpStatus.UNAUTHORIZED,
								ErrorResponse.of("UNAUTHENTICATED", "다시 로그인해 주세요.")))
						.accessDeniedHandler((request, response, e) -> writeError(response, HttpStatus.FORBIDDEN,
								ErrorResponse.of("FORBIDDEN", "이 기능을 쓸 수 있는 권한이 없어요."))));
		return http.build();
	}

	private void writeError(HttpServletResponse response, HttpStatus status, ErrorResponse body) throws java.io.IOException {
		response.setStatus(status.value());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding("UTF-8");
		response.getWriter().write(objectMapper.writeValueAsString(body));
	}

	@Bean
	public SecurityContextRepository securityContextRepository() {
		return new HttpSessionSecurityContextRepository();
	}

	@Bean
	public PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	/** 스프링 기본 계정(콘솔에 찍히는 임시 비밀번호)을 만들지 않도록 빈 사용자 목록을 등록한다. 로그인은 AuthService가 처리한다. */
	@Bean
	public UserDetailsService noDefaultUsers() {
		return new InMemoryUserDetailsManager();
	}

	/** 프론트 개발 서버(기본 http://localhost:5173)에서 쿠키를 포함한 요청을 허용한다. */
	@Bean
	public CorsConfigurationSource corsConfigurationSource(@Value("${app.cors.allowed-origins}") List<String> allowedOrigins) {
		CorsConfiguration config = new CorsConfiguration();
		config.setAllowedOrigins(allowedOrigins);
		config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
		config.setAllowedHeaders(List.of("Content-Type", "Accept"));
		config.setExposedHeaders(List.of("Retry-After", "Location"));
		config.setAllowCredentials(true);
		config.setMaxAge(3600L);
		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/api/**", config);
		return source;
	}
}
