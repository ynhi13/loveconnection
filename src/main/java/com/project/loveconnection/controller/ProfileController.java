package com.project.loveconnection.controller;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.project.loveconnection.entity.User;
import com.project.loveconnection.service.UserService;

import jakarta.servlet.http.HttpSession;

@Controller
@RequestMapping("/profile")
public class ProfileController {

	private static final String UPLOAD_DIR = "uploads/avatars";

	@Autowired
	private UserService userService;

	// 1. Hiển thị trang Profile
	@GetMapping
	public String showProfile(Model model, HttpSession session) {
		
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null)
			return "redirect:/login";

		// Reload lại từ DB để lấy thông tin mới nhất
		User myInfo = userService.findById(currentUser.getUserId());

		model.addAttribute("myInfo", myInfo);
		model.addAttribute("activePage", "profile");

		// Ép kiểu về String để so sánh chính xác tuyệt đối
		String roleName = String.valueOf(myInfo.getRole()).trim();
		String sidebarPath = "";

		if ("ADMIN".equals(roleName)) {
			sidebarPath = "admin/fragments/sidebar";
		} else if ("OPERATOR".equals(roleName)) {
			sidebarPath = "operator/fragments/sidebar";
		} else if ("VOLUNTEER".equals(roleName)) {
			sidebarPath = "volunteer/fragments/sidebar";
		} else {
			// Fallback nếu lỗi
			sidebarPath = "admin/fragments/sidebar";
		}

		// Gửi cái đường dẫn này sang HTML
		model.addAttribute("sidebarFragment", sidebarPath);

		return "profile";
	}

	// 2. Xử lý RIÊNG việc upload Avatar
	@PostMapping("/update-avatar")
	public String updateAvatar(@RequestParam("avatarFile") MultipartFile avatarFile, HttpSession session,
			RedirectAttributes redirectAttributes) {

		User currentUser = (User) session.getAttribute("currentUser");

		if (avatarFile != null && !avatarFile.isEmpty()) {
			try {
				// Tạo thư mục nếu chưa có
				Path uploadPath = Paths.get(UPLOAD_DIR);
				if (!Files.exists(uploadPath)) {
					Files.createDirectories(uploadPath);
				}

				String fileName = UUID.randomUUID() + "_" + avatarFile.getOriginalFilename();
				Path filePath = uploadPath.resolve(fileName);

				// Lưu file vào ổ cứng
				Files.copy(avatarFile.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);

				User userToUpdate = userService.findById(currentUser.getUserId());

				userToUpdate.setAvatar(fileName);

				userService.save(userToUpdate);

				// Cập nhật session
				session.setAttribute("currentUser", userToUpdate);
				redirectAttributes.addFlashAttribute("successMessage", "Cập nhật ảnh đại diện thành công!");

			} catch (IOException e) {
				e.printStackTrace();
				redirectAttributes.addFlashAttribute("errorMessage", "Lỗi khi lưu file ảnh: " + e.getMessage());
			}
		}

		return "redirect:/profile";
	}

	// 3. Xử lý RIÊNG việc cập nhật thông tin (Tên, SDT...)
	@PostMapping("/update-info")
	public String updateInfo(@ModelAttribute("myInfo") User userForm, HttpSession session,
			RedirectAttributes redirectAttributes) {

		User currentUser = (User) session.getAttribute("currentUser");

		User existingUser = userService.findById(currentUser.getUserId());

		String phoneInput = userForm.getPhone() != null ? userForm.getPhone().trim() : "";
		
		String phoneRegex = "^0\\d{9}$";

		// Kiểm tra: Nếu số điện thoại không rỗng thì bắt buộc phải đúng định dạng
		if (!phoneInput.isEmpty() && !phoneInput.matches(phoneRegex)) {
			redirectAttributes.addFlashAttribute("errorMessage", "Số điện thoại không hợp lệ! (Phải có 10 số và bắt đầu bằng 0)");
			return "redirect:/profile";
		}
		
		// Cập nhật các trường thông tin từ form
		existingUser.setFullName(userForm.getFullName());
		existingUser.setPhone(userForm.getPhone());
		existingUser.setDob(userForm.getDob());
		existingUser.setAddress(userForm.getAddress());

		// Lưu lại
		userService.save(existingUser);

		session.setAttribute("currentUser", existingUser);
		redirectAttributes.addFlashAttribute("successMessage", "Cập nhật thông tin thành công!");

		return "redirect:/profile";
	}

	// 4. Xử lý đổi mật khẩu
	@PostMapping("/change-password")
	public String changePassword(@RequestParam("currentPassword") String currentPass,
			@RequestParam("newPassword") String newPass, @RequestParam("confirmPassword") String confirmPass,
			HttpSession session, RedirectAttributes redirectAttributes) {

		User currentUser = (User) session.getAttribute("currentUser");

		try {
			userService.changePassword(currentUser.getUserId(), currentPass, newPass, confirmPass);
			redirectAttributes.addFlashAttribute("successMessage", "Đổi mật khẩu thành công!");
		} catch (Exception e) {
			redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
		}

		return "redirect:/profile";
	}
}