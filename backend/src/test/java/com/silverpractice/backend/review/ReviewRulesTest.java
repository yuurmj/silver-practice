package com.silverpractice.backend.review;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.silverpractice.backend.review.ReviewRules.Decision;

/** 복습 대상 선정·해제 규칙 단위 테스트 (BR-03, BR-05, BR-09, SRS 표 6-2) */
class ReviewRulesTest {

	/** SRS 표 6-2: 카페 주문 혼자 하기 1회 */
	@ParameterizedTest(name = "{0}: 오류 {1}, 힌트 {2} → 복습 대상 {3}")
	@CsvSource({
			"음료(선택을 세 번 바꾼 뒤 목표대로 제출), 0, 0, false",
			"온도(목표와 다른 값을 두 번 제출), 2, 0, true",
			"크기(목표와 다른 값을 한 번 제출), 1, 0, false",
			"포장 여부(오래 고민한 뒤 목표대로 제출), 0, 0, false",
			"주문 확인(힌트를 한 번 보고 통과), 0, 1, true"
	})
	void 표_6_2_예시(String step, int errors, int hints, boolean expectedTarget) {
		assertThat(ReviewRules.meetsSelection(errors, hints)).isEqualTo(expectedTarget);
		Decision decision = ReviewRules.decide(null, 0, errors, hints);
		assertThat(decision).isEqualTo(expectedTarget ? Decision.SELECT : Decision.NONE);
	}

	@Test
	void 오류_2회_이상이면_대상이다_BR03() {
		assertThat(ReviewRules.meetsSelection(3, 0)).isTrue();
		assertThat(ReviewRules.meetsSelection(1, 0)).isFalse();
	}

	@Test
	void 대상인_단계를_오류_힌트_없이_2회_연속_수행하면_해제한다_BR05() {
		assertThat(ReviewRules.decide(WeakStepStatus.TARGET, 0, 0, 0)).isEqualTo(Decision.COUNT_CLEAN);
		assertThat(ReviewRules.decide(WeakStepStatus.TARGET, 1, 0, 0)).isEqualTo(Decision.RELEASE);
	}

	@Test
	void 대상인_단계에서_오류_1회면_연속_횟수가_0이_된다_BR09() {
		assertThat(ReviewRules.decide(WeakStepStatus.TARGET, 1, 1, 0)).isEqualTo(Decision.RESET_STREAK);
	}

	@Test
	void 대상인_단계에서_다시_기준을_넘으면_다시_선정한다() {
		assertThat(ReviewRules.decide(WeakStepStatus.TARGET, 1, 0, 1)).isEqualTo(Decision.SELECT);
		assertThat(ReviewRules.decide(WeakStepStatus.RELEASED, 0, 2, 0)).isEqualTo(Decision.SELECT);
	}

	@Test
	void 해제된_단계를_깨끗하게_수행하면_바뀌는_것이_없다() {
		assertThat(ReviewRules.decide(WeakStepStatus.RELEASED, 2, 0, 0)).isEqualTo(Decision.NONE);
		assertThat(ReviewRules.decide(WeakStepStatus.RELEASED, 2, 1, 0)).isEqualTo(Decision.NONE);
	}
}
