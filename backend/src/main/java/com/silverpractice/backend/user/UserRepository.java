package com.silverpractice.backend.user;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

public interface UserRepository extends JpaRepository<User, Long> {

	Optional<User> findByLoginCode(String loginCode);

	boolean existsByLoginCode(String loginCode);

	/**
	 * 사용자 행을 잠그고 읽는다(SELECT ... FOR UPDATE). 트랜잭션이 끝날 때까지 같은 행을 잠그려는 다른 요청은 기다린다.
	 * 한 강사의 연결 해제와 과제 배정이 동시에 와도 차례대로 처리되게 할 때 쓴다 (BR-17).
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select u from User u where u.id = :id")
	Optional<User> findByIdForUpdate(Long id);
}
