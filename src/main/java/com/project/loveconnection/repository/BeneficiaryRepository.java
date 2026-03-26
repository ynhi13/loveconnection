package com.project.loveconnection.repository;

import com.project.loveconnection.entity.Beneficiary;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BeneficiaryRepository extends JpaRepository<Beneficiary, Long> {

	// 1. Tìm theo SĐT 
	Optional<Beneficiary> findByPhone(String phone);

	// 2. Dùng cho trang danh sách (Phân trang) - Trả về Page
	@Query("SELECT b FROM Beneficiary b WHERE " + "(:keyword IS NULL OR :keyword = '' OR "
			+ "  LOWER(b.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR "
			+ "  LOWER(b.address) LIKE LOWER(CONCAT('%', :keyword, '%')) OR "
			+ "  LOWER(b.situation) LIKE LOWER(CONCAT('%', :keyword, '%')) OR "
			+ "  b.phone LIKE CONCAT('%', :keyword, '%')) " + "AND (:status IS NULL OR b.status = :status)")
	Page<Beneficiary> searchPage(@Param("keyword") String keyword, @Param("status") Boolean status, Pageable pageable);

	// 3. Dùng cho Dropdown / Flow (Không phân trang) - Trả về List
	@Query("SELECT b FROM Beneficiary b WHERE " + "(:keyword IS NULL OR :keyword = '' OR "
			+ "  LOWER(b.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR "
			+ "  LOWER(b.address) LIKE LOWER(CONCAT('%', :keyword, '%')) OR "
			+ "  LOWER(b.situation) LIKE LOWER(CONCAT('%', :keyword, '%')) OR "
			+ "  b.phone LIKE CONCAT('%', :keyword, '%')) " + "AND (:status IS NULL OR b.status = :status)")
	List<Beneficiary> searchList(@Param("keyword") String keyword, @Param("status") Boolean status);
}
