package com.project.loveconnection.controller;

import com.project.loveconnection.entity.Beneficiary;
import com.project.loveconnection.entity.Notification;
import com.project.loveconnection.entity.Post;
import com.project.loveconnection.entity.Request;
import com.project.loveconnection.entity.SystemConfig;
import com.project.loveconnection.entity.User;
import com.project.loveconnection.repository.BeneficiaryRepository;
import com.project.loveconnection.repository.NotificationRepository;
import com.project.loveconnection.repository.RequestRepository;
import com.project.loveconnection.repository.SystemConfigRepository;
import com.project.loveconnection.repository.UserRepository;
import com.project.loveconnection.service.BeneficiaryService;
import com.project.loveconnection.service.NotificationService;
import com.project.loveconnection.service.PostService;
import com.project.loveconnection.service.RequestService;
import com.project.loveconnection.service.UserService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin")
public class AdminController {

	@Autowired
	private UserService userService;

	@Autowired
	private UserRepository userRepo;

	@Autowired
	private RequestRepository requestRepo;

	@Autowired
	private BeneficiaryRepository beneficiaryRepo;

	@Autowired
	private BeneficiaryService beneficiaryService;

	@Autowired
	private RequestService requestService;

	@Autowired
	private NotificationRepository notificationRepo;

	@Autowired
	private SystemConfigRepository configRepo;

	@Autowired
	private NotificationService notificationService;

	@Autowired
	private PostService postService;

	// ==========================================
	// 1. TRANG DASHBOARD CHÍNH
	// ==========================================
	@GetMapping("/dashboard")
	public String showDashboard(HttpSession session, Model model, @RequestParam(required = false) String keyword,
			@RequestParam(required = false) String status) {

		// 1. Kiểm tra quyền Admin
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN")) {
			return "redirect:/login";
		}
		model.addAttribute("myInfo", currentUser);
		model.addAttribute("activePage", "dashboard");

		// --- A. SỐ LIỆU TỔNG QUAN ---
		long countAllRequests = requestRepo.count();
		long totalOperators = userRepo.countByRole("OPERATOR");
		long totalVolunteers = userRepo.countByRole("VOLUNTEER");
		long totalBeneficiaries = beneficiaryRepo.count();
		long totalPosts = postService.getAllPosts().size();
		long postsToday = postService.countPostsToday();

		model.addAttribute("statTotalRequests", countAllRequests);
		model.addAttribute("statTotalOperators", totalOperators);
		model.addAttribute("statTotalVolunteers", totalVolunteers);
		model.addAttribute("statTotalBeneficiaries", totalBeneficiaries);
		model.addAttribute("totalPosts", totalPosts);
		model.addAttribute("postsToday", postsToday);

		// 2. Phân loại trạng thái 
		long countNew = requestRepo.countByStatus("NEW");
		long countProcessing = requestRepo.countByStatus("PROCESSING");
		long countAssigned = requestRepo.countByStatus("ASSIGNED");
		long countDone = requestRepo.countByStatus("DONE");

		long totalProcessing = countProcessing + countAssigned;

		model.addAttribute("countNew", countNew);
		model.addAttribute("countProcessing", totalProcessing);
		model.addAttribute("countDone", countDone);
		model.addAttribute("totalRequests", countAllRequests);

		model.addAttribute("countVolunteers", totalVolunteers);
		model.addAttribute("countOperators", totalOperators);

		// --- B. XỬ LÝ BIỂU ĐỒ LỊCH SỬ 7 NGÀY ---
		LocalDateTime sevenDaysAgo = LocalDate.now().minusDays(6).atStartOfDay();
		List<Request> recentRequests = requestRepo.findByCreatedAtAfter(sevenDaysAgo);

		List<String> chartLabels = new ArrayList<>();
		List<Long> dataTotal = new ArrayList<>();
		List<Long> dataNew = new ArrayList<>();
		List<Long> dataProcessing = new ArrayList<>();
		List<Long> dataDone = new ArrayList<>();

		DateTimeFormatter dtf = DateTimeFormatter.ofPattern("dd/MM");
		LocalDate today = LocalDate.now();

		for (int i = 6; i >= 0; i--) {
			LocalDate dateLoop = today.minusDays(i);
			chartLabels.add(dateLoop.format(dtf));

			List<Request> requestsOfDay = recentRequests.stream()
					.filter(r -> r.getCreatedAt() != null && r.getCreatedAt().toLocalDate().equals(dateLoop)).toList();

			dataTotal.add((long) requestsOfDay.size());

			dataNew.add(requestsOfDay.stream()
					.filter(r -> r.getStatus() != null && "NEW".equalsIgnoreCase(r.getStatus())).count());

			dataProcessing.add(requestsOfDay.stream().filter(r -> r.getStatus() != null
					&& ("PROCESSING".equalsIgnoreCase(r.getStatus()) || "ASSIGNED".equalsIgnoreCase(r.getStatus())))
					.count());

			dataDone.add(requestsOfDay.stream()
					.filter(r -> r.getStatus() != null && "DONE".equalsIgnoreCase(r.getStatus())).count());
		}

		model.addAttribute("chartLabels", chartLabels);
		model.addAttribute("chartDataTotal", dataTotal);
		model.addAttribute("chartDataNew", dataNew);
		model.addAttribute("chartDataProcessing", dataProcessing);
		model.addAttribute("chartDataDone", dataDone);

		// --- C. XỬ LÝ HEATMAP ---
		List<Request> allRequestsForHeatmap = requestRepo.findAll();
		List<Map<String, Object>> heatmapData = new ArrayList<>();
		Map<String, Integer> freqMap = new HashMap<>();

