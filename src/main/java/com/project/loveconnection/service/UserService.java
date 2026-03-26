package com.project.loveconnection.service;

import com.project.loveconnection.entity.User;
import com.project.loveconnection.repository.UserRepository;

import jakarta.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

@Service
public class UserService {

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private HttpSession session;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JavaMailSender mailSender; // Thư viện gửi mail

	public User findByEmail(String email) {
		return userRepository.findByEmail(email)
				.orElseThrow(() -> new RuntimeException("Email không tồn tại: " + email));
	}

	// Chức năng 1: Đăng ký người dùng mới
	public User registerUser(User user) {
		if (userRepository.existsByEmail(user.getEmail())) {
			throw new RuntimeException("Email này đã được sử dụng!");
		}

		user.setRole("VOLUNTEER");
		user.setStatus(true);

		user.setFailedAttempt(0); 

		// MÃ HOÁ MẬT KHẨU 
		user.setPassword(passwordEncoder.encode(user.getPassword()));

		return userRepository.save(user);
	}

	// --- 2. ĐĂNG NHẬP (KIỂM TRA CAPTCHA & MẬT KHẨU) ---
	public User loginUser(String email, String password, String captchaAnswer) {

		// A. KIỂM TRA CAPTCHA 
		Integer failedCountSession = (Integer) session.getAttribute("failedAttempts_" + email);
		if (failedCountSession == null)
			failedCountSession = 0;

		if (failedCountSession >= 3) {
			String expectedCaptcha = (String) session.getAttribute("captchaExpected");
			if (captchaAnswer == null || expectedCaptcha == null || !captchaAnswer.equals(expectedCaptcha)) {
				throw new RuntimeException("Phép tính xác thực không đúng!");
			}
		}

		// B. TÌM USER
		User user = userRepository.findByEmail(email).orElseThrow(() -> new RuntimeException("Email không tồn tại!"));

		// C. KIỂM TRA MẬT KHẨU (Dùng matches của BCrypt)
		if (!passwordEncoder.matches(password, user.getPassword())) {

			// Xử lý khi sai mật khẩu
			increaseFailedAttempt(user); 

			// Tăng số lần sai trong Session 
			int currentFail = failedCountSession + 1;
			session.setAttribute("failedAttempts_" + email, currentFail);

			throw new RuntimeException("Sai mật khẩu!");
		}

		// D. KIỂM TRA TRẠNG THÁI
		if (!user.isStatus()) {
			throw new RuntimeException("Tài khoản bị khóa!");
		}

		// E. ĐĂNG NHẬP THÀNH CÔNG -> RESET SỐ LẦN SAI
		resetFailedAttempt(user);
		session.removeAttribute("failedAttempts_" + email); 
		session.removeAttribute("captchaExpected"); 

		return user;
	}

	// Tăng số lần sai vào DB
	private void increaseFailedAttempt(User user) {
		int newFail = user.getFailedAttempt() + 1;
		user.setFailedAttempt(newFail);
		userRepository.save(user);
	}

	// Reset số lần sai về 0
	private void resetFailedAttempt(User user) {
		user.setFailedAttempt(0);
		userRepository.save(user);
	}

	// Sinh phép tính Captcha 
	public void generateCaptcha() {
		Random random = new Random();
		int num1 = random.nextInt(10) + 1; 
		int num2 = random.nextInt(10) + 1;

		String mathQuestion = num1 + " + " + num2 + " = ?";
		String mathAnswer = String.valueOf(num1 + num2);

		// Lưu câu hỏi và đáp án vào Session
		session.setAttribute("captchaQuestion", mathQuestion);
		session.setAttribute("captchaExpected", mathAnswer);
	}

	// Hàm này dành riêng cho Admin dùng để tạo nhân viên
	public User createInternalUser(User user, String role) {
		if (userRepository.existsByEmail(user.getEmail())) {
			throw new RuntimeException("Email này đã tồn tại!");
		}

		// Lấy password thô (từ Controller gửi sang là "123456") -> Mã hoá
		String encodedPassword = passwordEncoder.encode(user.getPassword());
		user.setPassword(encodedPassword);

		user.setRole(role);
		user.setStatus(true);
		return userRepository.save(user);
	}

	// 1. Lấy thông tin User theo ID 
	public User getUserById(Long id) {
		return userRepository.findById(id).orElse(null);
	}

	// 2. Cập nhật thông tin User 
	public void updateUser(User updatedUser) {
		// Bước 1: Tìm user cũ trong DB
		User existingUser = userRepository.findById(updatedUser.getUserId())
				.orElseThrow(() -> new RuntimeException("Không tìm thấy người dùng!"));

		// Bước 2: Chỉ cập nhật các thông tin cho phép sửa (Họ tên, SĐT, Địa chỉ, Email)
		existingUser.setFullName(updatedUser.getFullName());
		existingUser.setPhone(updatedUser.getPhone());
		existingUser.setAddress(updatedUser.getAddress());
		existingUser.setDob(updatedUser.getDob());

		existingUser.setStatus(updatedUser.isStatus());

		// Chỉ cập nhật avatar nếu form có gửi tên ảnh mới sang
		if (updatedUser.getAvatar() != null && !updatedUser.getAvatar().isEmpty()) {
			existingUser.setAvatar(updatedUser.getAvatar());
		}

		userRepository.save(existingUser);
	}

