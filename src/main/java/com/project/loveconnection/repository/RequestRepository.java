package com.project.loveconnection.repository;

import com.project.loveconnection.entity.Request;
import com.project.loveconnection.entity.User;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Repository
public interface RequestRepository extends JpaRepository<Request, Long> {

	// ==========================================
	// 1. CÁC HÀM ĐẾM (COUNT) - Dùng cho Thống kê
	// ==========================================

	// Đếm tổng theo trạng thái
	long countByStatus(String status);

	// Đếm việc của 1 Volunteer theo trạng thái
	long countByVolunteerAndStatus(User volunteer, String status);

	// Đếm việc của Volunteer theo NHIỀU trạng thái 
	long countByVolunteerAndStatusIn(User volunteer, Collection<String> statuses);

	// ==========================================
	// 2. CÁC HÀM TÌM KIẾM (SEARCH & LIST) - Dùng cho danh sách
	// ==========================================

	// Lấy Top 10 việc mới nhất
	List<Request> findTop10ByStatusOrderByCreatedAtDesc(String status);

	// Lấy tất cả việc theo trạng thái
	List<Request> findByStatusOrderByCreatedAtDesc(String status);

	// Tìm việc của Volunteer theo Status, sắp xếp theo ngày TẠO (Mới nhất lên đầu)
	List<Request> findByVolunteerAndStatusOrderByCreatedAtDesc(User volunteer, String status);

	// Tìm việc của Volunteer theo Status, sắp xếp theo ngày CẬP NHẬT (Mới nhất lên đầu)
	List<Request> findByVolunteerAndStatusOrderByUpdatedAtDesc(User volunteer, String status);

	// Tìm việc của Volunteer theo NHIỀU trạng thái 
	List<Request> findByVolunteerAndStatusInOrderByUpdatedAtDesc(User volunteer, Collection<String> statuses);

	// Lấy tất cả request đang cần giúp
	@Query("SELECT r FROM Request r WHERE r.status = 'NEW' OR r.status = 'ASSIGNED' ORDER BY r.createdAt DESC")
	List<Request> findRecentRequests(Pageable pageable);

	// ==========================================
	// 3. CÁC HÀM CHO BIỂU ĐỒ (CHARTS)
	// ==========================================

	// Lấy dữ liệu để vẽ biểu đồ Heatmap/Line chart
	List<Request> findByCreatedAtAfter(LocalDateTime date);

	// Lấy các việc đã hoàn thành trong khoảng thời gian (Volunteer Chart 7 ngày)
	List<Request> findByVolunteerAndStatusAndUpdatedAtBetween(User volunteer, String status, LocalDateTime start,
			LocalDateTime end);

	// ==========================================
	// 4. TÌM KIẾM NÂNG CAO (SEARCH QUERY)
	// ==========================================

	// Sử dụng LEFT JOIN để không bị mất các bản ghi chưa có Volunteer hoặc Operator
	@Query("SELECT r FROM Request r " + "LEFT JOIN r.beneficiary b " + "LEFT JOIN r.operator o "
			+ "LEFT JOIN r.volunteer v " + "WHERE " + "(:keyword IS NULL OR :keyword = '' OR "
			+ "  LOWER(r.title) LIKE LOWER(CONCAT('%', :keyword, '%')) OR "
			+ "  LOWER(b.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR "
			+ "  LOWER(o.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR "
			+ "  LOWER(v.fullName) LIKE LOWER(CONCAT('%', :keyword, '%'))) "
			+ "AND (:status IS NULL OR :status = '' OR r.status = :status)")
	Page<Request> searchRequests(@Param("keyword") String keyword, @Param("status") String status, Pageable pageable);

	// Tìm kiếm các request trạng thái NEW, khớp từ khóa ở Title, Description hoặc Address
	@Query("SELECT r FROM Request r WHERE r.status = 'NEW' AND "
			+ "(LOWER(r.title) LIKE LOWER(CONCAT('%', :keyword, '%')) OR "
			+ "LOWER(r.description) LIKE LOWER(CONCAT('%', :keyword, '%')) OR "
			+ "LOWER(r.beneficiary.address) LIKE LOWER(CONCAT('%', :keyword, '%')))")
	Page<Request> searchAvailableRequests(@Param("keyword") String keyword, Pageable pageable);

	// Hàm tìm kiếm cơ bản có hỗ trợ Sort
	Page<Request> findByStatus(String status, Pageable pageable);

	// Tìm theo Volunteer + Status, trả về Page (để phân trang)
	Page<Request> findByVolunteerAndStatus(User volunteer, String status, Pageable pageable);

	@Query("SELECT r FROM Request r " + "LEFT JOIN r.beneficiary b " + "WHERE "
			+ "(:keyword IS NULL OR :keyword = '' OR " + "  LOWER(r.title) LIKE LOWER(CONCAT('%', :keyword, '%'))) "
			+ "AND (:status IS NULL OR :status = '' OR r.status = :status)")
	List<Request> searchRequestsList(@Param("keyword") String keyword, @Param("status") String status);
}