		for (Request r : allRequestsForHeatmap) {
			if (r.getCreatedAt() == null)
				continue;
			int hour = r.getCreatedAt().getHour();
			int dayOfWeek = r.getCreatedAt().getDayOfWeek().getValue();

			String dayLabel = "";
			switch (dayOfWeek) {
			case 1:
				dayLabel = "T2";
				break;
			case 2:
				dayLabel = "T3";
				break;
			case 3:
				dayLabel = "T4";
				break;
			case 4:
				dayLabel = "T5";
				break;
			case 5:
				dayLabel = "T6";
				break;
			case 6:
				dayLabel = "T7";
				break;
			case 7:
				dayLabel = "CN";
				break;
			}
			String key = dayLabel + "-" + hour;
			freqMap.put(key, freqMap.getOrDefault(key, 0) + 1);
		}

		for (Map.Entry<String, Integer> entry : freqMap.entrySet()) {
			String[] parts = entry.getKey().split("-");
			Map<String, Object> point = new HashMap<>();
			point.put("y", parts[0]);
			point.put("x", Integer.parseInt(parts[1]));
			point.put("v", entry.getValue());
			heatmapData.add(point);
		}
		model.addAttribute("heatmapData", heatmapData);

		// --- D. DANH SÁCH YÊU CẦU ---
		Page<Request> pageResult = requestService.searchRequests(keyword, status, 1, 10);

		model.addAttribute("requestList", pageResult.getContent()); 
		model.addAttribute("keyword", keyword);
		model.addAttribute("status", status);

