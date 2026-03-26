package com.project.loveconnection.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.project.loveconnection.entity.Notification;
import com.project.loveconnection.entity.Request;
import com.project.loveconnection.entity.User;
import com.project.loveconnection.repository.NotificationRepository;
import com.project.loveconnection.repository.UserRepository;

@Service
public class NotificationService {

	@Autowired
	private NotificationRepository notificationRepo;

	@Autowired
	private UserRepository userRepo;

	// ==================================================================================
	// 1. ADMIN TẠO YÊU CẦU MỚI -> Thông báo cho: TOÀN BỘ OPERATOR + TOÀN BỘ VOLUNTEER
	// ==================================================================================
	public void notifyNewRequestByAdmin(Request request) {
		String title = "Admin đã tạo yêu cầu mới";
		String message = "Yêu cầu: " + request.getTitle();

		// 1.1 Gửi cho tất cả Operators
		List<User> operators = userRepo.findByRole("OPERATOR");
		for (User op : operators) {
			// Link dẫn đến trang chi tiết của Operator
			createNotification(op, title, message, "/operator/request-detail/" + request.getRequestId());
		}

		// 1.2 Gửi cho tất cả Volunteers
		List<User> volunteers = userRepo.findByRole("VOLUNTEER");
		for (User vol : volunteers) {
			// Link dẫn đến trang chi tiết của Volunteer
			createNotification(vol, "Việc làm mới", "Có cơ hội hỗ trợ mới: " + request.getTitle(),
					"/volunteer/available-requests");
		}
	}

	// ===================================================================================
	// 2. OPERATOR TẠO YÊU CẦU MỚI -> Thông báo cho: TOÀN BỘ ADMIN + TOÀN BỘ VOLUNTEER
	// ===================================================================================
	public void notifyNewRequestByOperator(Request request, User operatorCreator) {
		String title = "Operator đã tạo yêu cầu mới";
		String message = "Operator " + operatorCreator.getFullName() + " vừa tạo yêu cầu: " + request.getTitle();

		// 2.1 Gửi cho tất cả Admins
		List<User> admins = userRepo.findByRole("ADMIN");
		for (User admin : admins) {
			createNotification(admin, title, message, "/admin/request-detail/" + request.getRequestId());
		}

		// 2.2 Gửi cho tất cả Volunteers
		List<User> volunteers = userRepo.findByRole("VOLUNTEER");
		for (User vol : volunteers) {
			createNotification(vol, "Việc làm mới", "Có cơ hội hỗ trợ mới: " + request.getTitle(),
					"/volunteer/available-requests");
		}
	}

	// ==========================================================================================
	// 3. VOLUNTEER NHẬN VIỆC (ACCEPTED) -> Thông báo cho: TOÀN BỘ ADMIN + OPERATOR PHỤ TRÁCH
	// ==========================================================================================
	public void notifyVolunteerAccepted(Request request, User volunteer) {
		String title = "Đã có người nhận việc";
		String message = "TNV " + volunteer.getFullName() + " đã nhận yêu cầu " + request.getRequestId();

		// 3.1 Gửi cho tất cả Admins
		List<User> admins = userRepo.findByRole("ADMIN");
		for (User admin : admins) {
			createNotification(admin, title, message, "/admin/request-detail/" + request.getRequestId());
		}

		// 3.2 Gửi cho Operator phụ trách
		if (request.getOperator() != null) {
			createNotification(request.getOperator(), title, message,
					"/operator/request-detail/" + request.getRequestId());
		}
	}

	// ======================================================================================
	// 4. VOLUNTEER HOÀN THÀNH VIỆC -> Thông báo cho: TOÀN BỘ ADMIN + OPERATOR PHỤ TRÁCH
	// ======================================================================================
	public void notifyVolunteerCompleted(Request request, User volunteer) {
		String title = "Công việc hoàn thành";
		String message = "TNV " + volunteer.getFullName() + " đã hoàn thành yêu cầu " + request.getRequestId();

		// 4.1 Gửi cho tất cả Admins
		List<User> admins = userRepo.findByRole("ADMIN");
		for (User admin : admins) {
			createNotification(admin, title, message, "/admin/request-detail/" + request.getRequestId());
		}

		// 4.2 Gửi cho Operator phụ trách
		if (request.getOperator() != null) {
			createNotification(request.getOperator(), title, message,
					"/operator/request-detail/" + request.getRequestId());
		}
	}

	// ============================
	// HÀM HỖ TRỢ (PRIVATE)
	// ============================
	private void createNotification(User recipient, String title, String message, String link) {
		if (recipient == null)
			return;

		Notification n = new Notification();
		n.setTitle(title);
		n.setMessage(message);
		n.setRecipient(recipient);

		n.setCreatedAt(LocalDateTime.now());
		n.setRead(false);
		n.setLink(link);

		notificationRepo.save(n);
	}
}