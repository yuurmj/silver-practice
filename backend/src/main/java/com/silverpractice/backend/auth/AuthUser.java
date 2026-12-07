package com.silverpractice.backend.auth;

import java.io.Serializable;

import com.silverpractice.backend.user.Role;
import com.silverpractice.backend.user.User;

/**
 * 로그인한 사용자 정보. 세션(HttpSession)에 저장되어 이후 요청에서 컨트롤러가 @AuthenticationPrincipal로 받는다.
 */
public record AuthUser(Long id, Role role, String name, String loginCode) implements Serializable {

	public static AuthUser from(User user) {
		return new AuthUser(user.getId(), user.getRole(), user.getName(), user.getLoginCode());
	}
}