		return "admin/dashboard";
	}

	// ==========================================
	// TẠO OPERATOR VÀ VOLUNTEER
	// ==========================================

	// 1. Hiển thị form tạo Operator
	@GetMapping("/create-operator")
	public String showCreateOperatorForm(Model model, HttpSession session) {

		User currentUser = (User) session.getAttribute("currentUser");

		if (currentUser == null || !currentUser.getRole().equals("ADMIN")) {
			return "redirect:/login";
		}

		model.addAttribute("user", new User());

		model.addAttribute("myInfo", currentUser);

		return "admin/create-operator";
	}

	// 2. Xử lý tạo Operator
	@PostMapping("/create-operator")
	public String processCreateOperator(@ModelAttribute("user") User user, @RequestParam("role") String role,
			@RequestParam("avatarFile") MultipartFile avatarFile, Model model, HttpSession session) {

		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN")) {
			return "redirect:/login";
		}

		model.addAttribute("myInfo", currentUser);
		
		String phoneInput = user.getPhone() != null ? user.getPhone().trim() : "";
		
        String phoneRegex = "^0\\d{9}$";

        // Kiểm tra: Nếu có nhập số điện thoại thì phải đúng định dạng
        if (!phoneInput.isEmpty() && !phoneInput.matches(phoneRegex)) {
            model.addAttribute("error", "Số điện thoại không hợp lệ! (Phải có 10 số và bắt đầu bằng 0)");
            // Trả về form cũ để người dùng nhập lại
            return "admin/create-operator";
        }
        user.setPhone(phoneInput);
        
		try {
			user.setPassword("123456");

			if (!avatarFile.isEmpty()) {
				try {
					// Dùng UUID để tránh trùng tên file
					String fileName = java.util.UUID.randomUUID() + "_" + avatarFile.getOriginalFilename();

					Path uploadPath = Paths.get("uploads/avatars/");

					if (!Files.exists(uploadPath)) {
						Files.createDirectories(uploadPath);
					}

					InputStream inputStream = avatarFile.getInputStream();
					Files.copy(inputStream, uploadPath.resolve(fileName), StandardCopyOption.REPLACE_EXISTING);

					user.setAvatar(fileName);

				} catch (IOException e) {
					e.printStackTrace();
					user.setAvatar("default-avatar.jpg");
				}
			} else {
				user.setAvatar("default-avatar.jpg");
			}
			
			userService.createInternalUser(user, role);
			String roleName = role.equals("OPERATOR") ? "Tổng đài viên" : "Tình nguyện viên";
			model.addAttribute("success", "Tạo tài khoản " + roleName + " thành công!");

			model.addAttribute("user", new User());
			model.addAttribute("myInfo", currentUser);

			return "admin/create-operator";
		} catch (RuntimeException e) {
			model.addAttribute("error", e.getMessage());
			model.addAttribute("myInfo", currentUser);
			return "admin/create-operator";
		}
	}

	// ==========================================
	// QUẢN LÝ NGƯỜI DÙNG
	// ==========================================

	// Xử lý hiển thị danh sách, tìm kiếm
	@GetMapping("/manage-users")
	public String manageUsers(@RequestParam(name = "keyword", required = false) String keyword,
			@RequestParam(name = "role", required = false) String role,
			@RequestParam(name = "status", required = false) Boolean status,
			@RequestParam(name = "page", defaultValue = "1") int page, 
			Model model, HttpSession session) {

		User currentAdmin = (User) session.getAttribute("currentUser");
		if (currentAdmin == null || !currentAdmin.getRole().equals("ADMIN")) {
			return "redirect:/login";
		}
		model.addAttribute("myInfo", currentAdmin);

		// Xử lý làm sạch từ khóa
		if (keyword != null) {
			keyword = keyword.trim();
			if (keyword.isEmpty())
				keyword = null;
		}
		if (role != null && role.isEmpty())
			role = null;

		// Cấu hình phân trang
		int pageSize = 10;

		// Gọi Service lấy Page
		Page<User> pageResult = userService.searchUsers(keyword, role, status, page, pageSize);

		// Đẩy dữ liệu ra view
		model.addAttribute("users", pageResult.getContent()); 
		model.addAttribute("pageData", pageResult); 

		// Giữ lại bộ lọc
		model.addAttribute("keyword", keyword);
		model.addAttribute("role", role);
		model.addAttribute("status", status);

		return "admin/manage-users";
	}

	// Chức năng: Khóa / Mở khóa tài khoản
	@GetMapping("/users/toggle-status/{id}")
	public String toggleUserStatus(@PathVariable Long id, HttpSession session) {
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN"))
			return "redirect:/login";

		User user = userRepo.findById(id).orElse(null);
		if (user != null) {
			user.setStatus(!user.isStatus());
			userRepo.save(user);
		}
		return "redirect:/admin/manage-users";
	}

	// Chức năng: Xóa tài khoản
	@GetMapping("/users/delete/{id}")
	public String deleteUser(@PathVariable Long id, HttpSession session, RedirectAttributes redirectAttributes) {
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN"))
			return "redirect:/login";

		try {
			// Thử thực hiện lệnh xóa
			userRepo.deleteById(id);

			// Nếu xóa thành công, gửi thông báo xanh
			redirectAttributes.addFlashAttribute("success", "Xóa tài khoản thành công!");

		} catch (Exception e) {
			// Nếu có lỗi (Ví dụ: Lỗi ràng buộc khóa ngoại do đã Like/Comment)
			e.printStackTrace(); // In lỗi ra console để dev xem (nếu cần)

			// Gửi thông báo đỏ cho người dùng
			redirectAttributes.addFlashAttribute("error",
					"Không thể xóa tài khoản này vì họ đã có dữ liệu hoạt động (Bài viết, Like, Comment...). Vui lòng chọn Khóa tài khoản thay vì Xóa.");
		}

		return "redirect:/admin/manage-users";
	}

	// Hiển thị form chỉnh sửa
	@GetMapping("/users/edit/{id}")
	public String showEditUserForm(@PathVariable("id") Long userId, Model model, HttpSession session) {

		User admin = (User) session.getAttribute("currentUser");
		if (admin == null)
			return "redirect:/login";
		model.addAttribute("myInfo", admin);

		// Lấy thông tin User cần sửa
		User userToEdit = userService.getUserById(userId);
		if (userToEdit != null) {
			model.addAttribute("user", userToEdit);
			return "admin/edit-user";
		}
		return "redirect:/admin/manage-users?error=UserNotFound";
	}

	// Xử lý lưu thông tin sau khi sửa
	@PostMapping("/users/update")
	public String updateUser(@ModelAttribute("user") User userForm,
			@RequestParam("avatarFile") MultipartFile avatarFile, RedirectAttributes redirectAttributes,
			HttpSession session) {

		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN"))
			return "redirect:/login";

		try {
			User existingUser = userRepo.findById(userForm.getUserId()).orElse(null);

			if (existingUser == null) {
				redirectAttributes.addFlashAttribute("error", "Không tìm thấy người dùng!");
				return "redirect:/admin/manage-users";
			}
			
			String phoneInput = userForm.getPhone().trim();
            // Regex: Bắt đầu bằng 0, theo sau là 9 chữ số (Tổng 10 số)
            String phoneRegex = "^0\\d{9}$"; 

            if (!phoneInput.isEmpty() && !phoneInput.matches(phoneRegex)) {
                // Nếu nhập sai định dạng -> Báo lỗi và quay lại trang sửa
                redirectAttributes.addFlashAttribute("error", "Số điện thoại không hợp lệ! (Phải có 10 số và bắt đầu bằng 0)");
                return "redirect:/admin/users/edit/" + userForm.getUserId();
            }

			existingUser.setFullName(userForm.getFullName());
			existingUser.setPhone(userForm.getPhone());
			existingUser.setAddress(userForm.getAddress());
			existingUser.setDob(userForm.getDob());
			existingUser.setStatus(userForm.isStatus());

			if (!avatarFile.isEmpty()) {
				try {
					String fileName = java.util.UUID.randomUUID() + "_" + avatarFile.getOriginalFilename();

					Path uploadPath = Paths.get("uploads/avatars");

					if (!Files.exists(uploadPath)) {
						Files.createDirectories(uploadPath);
					}

					Path filePath = uploadPath.resolve(fileName);
					Files.copy(avatarFile.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);

					// Cập nhật tên ảnh mới vào DB
					existingUser.setAvatar(fileName);

					System.out.println("Admin đã lưu ảnh tại: " + filePath.toAbsolutePath().toString());
				} catch (IOException e) {
					e.printStackTrace();
					redirectAttributes.addFlashAttribute("error", "Lỗi upload ảnh: " + e.getMessage());
					return "redirect:/admin/users/edit/" + userForm.getUserId();
				}
			}

			userRepo.save(existingUser);

			redirectAttributes.addFlashAttribute("success", "Cập nhật thông tin thành công!");
			return "redirect:/admin/manage-users";

		} catch (Exception e) {
			redirectAttributes.addFlashAttribute("error", "Lỗi cập nhật: " + e.getMessage());
			return "redirect:/admin/users/edit/" + userForm.getUserId();
		}
	}

	// Xem chi tiết người dùng
	@GetMapping("/users/detail/{id}")
	public String viewUserDetail(@PathVariable("id") Long id, Model model, HttpSession session) {
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN")) {
			return "redirect:/login";
		}

		User user = userService.getUserById(id);
		if (user == null) {
			return "redirect:/admin/manage-users";
		}
		model.addAttribute("user", user);
		return "admin/user-detail";
	}

	// ==========================================
	// QUẢN LÝ NGƯỜI CẦN GIÚP
	// ==========================================

	@GetMapping("/manage-beneficiaries")
	public String manageBeneficiaries(@RequestParam(name = "keyword", required = false) String keyword,
			@RequestParam(name = "status", required = false) Boolean status,
			@RequestParam(name = "page", defaultValue = "1") int page, 
			Model model, HttpSession session) {

		// 1. Kiểm tra quyền Admin
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN")) {
			return "redirect:/login";
		}
		model.addAttribute("myInfo", currentUser);
		model.addAttribute("activePage", "beneficiaries");

		// 2. Xử lý từ khóa
		if (keyword != null) {
			keyword = keyword.trim();
			if (keyword.isEmpty())
				keyword = null;
		}

		// 3. Gọi Service
		Page<Beneficiary> pageResult = beneficiaryService.getBeneficiaries(keyword, status, page, 10);

		// 4. Trả dữ liệu ra View
		model.addAttribute("beneficiaries", pageResult.getContent());

		// Thanh phân trang
		model.addAttribute("pageData", pageResult);

		model.addAttribute("keyword", keyword);
		model.addAttribute("status", status);

		return "admin/manage-beneficiaries";
	}

	// --- Form Thêm mới ---
	@GetMapping("/create-beneficiary")
	public String showCreateBeneficiary(Model model, HttpSession session) {
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN")) {
			return "redirect:/login";
		}
		model.addAttribute("myInfo", currentUser);
		model.addAttribute("beneficiary", new Beneficiary());
		return "admin/create-beneficiary";
	}

	@PostMapping("/create-beneficiary")
	public String processCreateBeneficiary(@ModelAttribute("beneficiary") Beneficiary beneficiary,
			RedirectAttributes redirectAttributes, HttpSession session) {

		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN"))
			return "redirect:/login";

		try {
			String phoneInput = beneficiary.getPhone() != null ? beneficiary.getPhone().trim() : "";
            String phoneRegex = "^0\\d{9}$";

            if (!phoneInput.isEmpty() && !phoneInput.matches(phoneRegex)) {
                redirectAttributes.addFlashAttribute("error", "Số điện thoại không hợp lệ! (Phải có 10 số và bắt đầu bằng 0)");
                return "redirect:/admin/create-beneficiary"; 
            }
            beneficiary.setPhone(phoneInput);
            
			beneficiary.setStatus(true);
			beneficiaryRepo.save(beneficiary);
			redirectAttributes.addFlashAttribute("success", "Thêm hồ sơ mới thành công!");
		} catch (Exception e) {
			redirectAttributes.addFlashAttribute("error", "Lỗi: " + e.getMessage());
		}
		return "redirect:/admin/manage-beneficiaries";
	}

	// KHÓA / MỞ KHÓA ---
	@GetMapping("/beneficiaries/toggle-status/{id}")
	public String toggleBeneficiaryStatus(@PathVariable Long id, RedirectAttributes redirectAttributes,
			HttpSession session) {

		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN"))
			return "redirect:/login";

		Beneficiary b = beneficiaryRepo.findById(id).orElse(null);
		if (b != null) {
			b.setStatus(!b.isStatus()); // Đảo ngược trạng thái (True -> False và ngược lại)
			beneficiaryRepo.save(b);

			String statusMsg = b.isStatus() ? "được mở khóa" : "bị khóa";
			redirectAttributes.addFlashAttribute("success", "Hồ sơ của " + b.getFullName() + " đã " + statusMsg + ".");
		} else {
			redirectAttributes.addFlashAttribute("error", "Không tìm thấy hồ sơ!");
		}
		return "redirect:/admin/manage-beneficiaries";
	}

	// XÓA ---
	@GetMapping("/beneficiaries/delete/{id}")
	public String deleteBeneficiary(@PathVariable Long id, RedirectAttributes redirectAttributes, HttpSession session) {

		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN"))
			return "redirect:/login";

		try {
			beneficiaryRepo.deleteById(id);
			redirectAttributes.addFlashAttribute("success", "Xóa hồ sơ thành công!");
		} catch (Exception e) {
			redirectAttributes.addFlashAttribute("error",
					"Không thể xóa hồ sơ này vì đang có lịch sử yêu cầu hỗ trợ. Hãy chọn 'Khóa' thay vì Xóa.");
		}
		return "redirect:/admin/manage-beneficiaries";
	}

	// Hiển thị form edit
	@GetMapping("/beneficiaries/edit/{id}")
	public String showEditBeneficiary(@PathVariable("id") Long id, Model model, HttpSession session) {
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN")) {
			return "redirect:/login";
		}
		model.addAttribute("myInfo", currentUser);

		// Tìm hồ sơ theo ID
		Beneficiary b = beneficiaryRepo.findById(id).orElse(null);
		if (b != null) {
			model.addAttribute("beneficiary", b);
			return "admin/edit-beneficiary";
		}

		return "redirect:/admin/manage-beneficiaries?error=NotFound";
	}

	// Xử lý lưu sau khi sửa
	@PostMapping("/beneficiaries/update")
	public String updateBeneficiary(@ModelAttribute("beneficiary") Beneficiary bForm,
			RedirectAttributes redirectAttributes, HttpSession session) {

		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN"))
			return "redirect:/login";

		try {
			// Lấy dữ liệu cũ từ DB
			Beneficiary existingB = beneficiaryRepo.findById(bForm.getId()).orElse(null);
			
			if (existingB != null) {
				String phoneInput = bForm.getPhone() != null ? bForm.getPhone().trim() : "";
                String phoneRegex = "^0\\d{9}$";

                if (!phoneInput.isEmpty() && !phoneInput.matches(phoneRegex)) {
                    redirectAttributes.addFlashAttribute("error", "Cập nhật thất bại: Số điện thoại không hợp lệ!");
                    
                    return "redirect:/admin/beneficiaries/edit/" + bForm.getId();
                }
                
				existingB.setFullName(bForm.getFullName());
				existingB.setPhone(phoneInput);
				existingB.setAddress(bForm.getAddress());
				existingB.setDob(bForm.getDob());
				existingB.setSituation(bForm.getSituation());
				existingB.setStatus(bForm.isStatus());

				beneficiaryRepo.save(existingB);

				redirectAttributes.addFlashAttribute("success", "Cập nhật hồ sơ thành công!");
			} else {
				redirectAttributes.addFlashAttribute("error", "Không tìm thấy hồ sơ!");
			}
		} catch (Exception e) {
			redirectAttributes.addFlashAttribute("error", "Lỗi: " + e.getMessage());
			return "redirect:/admin/beneficiaries/edit/" + bForm.getId();
		}
		return "redirect:/admin/manage-beneficiaries";
	}

	// Xem chi tiết Beneficiary
	@GetMapping("/beneficiaries/detail/{id}")
	public String viewBeneficiaryDetail(@PathVariable("id") Long id, Model model, HttpSession session) {
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN")) {
			return "redirect:/login";
		}

		// Tìm beneficiary
		Beneficiary b = beneficiaryRepo.findById(id).orElse(null);
		if (b == null) {
			return "redirect:/admin/manage-beneficiaries?error=NotFound";
		}

		model.addAttribute("beneficiary", b);
		return "admin/beneficiary-detail";
	}

	// ==========================================
	// QUẢN LÝ YÊU CẦU (REQUESTS)
	// ==========================================

	@GetMapping("/manage-requests")
	public String manageRequests(@RequestParam(name = "keyword", required = false) String keyword,
			@RequestParam(name = "status", required = false) String status,
			@RequestParam(name = "page", defaultValue = "1") int page,
			Model model, HttpSession session) {

		User currentAdmin = (User) session.getAttribute("currentUser");
		if (currentAdmin == null || !currentAdmin.getRole().equals("ADMIN")) {
			return "redirect:/login";
		}
		model.addAttribute("myInfo", currentAdmin);
		model.addAttribute("activePage", "requests");

		// Xử lý chuỗi rỗng
		if (keyword != null) {
			keyword = keyword.trim();
			if (keyword.isEmpty())
				keyword = null;
		}
		if (status != null && status.isEmpty())
			status = null;

		// 3. Gọi Service lấy Page
		Page<Request> pageResult = requestService.searchRequests(keyword, status, page, 10);

		// 4. Trả dữ liệu về View
		model.addAttribute("requests", pageResult.getContent());
		model.addAttribute("pageData", pageResult); 

		model.addAttribute("keyword", keyword);
		model.addAttribute("status", status);

		return "admin/manage-requests";
	}

	// Xem chi tiết yêu cầu
	@GetMapping("/request-detail/{id}")
	public String viewRequestDetail(@PathVariable("id") Long id, Model model, HttpSession session) {
		// 1. Kiểm tra đăng nhập
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN")) {
			return "redirect:/login";
		}

		Request request = requestService.findById(id);

		if (request == null) {
			return "redirect:/admin/manage-requests?error=NotFound";
		}

		model.addAttribute("req", request);

		return "admin/request-detail";
	}

	// HIỂN THỊ FORM TẠO MỚI
	@GetMapping("/requests/create")
	public String showCreateForm(Model model, HttpSession session) {
		// 1. Kiểm tra đăng nhập 
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN")) {
			return "redirect:/login";
		}

		model.addAttribute("req", new Request());
		model.addAttribute("pageTitle", "Tạo Yêu Cầu Mới");

		model.addAttribute("beneficiaries", beneficiaryRepo.findAll());
		model.addAttribute("volunteers", userRepo.findByRole("VOLUNTEER"));
		model.addAttribute("operators", userRepo.findByRole("OPERATOR"));

		return "admin/request-form";
	}

	// HIỂN THỊ FORM CHỈNH SỬA 
	@GetMapping("/requests/edit/{id}")
	public String showEditForm(@PathVariable("id") Long id, Model model, HttpSession session) {
		// 1. Kiểm tra đăng nhập 
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN")) {
			return "redirect:/login";
		}

		Request request = requestService.findById(id);

		if (request == null) {
			return "redirect:/admin/manage-requests?error=NotFound";
		}

		model.addAttribute("req", request);
		model.addAttribute("pageTitle", "Chỉnh Sửa Yêu Cầu " + id);

		model.addAttribute("beneficiaries", beneficiaryRepo.findAll());
		model.addAttribute("volunteers", userRepo.findByRole("VOLUNTEER"));
		model.addAttribute("operators", userRepo.findByRole("OPERATOR"));

		return "admin/request-form";
	}

	// --- 3. HÀM LƯU DỮ LIỆU ---
	@PostMapping("/requests/save")
	public String saveRequest(@ModelAttribute("req") Request request,
			@RequestParam(value = "beneficiaryId", required = false) Long beneficiaryId,
			@RequestParam(value = "volunteerId", required = false) Long volunteerId,
			@RequestParam(value = "operatorId", required = false) Long operatorId, HttpSession session,
			RedirectAttributes redirectAttributes) {

		// 1. Check quyền
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !"ADMIN".equals(currentUser.getRole())) {
			return "redirect:/login";
		}

		try {
			boolean isNew = (request.getRequestId() == null);
			String oldStatus = "NEW"; // Mặc định nếu là tạo mới

			// 2. Xử lý logic Ngày tháng & Lấy trạng thái CŨ
			if (isNew) {
				request.setCreatedAt(LocalDateTime.now());
				if (request.getStatus() == null || request.getStatus().trim().isEmpty()) {
					request.setStatus("NEW");
				}
			} else {
				// Lấy dữ liệu cũ để giữ ngày tạo và CHECK LOGIC TRẠNG THÁI
				Request oldReq = requestService.findById(request.getRequestId());
				if (oldReq != null) {
					request.setCreatedAt(oldReq.getCreatedAt());
					oldStatus = oldReq.getStatus(); // Lưu lại trạng thái cũ
					request.setUpdatedAt(LocalDateTime.now());
				}
			}

			String newStatus = request.getStatus();

			// Rule 1: Từ "Đang xử lý" về "Mới" -> LOẠI BỎ VOLUNTEER
			if ("NEW".equals(newStatus)) {
				volunteerId = null;
				request.setVolunteer(null);
			}

			// Rule 2: Chuyển sang "Đang xử lý" (ASSIGNED) -> PHẢI CÓ VOLUNTEER
			if ("ASSIGNED".equals(newStatus)) {
				if (volunteerId == null) {
					throw new RuntimeException(
							"Không thể chuyển sang trạng thái 'Đang xử lý' mà chưa chọn Tình nguyện viên!");
				}
			}

			// Rule 3: Từ "Mới" -> Không được nhảy cóc sang "Hoàn thành"
			if ("NEW".equals(oldStatus) && "DONE".equals(newStatus)) {
				throw new RuntimeException(
						"Không thể chuyển trực tiếp từ 'Mới' sang 'Hoàn thành'. Phải qua bước xử lý!");
			}
			
			// 3. XỬ LÝ LIÊN KẾT DỮ LIỆU

			if (beneficiaryId != null) {
				Beneficiary b = beneficiaryRepo.findById(beneficiaryId).orElse(null);
				request.setBeneficiary(b);
			}

			if (volunteerId != null) {
				User vol = userRepo.findById(volunteerId).orElse(null);
				request.setVolunteer(vol);
			} else {
				// Nếu form gửi null hoặc bị Rule 1 ép về null
				request.setVolunteer(null);
			}

			if (operatorId != null) {
				User op = userRepo.findById(operatorId).orElse(null);
				request.setOperator(op);
			}

			// 4. Lưu
			Request savedRequest = requestRepo.save(request);

			if (isNew) {
				notificationService.notifyNewRequestByAdmin(savedRequest);
			}

			redirectAttributes.addFlashAttribute("success", "Lưu yêu cầu thành công!");

		} catch (Exception e) {
			e.printStackTrace();
			redirectAttributes.addFlashAttribute("error", "Lỗi: " + e.getMessage());

			// Redirect lại đúng trang để sửa
			if (request.getRequestId() == null)
				return "redirect:/admin/requests/create";
			return "redirect:/admin/requests/edit/" + request.getRequestId();
		}

		return "redirect:/admin/manage-requests";
	}

	// --- 4. HÀM XÓA YÊU CẦU ---
	@GetMapping("/requests/delete/{id}")
	public String deleteRequest(@PathVariable("id") Long id, HttpSession session,
			RedirectAttributes redirectAttributes) {

		// Check quyền
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN")) {
			return "redirect:/login";
		}

		try {
			requestRepo.deleteById(id);
			redirectAttributes.addFlashAttribute("success", "Đã xóa yêu cầu thành công!");
		} catch (Exception e) {
			redirectAttributes.addFlashAttribute("error", "Không thể xóa (có thể do ràng buộc dữ liệu).");
		}

		return "redirect:/admin/manage-requests";
	}

	// ==========================================
	// QUẢN LÝ BÀI VIẾT (POSTS)
	// ==========================================

	// 1. Hiển thị danh sách bài viết (Có Search, Filter, Pagination)
	@GetMapping("/manage-posts")
	public String managePosts(@RequestParam(name = "keyword", required = false) String keyword,
			@RequestParam(name = "status", required = false) String status, 
			@RequestParam(name = "page", defaultValue = "1") int page, 
			Model model, HttpSession session) {

		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN")) {
			return "redirect:/login";
		}

		model.addAttribute("myInfo", currentUser);
		model.addAttribute("activePage", "posts");

		// Xử lý keyword
		if (keyword != null) {
			keyword = keyword.trim();
			if (keyword.isEmpty())
				keyword = null;
		}

		// Xử lý status 
		Boolean activeStatus = null;
		if (status != null && !status.isEmpty()) {
			if ("true".equals(status))
				activeStatus = true;
			else if ("false".equals(status))
				activeStatus = false;
		}

		// Gọi Service (Lấy 10 bài viết mỗi trang)
		Page<Post> pageResult = postService.searchPosts(keyword, activeStatus, page, 10);

		model.addAttribute("posts", pageResult.getContent()); 
		model.addAttribute("pageData", pageResult); 

		// Trả lại các tham số để giữ trên form search
		model.addAttribute("keyword", keyword);
		model.addAttribute("status", status);

		return "admin/manage-posts";
	}

	// 2. Xem chi tiết bài viết & Quản lý bình luận
	@GetMapping("/post-detail/{id}")
	public String postDetail(@PathVariable Long id, Model model, HttpSession session) {
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN")) {
			return "redirect:/login";
		}
		model.addAttribute("myInfo", currentUser);

		Post post = postService.findById(id);
		if (post == null) {
			return "redirect:/admin/manage-posts";
		}
		model.addAttribute("post", post);

		return "admin/post-detail";
	}

	// 3. Khóa / Mở khóa bài viết
	@GetMapping("/toggle-post/{id}")
	public String togglePostStatus(@PathVariable Long id, RedirectAttributes redirectAttributes, HttpSession session) {
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN")) {
			return "redirect:/login";
		}

		try {
			postService.togglePostStatus(id);
			redirectAttributes.addFlashAttribute("successMessage", "Đã thay đổi trạng thái bài viết thành công!");
		} catch (Exception e) {
			redirectAttributes.addFlashAttribute("errorMessage", "Có lỗi xảy ra: " + e.getMessage());
		}
		return "redirect:/admin/manage-posts";
	}

	// 4. Xóa bài viết
	@GetMapping("/delete-post/{id}")
	public String adminDeletePost(@PathVariable Long id, HttpSession session, RedirectAttributes redirectAttributes) {
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN")) {
			return "redirect:/login";
		}

		try {
			postService.deletePost(id, currentUser);
			redirectAttributes.addFlashAttribute("successMessage", "Đã xóa bài viết thành công!");
		} catch (Exception e) {
			redirectAttributes.addFlashAttribute("errorMessage", "Không thể xóa: " + e.getMessage());
		}
		// Redirect về trang quản lý
		return "redirect:/admin/manage-posts";
	}

	// 5. Xóa bình luận xấu 
	@GetMapping("/delete-comment/{commentId}")
	public String adminDeleteComment(@PathVariable Long commentId, HttpSession session,
			RedirectAttributes redirectAttributes, HttpServletRequest request) {
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN")) {
			return "redirect:/login";
		}

		try {
			postService.deleteComment(commentId, currentUser);
			redirectAttributes.addFlashAttribute("successMessage", "Đã xóa bình luận vi phạm.");
		} catch (Exception e) {
			redirectAttributes.addFlashAttribute("errorMessage", "Lỗi xóa bình luận: " + e.getMessage());
		}

		// Dùng Referer để quay lại đúng trang chi tiết bài viết đang xem
		String referer = request.getHeader("Referer");
		return "redirect:" + (referer != null ? referer : "/admin/manage-posts");
	}

	// ==========================================
	// HÀM CHẠY TỰ ĐỘNG CHO MỌI REQUEST (Global Model Attributes)
	// ==========================================
	@GetMapping("/notifications/read-all")
	public String markAllAsRead(HttpSession session, HttpServletRequest request) {
		User currentUser = (User) session.getAttribute("currentUser");

		if (currentUser != null) {
			// Lấy thông báo của user và set đã đọc
			List<Notification> list = notificationRepo.findByRecipientOrderByCreatedAtDesc(currentUser);
			boolean needSave = false;
			for (Notification n : list) {
				if (!n.isRead()) {
					n.setRead(true);
					needSave = true;
				}
			}
			if (needSave) {
				notificationRepo.saveAll(list);
			}
		}

		// Quay lại trang cũ
		String referer = request.getHeader("Referer");
		if (referer != null && !referer.isEmpty()) {
			return "redirect:" + referer;
		}
		return "redirect:/admin/dashboard";
	}

	// ==========================================
	// BLOG CỘNG ĐỒNG
	// ==========================================

	// 1. HIỂN THỊ TRANG BLOG
	@GetMapping("/blog")
	public String showBlog(HttpSession session, Model model) {
		// Check quyền
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN")) {
			return "redirect:/login";
		}

		model.addAttribute("activePage", "blog");
		model.addAttribute("myInfo", currentUser);

		// Lấy danh sách bài viết
		List<Post> posts = postService.getAllActivePosts();
		model.addAttribute("posts", posts);

		return "admin/blog";
	}

	// 2. ADMIN ĐĂNG BÀI
	@PostMapping("/blog/create")
	public String blogCreatePost(@RequestParam("content") String content,
			@RequestParam(value = "imageFiles", required = false) MultipartFile[] imageFiles, HttpSession session,
			RedirectAttributes redirectAttributes) {
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN")) {
			return "redirect:/login";
		}

		try {
			boolean hasImage = imageFiles != null && imageFiles.length > 0 && !imageFiles[0].isEmpty();

			if (content.trim().isEmpty() && !hasImage) {
				redirectAttributes.addFlashAttribute("errorMessage", "Nội dung hoặc hình ảnh không được để trống!");
			} else {
				Post post = new Post();
				post.setContent(content);
				post.setAuthor(currentUser);
				post.setCreatedAt(LocalDateTime.now());
				post.setActive(true);

				postService.savePost(post, imageFiles);
				redirectAttributes.addFlashAttribute("successMessage", "Đăng bài thành công!");
			}
		} catch (Exception e) {
			redirectAttributes.addFlashAttribute("errorMessage", "Lỗi: " + e.getMessage());
		}
		return "redirect:/admin/blog";
	}

	// 3. ADMIN CẬP NHẬT BÀI
	@PostMapping("/blog/update")
	public String blogUpdatePost(@RequestParam("id") Long id, @RequestParam("content") String content,
			@RequestParam(value = "imageFiles", required = false) MultipartFile[] imageFiles, HttpSession session,
			RedirectAttributes redirectAttributes) {
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN")) {
			return "redirect:/login";
		}

		try {
			Post oldPost = postService.findById(id);
			if (oldPost != null && oldPost.getAuthor().getUserId().equals(currentUser.getUserId())) {

				oldPost.setContent(content);

				// Kiểm tra người dùng có up ảnh mới không
				boolean hasNewImages = imageFiles != null && imageFiles.length > 0 && !imageFiles[0].isEmpty();

				if (hasNewImages) {
					// Nếu có ảnh mới -> Xóa sạch ảnh cũ 
					postService.deletePostImages(oldPost);
				}
				// Xóa ảnh cũ, hàm savePost sẽ thêm ảnh mới 
				postService.savePost(oldPost, imageFiles);
				redirectAttributes.addFlashAttribute("successMessage", "Đã cập nhật bài viết.");
			} else {
				redirectAttributes.addFlashAttribute("errorMessage", "Bạn chỉ có thể sửa bài viết của mình.");
			}
		} catch (Exception e) {
			redirectAttributes.addFlashAttribute("errorMessage", "Lỗi: " + e.getMessage());
		}
		return "redirect:/admin/blog";
	}

	// 4. ADMIN XOÁ BÀI
	@GetMapping("/blog/delete/{id}")
	public String blogDeletePost(@PathVariable("id") Long postId, HttpSession session,
			RedirectAttributes redirectAttributes) {
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN")) {
			return "redirect:/login";
		}

		try {
			postService.deletePost(postId, currentUser);
			redirectAttributes.addFlashAttribute("successMessage", "Đã xóa bài viết.");
		} catch (Exception e) {
			redirectAttributes.addFlashAttribute("errorMessage", "Lỗi: " + e.getMessage());
		}
		
		return "redirect:/admin/blog";
	}

	// 5. ADMIN KHÓA BÀI VIẾT 
	@GetMapping("/blog/lock/{id}")
	public String blogLockPost(@PathVariable("id") Long postId, HttpSession session,
			RedirectAttributes redirectAttributes) {
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN")) {
			return "redirect:/login";
		}

		try {
			postService.togglePostStatus(postId);
			redirectAttributes.addFlashAttribute("successMessage", "Đã thay đổi trạng thái ẩn/hiện.");
		} catch (Exception e) {
			redirectAttributes.addFlashAttribute("errorMessage", "Lỗi: " + e.getMessage());
		}
		return "redirect:/admin/blog";
	}

	// 6. THẢ TYM & BÌNH LUẬN 
	@PostMapping("/blog/like/{id}")
	public String blogLikePost(@PathVariable("id") Long postId, HttpSession session, HttpServletRequest request) {
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN"))
			return "redirect:/login";

		postService.toggleLike(postId, currentUser);

		// Quay lại đúng trang
		String referer = request.getHeader("Referer");
		return "redirect:" + (referer != null ? referer : "/admin/blog");
	}

	@PostMapping("/blog/comment/{postId}")
	public String blogCommentPost(@PathVariable("postId") Long postId, @RequestParam("content") String content,
			HttpSession session) {
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN"))
			return "redirect:/login";

		postService.addComment(postId, content, currentUser);
		return "redirect:/admin/blog";
	}

	// 7. Xóa bình luận
	@GetMapping("/blog/comment/delete/{id}")
	public String blogDeleteComment(@PathVariable("id") Long commentId, HttpSession session,
			RedirectAttributes redirectAttributes) {
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN"))
			return "redirect:/login";

		try {
			postService.deleteComment(commentId, currentUser);
		} catch (Exception e) {
			redirectAttributes.addFlashAttribute("errorMessage", "Lỗi: " + e.getMessage());
		}
		return "redirect:/admin/blog";
	}

	// 8. XEM PROFILE NGƯỜI DÙNG
	@GetMapping("/blog/profile/{userId}")
	public String showUserProfile(@PathVariable("userId") Long userId, HttpSession session, Model model) {
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !"ADMIN".equals(currentUser.getRole())) {
			return "redirect:/login";
		}

		// 1. Tìm user cần xem
		User targetUser = userService.findById(userId);
		if (targetUser == null) {
			return "redirect:/admin/blog";
		}

		// 2. Lấy danh sách bài viết của user đó
		List<Post> userPosts = postService.getPostsByAuthor(targetUser);

		model.addAttribute("targetUser", targetUser); // Người chủ profile
		model.addAttribute("posts", userPosts); // List bài viết của họ
		model.addAttribute("myInfo", currentUser); // Admin đang đăng nhập
		model.addAttribute("activePage", "blog"); // Giữ menu Blog sáng

		return "admin/profile_blog";
	}

	// ==========================================
	// CÀI ĐẶT HỆ THỐNG
	// ==========================================

	// 1. Hiển thị danh sách cài đặt
	@GetMapping("/settings")
	public String showSettings(Model model, HttpSession session) {

		// --- BẢO MẬT ---
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN")) {
			return "redirect:/login";
		}

		List<SystemConfig> configs = configRepo.findAll();

		if (configs.isEmpty()) {
			configRepo.save(new SystemConfig("website_title", "Love Connection", "Tiêu đề website"));
			configRepo.save(new SystemConfig("contact_email", "admin@loveconnection.com", "Email liên hệ"));
			configRepo.save(new SystemConfig("maintenance_mode", "OFF", "Chế độ bảo trì (ON/OFF)"));
			configs = configRepo.findAll();
		}

		model.addAttribute("configs", configs);
		return "admin/settings";
	}

	// 2. Lưu cài đặt
	@PostMapping("/settings/save")
	public String saveSettings(@RequestParam("keys") String[] keys, @RequestParam("values") String[] values,
			RedirectAttributes redirectAttributes, HttpSession session) {
		// --- BẢO MẬT ---
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("ADMIN")) {
			return "redirect:/login";
		}

		for (int i = 0; i < keys.length; i++) {
			SystemConfig config = configRepo.findByConfigKey(keys[i]);
			if (config != null) {
				config.setConfigValue(values[i]);
				configRepo.save(config);
			}
		}
		redirectAttributes.addFlashAttribute("success", "Cập nhật cấu hình thành công!");
		return "redirect:/admin/settings";
	}
}