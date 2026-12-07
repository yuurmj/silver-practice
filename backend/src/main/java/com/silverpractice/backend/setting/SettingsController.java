package com.silverpractice.backend.setting;

import java.util.Set;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.silverpractice.backend.auth.AuthUser;
import com.silverpractice.backend.common.ApiException;
import com.silverpractice.backend.user.UserRepository;

/** 접근성 설정 (SC-07, FR-SET-01, 03, 04): 글자 크기와 안내 제안 대기 시간 */
@RestController
@RequestMapping("/api/v1/learner/settings")
public class SettingsController {

	/** 안내 제안 대기 시간 선택지: 30초, 60초, 90초, 0(안 함) (BR-07) */
	static final Set<Integer> IDLE_CHOICES = Set.of(0, 30, 60, 90);

	private final AccessibilitySettingRepository settings;
	private final UserRepository users;

	public SettingsController(AccessibilitySettingRepository settings, UserRepository users) {
		this.settings = settings;
		this.users = users;
	}

	public record SettingsView(String textSize, int idleSeconds) {

		static SettingsView of(AccessibilitySetting s) {
			return new SettingsView(s.getTextSize().apiName(), s.getIdleSeconds());
		}
	}

	/** 바꿀 값만 보내도 된다 (보내지 않은 값은 그대로) */
	public record SettingsRequest(String textSize, Integer idleSeconds) {
	}

	@GetMapping
	@Transactional(readOnly = true)
	public SettingsView get(@AuthenticationPrincipal AuthUser me) {
		return settings.findByUserId(me.id())
				.map(SettingsView::of)
				.orElse(new SettingsView(TextSize.NORMAL.apiName(), AccessibilitySetting.DEFAULT_IDLE_SECONDS));
	}

	@PutMapping
	@Transactional
	public SettingsView update(@AuthenticationPrincipal AuthUser me, @RequestBody SettingsRequest body) {
		AccessibilitySetting setting = settings.findByUserId(me.id())
				.orElseGet(() -> settings.save(new AccessibilitySetting(users.findById(me.id()).orElseThrow())));
		TextSize textSize = body.textSize() == null ? setting.getTextSize()
				: TextSize.fromApi(body.textSize()).orElseThrow(() -> ApiException.badRequest("INVALID_TEXT_SIZE",
						"글자 크기는 normal, large, xlarge 중 하나예요."));
		int idleSeconds = body.idleSeconds() == null ? setting.getIdleSeconds() : body.idleSeconds();
		if (!IDLE_CHOICES.contains(idleSeconds)) {
			throw ApiException.badRequest("INVALID_IDLE_SECONDS", "안내 제안 시간은 0(안 함), 30, 60, 90초 중 하나예요.");
		}
		setting.update(textSize, idleSeconds);
		return SettingsView.of(setting);
	}
}
