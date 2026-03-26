package com.project.loveconnection.controller;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import com.project.loveconnection.entity.Notification;
import com.project.loveconnection.entity.User;
import com.project.loveconnection.repository.NotificationRepository;

import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.ui.Model;
import java.util.List;

@ControllerAdvice
public class GlobalControllerAdvice {

	@Autowired
	private NotificationRepository notificationRepo;

	@ModelAttribute
	public void addGlobalAttributes(Model model, HttpSession session) {
		// 1. Lấy user hiện tại từ session
		User currentUser = (User) session.getAttribute("currentUser");

		if (currentUser != null) {
			model.addAttribute("myInfo", currentUser);

			List<Notification> notifications = notificationRepo.findByRecipientOrderByCreatedAtDesc(currentUser);

			// Giới hạn chỉ lấy 5-10 thông báo
			if (notifications.size() > 10) {
				notifications = notifications.subList(0, 10);
			}
			model.addAttribute("headerNotifications", notifications);

			// 4. Đếm số lượng chưa đọc để hiện số đỏ trên chuông
			long unreadCount = notificationRepo.countByRecipientAndIsReadFalse(currentUser);
			model.addAttribute("unreadCount", unreadCount);
		}
	}
}