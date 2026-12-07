package com.silverpractice.backend.setting;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AccessibilitySettingRepository extends JpaRepository<AccessibilitySetting, Long> {

	Optional<AccessibilitySetting> findByUserId(Long userId);
}
