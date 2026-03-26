package com.project.loveconnection.controller;

import com.project.loveconnection.entity.User;
import com.project.loveconnection.service.UserService;

import jakarta.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller 
public class AuthController {

	@Autowired
	private UserService userService;

	// 1. Hiển thị trang Đăng ký
	@GetMapping("/register")
	public String showRegisterForm(Model model) {
		model.addAttribute("user", new User()); // Hứng dữ liệu form
		return "register"; 
	}

	// 2. Xử lý khi bấm nút "Đăng ký"
	@PostMapping("/register")
	public String processRegister(@ModelAttribute("user") User user, Model model) {
		try {
			userService.registerUser(user);
			return "redirect:/login";
		} catch (RuntimeException e) {
			model.addAttribute("error", e.getMessage());
			return "register";
		}
	}

	// 3. Hiển thị trang Đăng nhập
	@GetMapping("/login")
	public String showLoginForm() {
		return "login"; 
	}

	// 4. Xử lý đăng nhập
	@PostMapping("/login")
	public String processLogin(@RequestParam String email, @RequestParam String password,
			@RequestParam(required = false) String captchaAnswer, 
			HttpSession session, Model model) {
		try {
			// 1. Gọi hàm login mới (có check captcha và check pass mã hoá)
			User user = userService.loginUser(email, password, captchaAnswer);

			// 2. Lưu user vào session
			session.setAttribute("currentUser", user);

			// 3. Điều hướng theo Role
			String role = user.getRole();
			if (role.equals("ADMIN")) {
				return "redirect:/admin/dashboard";
			} else if (role.equals("OPERATOR")) {
				return "redirect:/operator/dashboard";
			} else {
				return "redirect:/volunteer/dashboard";
			}

		} catch (RuntimeException e) {
			String message = e.getMessage();

			// Kiểm tra nếu là lỗi hệ thống loằng ngoằng ---> hiển thị câu chung chung
			if (message.contains("Null value") || message.contains("primitive type")) {
				model.addAttribute("error", "Lỗi dữ liệu hệ thống. Vui lòng liên hệ Admin!");
			} else {
				model.addAttribute("error", message);
			}

			model.addAttribute("emailInput", email);

			Integer fails = (Integer) session.getAttribute("failedAttempts_" + email);
			if (fails != null && fails >= 3) {
				userService.generateCaptcha();
				model.addAttribute("showCaptcha", true);
				model.addAttribute("captchaQuestion", session.getAttribute("captchaQuestion"));
			}

			return "login";
		}
	}

	// 4. CHỨC NĂNG ĐĂNG XUẤT (LOGOUT)
	@GetMapping("/logout")
	public String logout(HttpSession session) {
		session.invalidate(); 
		return "redirect:/login";
	}

	// 5. Quên mật khẩu
	@GetMapping("/forgot-password")
	public String showForgotPasswordForm() {
		return "forgot-password";
	}

	// 6. Xử lý khi bấm nút "Gửi mật khẩu mới"
	@PostMapping("/forgot-password")
	public String processForgotPassword(@RequestParam String email, Model model) {
		try {
			userService.processForgotPassword(email);
			model.addAttribute("message", "Mật khẩu mới đã được gửi vào email của bạn!");
		} catch (RuntimeException e) {
			model.addAttribute("error", e.getMessage());
		}
		return "forgot-password";
	}
}
