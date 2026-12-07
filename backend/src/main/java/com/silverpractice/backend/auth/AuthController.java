package com.silverpractice.backend.auth;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.silverpractice.backend.common.ApiException;
import com.silverpractice.backend.user.User;
import com.silverpractice.backend.user.UserRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

/** 로그인·로그아웃·현재 사용자 (SC-01, FR-ACC-03~06) */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

	private final AuthService authService;
	private final UserRepository users;
	private final SecurityContextRepository securityContextRepository;

	public AuthController(AuthService authService, UserRepository users, SecurityContextRepository securityContextRepository) {
		this.authService = authService;
		this.users = users;
		this.securityContextRepository = securityContextRepository;
	}

	public record LoginRequest(
			@NotBlank(message = "로그인 코드를 입력해 주세요.") String code,
			@NotBlank(message = "PIN을 입력해 주세요.") String pin) {
	}

	/** 로그인한 사용자 정보. role로 첫 화면을 고른다 (FR-ACC-05) */
	public record MeResponse(String id, String name, String role, String loginCode) {

		static MeResponse from(User user) {
			return new MeResponse(String.valueOf(user.getId()), user.getName(), user.getRole().apiName(), user.getLoginCode());
		}
	}

	/** POST /auth/login → 200 사용자 정보 / 401 실패 / 429 제한 */
	@PostMapping("/login")
	public MeResponse login(@Valid @RequestBody LoginRequest body, HttpServletRequest request, HttpServletResponse response) {
		User user = authService.login(body.code(), body.pin());

		// 로그인 전 세션을 버리고 새 세션을 만든다 (세션 고정 공격 방지)
		HttpSession old = request.getSession(false);
		if (old != null) {
			old.invalidate();
		}
		request.getSession(true);

		AuthUser principal = AuthUser.from(user);
		UsernamePasswordAuthenticationToken authentication = UsernamePasswordAuthenticationToken.authenticated(
				principal, null, List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())));
		SecurityContext context = SecurityContextHolder.createEmptyContext();
		context.setAuthentication(authentication);
		SecurityContextHolder.setContext(context);
		securityContextRepository.saveContext(context, request, response);
		return MeResponse.from(user);
	}

	/** DELETE /auth/session → 204. 로그인하지 않았어도 204 */
	@DeleteMapping("/session")
	public ResponseEntity<Void> logout(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session != null) {
			session.invalidate();
		}
		SecurityContextHolder.clearContext();
		return ResponseEntity.noContent().build();
	}

	/** GET /auth/me → 200 사용자 정보 / 401. 새로고침 뒤 로그인 상태와 역할을 확인할 때 쓴다 */
	@GetMapping("/me")
	public MeResponse me(@AuthenticationPrincipal AuthUser principal) {
		User user = users.findById(principal.id())
				.filter(User::isActive)
				.orElseThrow(() -> new ApiException(org.springframework.http.HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "다시 로그인해 주세요."));
		return MeResponse.from(user);
	}
}
