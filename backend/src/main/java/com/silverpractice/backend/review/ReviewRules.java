package com.silverpractice.backend.review;

/**
 * 복습 대상 선정·해제 규칙 (SRS 6.1). DB나 스프링 없이 계산만 하므로 단위 테스트로 검증한다.
 * 기준값은 고정값이다 (BR-16).
 */
public final class ReviewRules {

	/** BR-03: 오류 2회 이상이면 복습 대상 */
	public static final int ERROR_THRESHOLD = 2;
	/** BR-03: 힌트 1회 이상이면 복습 대상 */
	public static final int HINT_THRESHOLD = 1;
	/** BR-05: 오류·힌트 없이 2회 연속이면 해제 */
	public static final int RELEASE_STREAK = 2;

	/** 한 단계의 결과로 복습 대상 기록에 할 일 */
	public enum Decision {
		/** 복습 대상으로 선정(또는 다시 선정)하고 연속 횟수를 0으로 */
		SELECT,
		/** 연속 무오류 횟수 +1 */
		COUNT_CLEAN,
		/** 연속 무오류 횟수 +1, 기준에 닿아 해제 */
		RELEASE,
		/** 오류가 1회 있어 연속 횟수만 0으로 (BR-09) */
		RESET_STREAK,
		/** 바뀌는 것 없음 */
		NONE
	}

	private ReviewRules() {
	}

	/** BR-03 */
	public static boolean meetsSelection(int errors, int hints) {
		return errors >= ERROR_THRESHOLD || hints >= HINT_THRESHOLD;
	}

	/** 오류와 힌트가 모두 없는 수행 */
	public static boolean isClean(int errors, int hints) {
		return errors == 0 && hints == 0;
	}

	/**
	 * 혼자 하기 또는 복습 세션에서 한 단계를 마친 결과로 할 일을 정한다.
	 * 따라 하기 세션은 이 메서드를 부르지 않는다 (BR-06).
	 *
	 * @param current 이 과제·단계의 기존 복습 대상 기록 상태. 기록이 없으면 null
	 * @param streak 기존 연속 무오류 횟수
	 */
	public static Decision decide(WeakStepStatus current, int streak, int errors, int hints) {
		if (meetsSelection(errors, hints)) {
			return Decision.SELECT;
		}
		if (current != WeakStepStatus.TARGET) {
			// 대상이 아닌 단계(기록 없음 또는 이미 해제)는 오류 1회여도 바뀌는 것이 없다
			return Decision.NONE;
		}
		if (isClean(errors, hints)) {
			return streak + 1 >= RELEASE_STREAK ? Decision.RELEASE : Decision.COUNT_CLEAN;
		}
		// 오류 1회: 대상 선정 기준에는 못 미치지만 '오류 없이'가 아니므로 연속이 끊긴다 (BR-05, BR-09)
		return Decision.RESET_STREAK;
	}
}
