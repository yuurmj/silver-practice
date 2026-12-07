package com.silverpractice.backend.user;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

	Optional<User> findByLoginCode(String loginCode);

	boolean existsByLoginCode(String loginCode);
}
