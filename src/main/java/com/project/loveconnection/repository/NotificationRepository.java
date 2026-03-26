package com.project.loveconnection.repository;

import com.project.loveconnection.entity.Notification;
import com.project.loveconnection.entity.User;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {
	// Lấy thông báo của user cụ thể, sắp xếp mới nhất lên đầu
	List<Notification> findByRecipientOrderByCreatedAtDesc(User recipient);

	// Đếm số thông báo chưa đọc
	long countByRecipientAndIsReadFalse(User recipient);

	// Lấy top 10 thông báo mới nhất (để hiển thị nhanh trên menu)
	List<Notification> findTop10ByRecipientOrderByCreatedAtDesc(User recipient);

	// Lấy danh sách thông báo CHƯA ĐỌC (để hiện lên popup)
	List<Notification> findByRecipientAndIsReadFalseOrderByCreatedAtDesc(User recipient);
}