	// Hàm lấy người dùng hiện tại đang đăng nhập 
	public User getCurrentUser() {
		// Lấy user từ Session mà AuthController đã lưu với key "currentUser"
		User user = (User) session.getAttribute("currentUser");

		// Trả về user
		return user;
	}

	// --- PROFILE CONTROLLER ---

	// 1. Hàm findById 
	public User findById(Long id) {
		return userRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Không tìm thấy người dùng với ID: " + id));
	}

	// 2. Hàm updateProfileInfo
	public void updateProfileInfo(Long userId, User formInfo) {
		User user = findById(userId); 

		user.setFullName(formInfo.getFullName());
		user.setPhone(formInfo.getPhone());
		user.setAddress(formInfo.getAddress());

		userRepository.save(user);
	}

	// 3. Hàm changePassword 
	public void changePassword(Long userId, String currentPass, String newPass, String confirmPass) {
		User user = userRepository.findById(userId).orElseThrow();

		// Check pass cũ bằng hàm matches
		if (!passwordEncoder.matches(currentPass, user.getPassword())) {
			throw new RuntimeException("Mật khẩu hiện tại không đúng!");
		}
		if (!newPass.equals(confirmPass))
			throw new RuntimeException("Xác nhận mật khẩu sai!");

		// Kiểm tra độ dài
		if (newPass.length() < 6) {
			throw new RuntimeException("Mật khẩu mới phải có ít nhất 6 ký tự!");
		}

		// Mã hoá pass mới
		user.setPassword(passwordEncoder.encode(newPass));
		userRepository.save(user);
	}

	// Lưu User sau khi điều chỉnh ở phần Profile
	public User save(User user) {
		return userRepository.save(user);
	}

	// Hàm xử lý Quên mật khẩu
	public void processForgotPassword(String email) {
		User user = userRepository.findByEmail(email)
				.orElseThrow(() -> new RuntimeException("Email này chưa đăng ký tài khoản!"));

		// 1. Tạo mật khẩu mới ngẫu nhiên (Lấy 8 ký tự đầu của UUID)
		String newPassword = UUID.randomUUID().toString().substring(0, 8);

		// 2. Mã hoá và Lưu vào DB
		user.setPassword(passwordEncoder.encode(newPassword));
		userRepository.save(user);

		// 3. Gửi Email thông báo
		sendEmail(email, newPassword);
	}

	// Hàm hỗ trợ gửi mail 
	private void sendEmail(String toEmail, String newPassword) {
		SimpleMailMessage message = new SimpleMailMessage();
		message.setTo(toEmail);
		message.setSubject("Love Connection - Cấp lại mật khẩu mới");
		message.setText("Xin chào,\n\n" + "Chúng tôi đã nhận được yêu cầu cấp lại mật khẩu của bạn.\n"
				+ "Mật khẩu mới của bạn là: " + newPassword + "\n\n"
				+ "Vui lòng đăng nhập và đổi lại mật khẩu ngay lập tức.\n" + "Trân trọng,\nLove Connection");

		mailSender.send(message);
	}

	// --- CHỨC NĂNG GỬI MAIL LIÊN HỆ ---
	public void sendContactEmail(String fullName, String fromEmail, String phone, String subject, String content) {
		// Địa chỉ email 
		String myEmail = "nhitruong043@gmail.com";

		SimpleMailMessage message = new SimpleMailMessage();

		// Gửi đến email của tôi
		message.setTo(myEmail);

		// Tiêu đề email
		message.setSubject("[Liên hệ mới] " + subject);

		// Nội dung email
		String emailBody = "Bạn nhận được một yêu cầu liên hệ mới từ Website Love Connection:\n\n"
				+ "--------------------------------------------------\n" + "Họ và tên: " + fullName + "\n"
				+ "Email người gửi: " + fromEmail + "\n" + "Số điện thoại: " + phone + "\n" + "Chủ đề: " + subject
				+ "\n" + "--------------------------------------------------\n\n" + "Nội dung chi tiết:\n" + content;

		message.setText(emailBody);

		// Thực hiện gửi
		mailSender.send(message);
	}

	public Page<User> searchUsers(String keyword, String role, Boolean status, int page, int size) {
		// Sắp xếp theo ID giảm dần (Người mới tạo lên đầu)
		Pageable pageable = PageRequest.of(page - 1, size, Sort.by("userId").descending());

		return userRepository.searchUsers(keyword, role, status, pageable);
	}
}