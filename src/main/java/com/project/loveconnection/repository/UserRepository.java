package com.project.loveconnection.repository;

import com.project.loveconnection.entity.User;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
	// Tìm kiếm theo email
	Optional<User> findByEmail(String email);

	// Hàm kiểm tra xem email đã tồn tại chưa
	boolean existsByEmail(String email);

	// Đếm số lượng người theo vai trò
	long countByRole(String role);

	@Query("SELECT u FROM User u WHERE " + "(:keyword IS NULL OR :keyword = '' OR "
			+ "  LOWER(u.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR "
			+ "  LOWER(u.email) LIKE LOWER(CONCAT('%', :keyword, '%')) OR "
			+ "  u.phone LIKE CONCAT('%', :keyword, '%')) " + "AND (:role IS NULL OR :role = '' OR u.role = :role) "
			+ "AND (:status IS NULL OR u.status = :status) " + "AND u.role IN ('OPERATOR', 'VOLUNTEER')")
	Page<User> searchUsers(@Param("keyword") String keyword, @Param("role") String role,
			@Param("status") Boolean status, Pageable pageable); 

	// Lấy danh sách mặc định
	List<User> findByRoleIn(List<String> roles);

	List<User> findByRole(String role);
}