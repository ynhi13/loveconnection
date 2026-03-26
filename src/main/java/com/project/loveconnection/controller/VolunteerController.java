package com.project.loveconnection.controller;

import com.project.loveconnection.entity.Post;
import com.project.loveconnection.entity.Request;
import com.project.loveconnection.entity.User;
import com.project.loveconnection.repository.RequestRepository;
import com.project.loveconnection.repository.UserRepository;
import com.project.loveconnection.service.NotificationService;
import com.project.loveconnection.service.PostService;
import com.project.loveconnection.service.RequestService;
import com.project.loveconnection.service.UserService;

import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile; 
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Controller
@RequestMapping("/volunteer")
public class VolunteerController {

	@Autowired
	private RequestRepository requestRepo;
	@Autowired
	private RequestService requestService;
	@Autowired
	private UserRepository userRepo;
	@Autowired
	private NotificationService notificationService;
	@Autowired
	private UserService userService;
	@Autowired
	private PostService postService;

	// --- GLOBAL ATTRIBUTE ---
	@ModelAttribute
	public void addGlobalAttributes(Model model, HttpSession session) {
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser != null) {
			model.addAttribute("myInfo", currentUser);
		}
	}

	private User getLoggedInUser(HttpSession session) {
		User user = (User) session.getAttribute("currentUser");
		if (user == null || !"VOLUNTEER".equals(user.getRole())) {
			return null;
		}
		return user;
	}

	// ==========================================
	// 1. DASHBOARD (Cập nhật fix lỗi gọi hàm chart)
	// ==========================================
	@GetMapping("/dashboard")
	public String showDashboard(HttpSession session, Model model) {
		User currentUser = getLoggedInUser(session);
		if (currentUser == null)
			return "redirect:/login";

		model.addAttribute("activePage", "dashboard");

		long statNew = requestRepo.countByStatus("NEW");
		long statMyActive = requestRepo.countByVolunteerAndStatus(currentUser, "ASSIGNED");
		long statMyDone = requestRepo.countByVolunteerAndStatus(currentUser, "DONE");

		model.addAttribute("statNew", statNew);
		model.addAttribute("statMyActive", statMyActive);
		model.addAttribute("statMyDone", statMyDone);

		// Gọi hàm setupChartData bên dưới
		setupChartData(currentUser, model);

		List<Request> newRequests = requestRepo.findByStatusOrderByCreatedAtDesc("NEW");
		if (newRequests.size() > 5) {
			newRequests = newRequests.subList(0, 5);
		}
		model.addAttribute("recentRequests", newRequests);

		return "volunteer/dashboard";
	}

	// ==========================================
	// 2. DANH SÁCH VIỆC MỚI (AVAILABLE)
	// ==========================================

	@GetMapping("/available-requests")
	public String showAvailableRequests(@RequestParam(value = "keyword", required = false) String keyword,
			@RequestParam(value = "sort", required = false, defaultValue = "newest") String sortMode,
			@RequestParam(value = "page", defaultValue = "1") int page, HttpSession session, Model model) {

		if (getLoggedInUser(session) == null)
			return "redirect:/login";

		model.addAttribute("activePage", "available");

		// 1. Phân trang
		int pageSize = 6;

		// 2. Cấu hình sắp xếp
		Sort sortInfo = Sort.by("createdAt").descending(); // Mặc định mới nhất
		if ("oldest".equals(sortMode)) {
			sortInfo = Sort.by("createdAt").ascending();
		}

		// 3. Tạo đối tượng Pageable (Spring tính trang từ 0, Giao diện tính từ 1 -> nên phải trừ 1)
		Pageable pageable = PageRequest.of(page - 1, pageSize, sortInfo);

		Page<Request> pageResults;

		// 4. Gọi Repository
		if (keyword != null && !keyword.trim().isEmpty()) {
			pageResults = requestRepo.searchAvailableRequests(keyword.trim(), pageable);
		} else {
			pageResults = requestRepo.findByStatus("NEW", pageable);
		}

		// 5. Đổ dữ liệu ra View
		model.addAttribute("listRequests", pageResults.getContent()); 
		model.addAttribute("pageData", pageResults);

		// 6. Giữ lại các tham số lọc để khi chuyển trang không bị mất
		model.addAttribute("keyword", keyword);
		model.addAttribute("currentSort", sortMode);

		return "volunteer/available-requests";
	}

	// ==========================================
	// 3. VIỆC ĐANG LÀM (MY TASKS)
	// ==========================================

	@GetMapping("/my-tasks")
	public String showMyTasks(@RequestParam(value = "page", defaultValue = "1") int page, // 1. Nhận số trang
			HttpSession session, Model model) {

		User currentUser = checkLogin(session);
		if (currentUser == null)
			return "redirect:/login";

		model.addAttribute("activePage", "my-tasks");

		// 2. Phân trang: 10 phần tử/trang, Sắp xếp mới nhất lên đầu (createdAt DESC)
		int pageSize = 10;
		Pageable pageable = PageRequest.of(page - 1, pageSize, Sort.by("createdAt").descending());

		// 3. Gọi Repo lấy Page
		Page<Request> taskPage = requestRepo.findByVolunteerAndStatus(currentUser, "ASSIGNED", pageable);

		// 4. Đổ dữ liệu ra View
		model.addAttribute("myTasks", taskPage.getContent()); 
		model.addAttribute("pageData", taskPage); 

		return "volunteer/my-tasks";
	}

	// ==========================================
	// 4. LỊCH SỬ ĐÃ HOÀN THÀNH (HISTORY)
	// ==========================================

	@GetMapping("/history")
	public String showHistory(@RequestParam(value = "page", defaultValue = "1") int page, 
			HttpSession session, Model model) {

		User currentUser = checkLogin(session);
		if (currentUser == null)
			return "redirect:/login";

		model.addAttribute("activePage", "history");

		// 2. Phân trang, sắp xếp theo ngày hoàn thành (updatedAt) mới nhất
		int pageSize = 10;
		Pageable pageable = PageRequest.of(page - 1, pageSize, Sort.by("updatedAt").descending());

		// 3. Gọi Repo (Tái sử dụng hàm của My Tasks nhưng status là DONE)
		Page<Request> pageResults = requestRepo.findByVolunteerAndStatus(currentUser, "DONE", pageable);

		// 4. Đưa dữ liệu sang View
		model.addAttribute("historyList", pageResults.getContent()); 
		model.addAttribute("pageData", pageResults); 

		return "volunteer/history";
	}

	// ==========================
	// 5. CHI TIẾT CÔNG VIỆC 
	// ==========================

	@GetMapping("/request-detail/{id}")
	public String showRequestDetail(@PathVariable("id") Long id, HttpSession session, Model model) {
		User currentUser = checkLogin(session);
		if (currentUser == null)
			return "redirect:/login";
		Request request = requestService.findById(id);
		if (request == null)
			return "redirect:/volunteer/dashboard";
		// Logic phân quyền xem
		boolean isMyTask = request.getVolunteer() != null
				&& request.getVolunteer().getUserId().equals(currentUser.getUserId());
		boolean isNew = "NEW".equals(request.getStatus());
		if (isNew || isMyTask) {
			model.addAttribute("req", request);
			model.addAttribute("isMyTask", isMyTask);
			// Highlight menu tương ứng
			model.addAttribute("activePage", isMyTask ? "my-tasks" : "available");
			return "volunteer/request-detail";
		} else {
			return "redirect:/volunteer/dashboard?error=permission";
		}

	}

	// ==========================================
	// 6. ACTION: NHẬN VIỆC
	// ==========================================

	@PostMapping("/accept-request/{id}")
	public String acceptRequest(@PathVariable("id") Long id, HttpSession session,
			RedirectAttributes redirectAttributes) {
		User currentUser = getLoggedInUser(session);
		if (currentUser == null)
			return "redirect:/login";
		try {
			Request req = requestRepo.findById(id).orElse(null);
			// Check kỹ lại lần nữa xem còn NEW không
			if (req != null && "NEW".equals(req.getStatus())) {
				req.setStatus("ASSIGNED");
				req.setVolunteer(currentUser);
				req.setUpdatedAt(LocalDateTime.now());
				requestRepo.save(req);
				notificationService.notifyVolunteerAccepted(req, currentUser);
				redirectAttributes.addFlashAttribute("successMessage", "Đã nhận việc thành công!");
				return "redirect:/volunteer/my-tasks";
			} else {
				redirectAttributes.addFlashAttribute("errorMessage",
						"Rất tiếc, yêu cầu này vừa được người khác nhận hoặc không tồn tại.");
				return "redirect:/volunteer/available-requests";
			}
		} catch (Exception e) {
			e.printStackTrace();
			redirectAttributes.addFlashAttribute("errorMessage", "Lỗi hệ thống: " + e.getMessage());
			return "redirect:/volunteer/available-requests";
		}
	}

	// ==========================================
	// 7. ACTION: HOÀN THÀNH VIỆC
	// ==========================================

	@PostMapping("/complete-request/{id}")
	public String completeRequest(@PathVariable("id") Long id, HttpSession session,
			RedirectAttributes redirectAttributes) {
		User currentUser = getLoggedInUser(session);
		if (currentUser == null)
			return "redirect:/login";
		try {
			Request req = requestRepo.findById(id).orElse(null);
			// Check đúng là việc của mình đang làm không
			if (req != null && req.getVolunteer().getUserId().equals(currentUser.getUserId())) {
				req.setStatus("DONE");
				req.setUpdatedAt(LocalDateTime.now());
				requestRepo.save(req);
				notificationService.notifyVolunteerCompleted(req, currentUser);
				redirectAttributes.addFlashAttribute("successMessage",
						"Cảm ơn bạn! Công việc đã được ghi nhận hoàn thành.");
			} else {
				redirectAttributes.addFlashAttribute("errorMessage", "Bạn không có quyền cập nhật yêu cầu này.");
			}
		} catch (Exception e) {
			redirectAttributes.addFlashAttribute("errorMessage", "Lỗi: " + e.getMessage());
		}
		return "redirect:/volunteer/my-tasks";
	}

	// --- HELPER METHOD: Check Login ---

	private User checkLogin(HttpSession session) {
		User user = (User) session.getAttribute("currentUser");
		if (user != null && "VOLUNTEER".equals(user.getRole())) {
			return user;
		}
		return null;
	}

	// ==========================================
	// 8. BLOG CỘNG ĐỒNG
	// ==========================================

	// A. Xem danh sách bài viết
	@GetMapping("/blog")
	public String showBlog(HttpSession session, Model model) {
		User currentUser = getLoggedInUser(session);
		if (currentUser == null)
			return "redirect:/login";

		model.addAttribute("activePage", "blog");
		model.addAttribute("myInfo", currentUser);

		List<Post> posts = postService.getAllActivePosts();
		model.addAttribute("posts", posts);
		model.addAttribute("newPost", new Post());

		return "volunteer/blog";
	}

	// B. Đăng bài viết mới
	@PostMapping("/blog/create")
	public String createPost(@RequestParam("content") String content,
			@RequestParam("imageFiles") MultipartFile[] imageFiles, 
			HttpSession session, RedirectAttributes redirectAttributes) {

		User currentUser = getLoggedInUser(session);
		if (currentUser == null)
			return "redirect:/login";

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

				// Gọi hàm savePost 
				postService.savePost(post, imageFiles);
				redirectAttributes.addFlashAttribute("successMessage", "Đăng bài thành công!");
			}
		} catch (Exception e) {
			e.printStackTrace();
			redirectAttributes.addFlashAttribute("errorMessage", "Lỗi khi đăng bài: " + e.getMessage());
		}
		return "redirect:/volunteer/blog";
	}

	// C. Thả tim (Like)
	@PostMapping("/blog/like/{id}")
	public String likePost(@PathVariable("id") Long postId, HttpSession session) {
		User currentUser = getLoggedInUser(session);
		if (currentUser == null)
			return "redirect:/login";

		postService.toggleLike(postId, currentUser);

		return "redirect:/volunteer/blog";
	}

	// D. Bình luận
	@PostMapping("/blog/comment/{postId}")
	public String commentPost(@PathVariable("postId") Long postId, @RequestParam("content") String content,
			HttpSession session) {
		User currentUser = getLoggedInUser(session);
		if (currentUser == null)
			return "redirect:/login";

		// Gọi Service để lưu bình luận
		postService.addComment(postId, content, currentUser);

		return "redirect:/volunteer/blog";
	}

	// E. Xóa bài viết
	@GetMapping("/blog/delete/{id}")
	public String deletePost(@PathVariable("id") Long postId, HttpSession session,
			RedirectAttributes redirectAttributes) {
		User currentUser = getLoggedInUser(session);
		if (currentUser == null)
			return "redirect:/login";

		try {
			postService.deletePost(postId, currentUser);
			redirectAttributes.addFlashAttribute("successMessage", "Đã xóa bài viết.");
		} catch (Exception e) {
			redirectAttributes.addFlashAttribute("errorMessage", "Không thể xóa bài viết này.");
		}
		return "redirect:/volunteer/blog";
	}

	// F. Cập nhật bài viết
	@PostMapping("/blog/update")
	public String updatePost(@RequestParam("id") Long id, @RequestParam("content") String content,
			@RequestParam(value = "imageFiles", required = false) MultipartFile[] imageFiles, HttpSession session,
			RedirectAttributes redirectAttributes) {

		User currentUser = getLoggedInUser(session);
		if (currentUser == null)
			return "redirect:/login";

		try {
			Post oldPost = postService.findById(id);

			// Check quyền
			if (oldPost != null && oldPost.getAuthor().getUserId().equals(currentUser.getUserId())) {
				oldPost.setContent(content);

				boolean hasNewImages = imageFiles != null && imageFiles.length > 0 && !imageFiles[0].isEmpty();

				if (hasNewImages) {
					// Nếu có ảnh mới -> Xóa ảnh cũ 
					postService.deletePostImages(oldPost);
				}

				// Lưu thay đổi 
				postService.savePost(oldPost, imageFiles);

				redirectAttributes.addFlashAttribute("successMessage", "Đã cập nhật bài viết.");
			} else {
				redirectAttributes.addFlashAttribute("errorMessage", "Bạn không có quyền sửa bài viết này.");
			}
		} catch (Exception e) {
			e.printStackTrace();
			redirectAttributes.addFlashAttribute("errorMessage", "Lỗi cập nhật: " + e.getMessage());
		}
		return "redirect:/volunteer/blog";
	}

	// G. Xóa bình luận
	@GetMapping("/blog/comment/delete/{id}")
	public String deleteComment(@PathVariable("id") Long commentId, HttpSession session,
			RedirectAttributes redirectAttributes) {
		User currentUser = getLoggedInUser(session);
		if (currentUser == null)
			return "redirect:/login";

		try {
			postService.deleteComment(commentId, currentUser);
			// redirectAttributes.addFlashAttribute("successMessage", "Đã xóa bình luận.");
			
		} catch (Exception e) {
			redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
		}
		return "redirect:/volunteer/blog";
	}

	// H. Trang cá nhân (Profile)
	@GetMapping("/blog/profile/{userId}")
	public String showUserProfile(@PathVariable("userId") Long userId, HttpSession session, Model model) {
		User currentUser = getLoggedInUser(session);
		if (currentUser == null)
			return "redirect:/login";

		// 1. Tìm thông tin người dùng mục tiêu 
		User targetUser = userService.findById(userId);

		if (targetUser == null) {
			return "redirect:/volunteer/blog";
		}

		// 2. Lấy danh sách bài viết CHỈ của người này
		List<Post> posts = postService.getPostsByAuthor(targetUser);

		// 3. Xác định xem người đang xem có phải là chủ nhân trang này không
		boolean isOwner = currentUser.getUserId().equals(targetUser.getUserId());

		model.addAttribute("myInfo", currentUser);
		model.addAttribute("targetUser", targetUser); 
		model.addAttribute("posts", posts); 
		model.addAttribute("isOwner", isOwner); // Cờ đánh dấu để hiện/ẩn nút đăng bài
		model.addAttribute("activePage", "blog");

		return "volunteer/profile"; 
	}

	// --- HELPER METHOD: Setup Chart ---
	private void setupChartData(User currentUser, Model model) {
		LocalDate today = LocalDate.now();
		LocalDate sevenDaysAgo = today.minusDays(6);

		List<Request> allDone = requestRepo.findByVolunteerAndStatusOrderByCreatedAtDesc(currentUser, "DONE");

		List<String> weeklyLabels = new ArrayList<>();
		List<Integer> weeklyDoneCounts = new ArrayList<>();
		DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM");

		for (int i = 0; i < 7; i++) {
			LocalDate dateToCheck = sevenDaysAgo.plusDays(i);
			weeklyLabels.add(dateToCheck.format(formatter));

			long count = 0;
			if (allDone != null) {
				count = allDone.stream()
						.filter(r -> r.getUpdatedAt() != null && r.getUpdatedAt().toLocalDate().equals(dateToCheck))
						.count();
			}
			weeklyDoneCounts.add((int) count);
		}

		model.addAttribute("weeklyLabels", weeklyLabels);
		model.addAttribute("weeklyDoneCounts", weeklyDoneCounts);
	}
}