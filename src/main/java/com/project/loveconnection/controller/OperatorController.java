package com.project.loveconnection.controller;

import com.project.loveconnection.entity.Beneficiary;
import com.project.loveconnection.entity.BeneficiaryRequestDTO;
import com.project.loveconnection.entity.Post;
import com.project.loveconnection.entity.Request;
import com.project.loveconnection.entity.User;
import com.project.loveconnection.repository.BeneficiaryRepository;
import com.project.loveconnection.repository.RequestRepository;
import com.project.loveconnection.repository.UserRepository;
import com.project.loveconnection.service.BeneficiaryService;
import com.project.loveconnection.service.NotificationService;
import com.project.loveconnection.service.PostService;
import com.project.loveconnection.service.RequestService;
import com.project.loveconnection.service.UserService;

import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/operator")
public class OperatorController {

	@Autowired
	private BeneficiaryRepository beneficiaryRepo;
	@Autowired
	private RequestRepository requestRepo;
	@Autowired
	private UserRepository userRepo;
	@Autowired
	private UserService userService;
	@Autowired
	private BeneficiaryService beneficiaryService;
	@Autowired
	private RequestService requestService;
	@Autowired
	private NotificationService notificationService;
	@Autowired
	private PostService postService;

	// --- GLOBAL ATTRIBUTES ---
	@ModelAttribute
	public void addGlobalAttributes(Model model, HttpSession session) {
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser != null) {
			model.addAttribute("myInfo", currentUser);
		}
	}

	// =======================================
	// PHẦN 1: DASHBOARD
	// =======================================
	@GetMapping("/dashboard")
	public String showDashboard(@RequestParam(required = false) String keyword,
			@RequestParam(required = false) String status, HttpSession session, Model model) {

		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !currentUser.getRole().equals("OPERATOR")) {
			return "redirect:/login";
		}
		model.addAttribute("activePage", "dashboard");

		// Thống kê
		long countAllRequests = requestRepo.count();
		model.addAttribute("statTotalRequests", countAllRequests);
		model.addAttribute("statTotalOperators", userRepo.countByRole("OPERATOR"));
		model.addAttribute("statTotalVolunteers", userRepo.countByRole("VOLUNTEER"));
		model.addAttribute("statTotalBeneficiaries", beneficiaryRepo.count());

		model.addAttribute("countNew", requestRepo.countByStatus("NEW"));
		model.addAttribute("countProcessing",
				requestRepo.countByStatus("PROCESSING") + requestRepo.countByStatus("ASSIGNED"));
		model.addAttribute("countDone", requestRepo.countByStatus("DONE"));
		model.addAttribute("totalRequests", countAllRequests);

		Page<Request> pageResult = requestService.searchRequests(keyword, status, 1, 10);
		model.addAttribute("requestList", pageResult.getContent());

		model.addAttribute("keyword", keyword);
		model.addAttribute("status", status);

		prepareChartData(model);
		return "operator/dashboard";
	}

	// ==========================================
	// PHẦN 2: QUẢN LÝ BENEFICIARY (NGƯỜI DÂN)
	// ==========================================
	@GetMapping("/beneficiaries")
	public String listBeneficiaries(@RequestParam(value = "keyword", required = false) String keyword,
			@RequestParam(value = "status", required = false) Boolean status,
			@RequestParam(value = "page", defaultValue = "1") int page, Model model) {

		model.addAttribute("activePage", "beneficiaries");

		// 1. Cấu hình số dòng trên 1 trang
		int pageSize = 10;

		// 2. Gọi Service lấy Page
		Page<Beneficiary> pageResult = beneficiaryService.getBeneficiaries(keyword, status, page, pageSize);

		// 3. Đổ dữ liệu ra View
		model.addAttribute("beneficiaries", pageResult.getContent()); 
		model.addAttribute("pageData", pageResult); 

		// 4. Giữ lại giá trị lọc để View hiển thị lại
		model.addAttribute("keyword", keyword);
		model.addAttribute("status", status);

		return "operator/beneficiaries";
	}

	@GetMapping("/beneficiaries/create")
	public String showCreateForm(Model model) {
		model.addAttribute("activePage", "beneficiaries");
		model.addAttribute("beneficiary", new Beneficiary());
		return "operator/beneficiary-form";
	}

	@GetMapping("/beneficiaries/edit/{id}")
	public String showEditForm(@PathVariable("id") Long id, Model model) {
		model.addAttribute("activePage", "beneficiaries");
		Beneficiary beneficiary = beneficiaryService.findById(id);
		if (beneficiary == null)
			return "redirect:/operator/beneficiaries?error=NotFound";
		model.addAttribute("beneficiary", beneficiary);
		return "operator/beneficiary-form";
	}

	@PostMapping("/beneficiaries/save")
	public String saveBeneficiaryFull(@ModelAttribute("beneficiary") Beneficiary beneficiary,
			RedirectAttributes redirectAttributes, 
			Model model) {
		
		model.addAttribute("activePage", "beneficiaries");
		try {
			String phoneInput = beneficiary.getPhone() != null ? beneficiary.getPhone().trim() : "";
			String phoneRegex = "^0\\d{9}$";

			if (!phoneInput.isEmpty() && !phoneInput.matches(phoneRegex)) {
				model.addAttribute("error", "Số điện thoại không hợp lệ! (Phải có 10 số và bắt đầu bằng 0)");
				// Trả về lại trang form để nhập lại, không redirect
				return "operator/beneficiary-form"; 
			}
			beneficiary.setPhone(phoneInput);
			
			if (beneficiary.getId() == null && beneficiary.isStatus()) {
				beneficiary.setStatus(true);
			}
			beneficiaryService.save(beneficiary);
			redirectAttributes.addFlashAttribute("success", "Lưu hồ sơ thành công!");
		} catch (Exception e) {
			redirectAttributes.addFlashAttribute("error", "Lỗi: " + e.getMessage());
			model.addAttribute("beneficiary", beneficiary);// Giữ lại dữ liệu đã nhập
			return "operator/beneficiary-form";
		}
		return "redirect:/operator/beneficiaries";
	}

	@GetMapping("/beneficiaries/detail/{id}")
	public String viewBeneficiaryDetail(@PathVariable("id") Long id, Model model) {
		model.addAttribute("activePage", "beneficiaries");

		Beneficiary beneficiary = beneficiaryService.findById(id);
		if (beneficiary == null) {
			return "redirect:/operator/beneficiaries?error=NotFound";
		}

		model.addAttribute("beneficiary", beneficiary);
		return "operator/beneficiary-detail";
	}

	// ==========================================
	// PHẦN 3: QUẢN LÝ YÊU CẦU (REQUESTS)
	// ==========================================
	@GetMapping("/requests")
	public String listRequests(@RequestParam(value = "keyword", required = false) String keyword,
			@RequestParam(value = "status", required = false) String status,
			@RequestParam(value = "page", defaultValue = "1") int page, 
			Model model) {

		model.addAttribute("activePage", "requests");

		// 1. Cấu hình phân trang
		int pageSize = 10;

		// 2. Gọi Service lấy Page
		Page<Request> pageResult = requestService.searchRequests(keyword, status, page, pageSize);

		// 3. Đổ dữ liệu ra View
		model.addAttribute("requests", pageResult.getContent()); 
		model.addAttribute("pageData", pageResult); 

		// 4. Giữ lại bộ lọc
		model.addAttribute("keyword", keyword);
		model.addAttribute("status", status);

		return "operator/requests";
	}

	@GetMapping("/requests/create")
	public String showCreateRequestForm(Model model) {
		model.addAttribute("activePage", "requests");
		Request request = new Request();
		request.setStatus("NEW");
		model.addAttribute("request", request);
		model.addAttribute("beneficiaries", beneficiaryService.searchBeneficiaries("", true));
		return "operator/request-form";
	}

	@GetMapping("/requests/edit/{id}")
	public String showEditRequestForm(@PathVariable("id") Long id, Model model) {
		model.addAttribute("activePage", "requests");
		Request request = requestService.findById(id);
		if (request == null)
			return "redirect:/operator/requests?error=NotFound";
		model.addAttribute("request", request);
		model.addAttribute("beneficiaries", beneficiaryService.getAllBeneficiaries());
		return "operator/request-form";
	}

	// HÀM SAVE REQUEST 
	@PostMapping("/requests/save")
	public String saveRequest(@ModelAttribute("request") Request request, BindingResult result, 
			@RequestParam(value = "beneficiary", required = false) Long beneficiaryId, Model model, 
			HttpSession session, RedirectAttributes redirectAttributes) {

		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !"OPERATOR".equals(currentUser.getRole())) {
			return "redirect:/login";
		}

		// --- KIỂM TRA LỖI BINDING ---
		if (result.hasErrors()) {
			model.addAttribute("beneficiaries", beneficiaryService.getAllBeneficiaries());
			model.addAttribute("error", "Dữ liệu nhập vào không hợp lệ.");
			return "operator/request-form";
		}

		try {
			boolean isNew = (request.getRequestId() == null);

			// Xử lý Beneficiary (Người dân)
			if (beneficiaryId != null) {
				Beneficiary b = beneficiaryService.findById(beneficiaryId);
				request.setBeneficiary(b);
			}

			if (isNew) {
				request.setOperator(currentUser);
				request.setCreatedAt(LocalDateTime.now());
				request.setStatus("NEW");
			} else {
				Request oldReq = requestService.findById(request.getRequestId());
				if (oldReq != null) {
					request.setOperator(oldReq.getOperator());
					request.setCreatedAt(oldReq.getCreatedAt());
					request.setStatus(oldReq.getStatus());
					if (request.getBeneficiary() == null)
						request.setBeneficiary(oldReq.getBeneficiary());
					if (request.getVolunteer() == null)
						request.setVolunteer(oldReq.getVolunteer());
				}
			}

			if (request.getBeneficiary() == null) {
				throw new Exception("Vui lòng chọn người dân (Beneficiary)!");
			}

			Request savedRequest = requestService.save(request);

			if (isNew) {
				notificationService.notifyNewRequestByOperator(savedRequest, currentUser);
			}

			redirectAttributes.addFlashAttribute("success", "Tạo yêu cầu thành công!");
			return "redirect:/operator/requests";

		} catch (Exception e) {
			e.printStackTrace();

			model.addAttribute("beneficiaries", beneficiaryService.getAllBeneficiaries());
			model.addAttribute("error", "Lỗi: " + e.getMessage());

			return "operator/request-form";
		}
	}

	@GetMapping("/requests/detail/{id}")
	public String viewRequestDetail(@PathVariable("id") Long id, Model model) {
		model.addAttribute("activePage", "requests");
		Request request = requestService.findById(id);
		if (request == null)
			return "redirect:/operator/requests?error=NotFound";
		model.addAttribute("request", request);
		return "operator/request-detail";
	}

	// ==========================================
	// PHẦN 4: LUỒNG TẠO YÊU CẦU (FLOW)
	// ==========================================
	@GetMapping("/create-request-flow")
	public String showCreateRequestFlowPage(Model model) {
		model.addAttribute("activePage", "create-request-flow");
		return "operator/create-request-flow";
	}

	@PostMapping("/create-request-flow/search")
	public String searchBeneficiaryFlow(@RequestParam("keyword") String keyword, Model model) {
		model.addAttribute("activePage", "create-request-flow");
		
		List<Beneficiary> list = beneficiaryService.searchBeneficiaries(keyword, null);

		if (list.isEmpty()) {
			model.addAttribute("error", "Không tìm thấy dữ liệu trùng khớp.");
			model.addAttribute("showCreateForm", true);

			BeneficiaryRequestDTO dto = new BeneficiaryRequestDTO();
			if (keyword.matches("\\d+")) {
				dto.setPhone(keyword);
			} else {
				dto.setFullName(keyword);
			}
			model.addAttribute("combinedForm", dto);
			model.addAttribute("keyword", keyword);
		} else {
			model.addAttribute("beneficiaryList", list);
			model.addAttribute("keyword", keyword);
		}
		return "operator/create-request-flow";
	}

	@GetMapping("/create-request-flow/select/{id}")
	public String selectBeneficiaryForRequest(@PathVariable("id") Long id, Model model) {
		model.addAttribute("activePage", "create-request-flow");
		Beneficiary ben = beneficiaryService.findById(id);
		if (ben != null) {
			model.addAttribute("foundBeneficiary", ben);
			Request newRequest = new Request();
			// Không set ID để nó hiểu là tạo mới
			newRequest.setBeneficiary(ben);
			model.addAttribute("request", newRequest);
		}
		return "operator/create-request-flow";
	}

	// Endpoint xử lý Form Gộp (Tạo người mới + Tạo request)
	@PostMapping("/create-request-flow/save-combined")
	public String saveCombined(@ModelAttribute("combinedForm") BeneficiaryRequestDTO dto,
			Model model, HttpSession session) {

		try {
			
			String phoneInput = dto.getPhone() != null ? dto.getPhone().trim() : "";
			String phoneRegex = "^0\\d{9}$";

			if (!phoneInput.matches(phoneRegex)) {
				// 1. Báo lỗi
				model.addAttribute("error", "Tạo thất bại. Vui lòng kiểm tra lại thông tin.");
				model.addAttribute("errorPhone", "Số điện thoại không hợp lệ (Phải có 10 số, bắt đầu bằng 0).");
				
				// 2. GIỮ LẠI FORM
				model.addAttribute("showCreateForm", true); 
				
				// Trả lại dữ liệu người dùng vừa nhập để họ không phải gõ lại
				model.addAttribute("combinedForm", dto); 
				
				// Trả về trang cũ ngay lập tức
				return "operator/create-request-flow";
			}
			dto.setPhone(phoneInput);

			// 1. Tạo đối tượng Beneficiary từ DTO
			Beneficiary newBen = new Beneficiary();
			newBen.setFullName(dto.getFullName());
			newBen.setPhone(dto.getPhone());
			newBen.setAddress(dto.getAddress());
			newBen.setSituation(dto.getSituation());
			newBen.setStatus(true);

			// 2. Lưu Beneficiary và LẤY VỀ ĐỐI TƯỢNG ĐÃ CÓ ID
			Beneficiary savedBen = beneficiaryService.save(newBen);

			// 3. Tạo Request
			Request newReq = new Request();
			newReq.setTitle(dto.getTitle());
			newReq.setDescription(dto.getDescription());

			// Gán người dân vừa tạo (đã có ID) vào yêu cầu
			newReq.setBeneficiary(savedBen);

			newReq.setStatus("NEW");
			newReq.setCreatedAt(LocalDateTime.now());

			// Lấy người đang login (Operator)
			User currentUser = (User) session.getAttribute("currentUser");
			if (currentUser != null) {
				newReq.setOperator(currentUser);
			}

			Request savedRequest = requestService.save(newReq);

			if (currentUser != null) {
				notificationService.notifyNewRequestByOperator(savedRequest, currentUser);
			}

			return "redirect:/operator/create-request-flow?created=true";

		} catch (Exception e) {
			e.printStackTrace();
			model.addAttribute("error", "Lỗi hệ thống: " + e.getMessage());
			model.addAttribute("showCreateForm", true);
			model.addAttribute("combinedForm", dto);
			return "redirect:/operator/create-request-flow";
		}
	}

	// ==========================================
	// PHẦN 6: CỘNG ĐỒNG (SOCIAL NETWORK)
	// ==========================================

	// 1. Xem danh sách bài viết
	@GetMapping("/community")
	public String showCommunity(HttpSession session, Model model) {
		User currentUser = (User) session.getAttribute("currentUser");
		// Kiểm tra quyền Operator
		if (currentUser == null || !"OPERATOR".equals(currentUser.getRole())) {
			return "redirect:/login";
		}

		model.addAttribute("activePage", "community");
		model.addAttribute("myInfo", currentUser);

		// Lấy danh sách bài viết 
		List<Post> posts = postService.getAllActivePosts();
		model.addAttribute("posts", posts);

		return "operator/community";
	}

	// 2. Đăng bài mới
	@PostMapping("/community/create")
	public String createPost(@RequestParam("content") String content,
			@RequestParam("imageFiles") MultipartFile[] imageFiles, 
			HttpSession session, RedirectAttributes redirectAttributes) {
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null)
			return "redirect:/login";

		try {
			// Kiểm tra xem có ảnh nào được upload không
			boolean hasImage = imageFiles != null && imageFiles.length > 0 && !imageFiles[0].isEmpty();

			if (content.trim().isEmpty() && !hasImage) {
				redirectAttributes.addFlashAttribute("errorMessage", "Nội dung hoặc hình ảnh không được để trống!");
				return "redirect:/operator/community";
			}

			Post post = new Post();
			post.setContent(content);
			post.setAuthor(currentUser);
			post.setCreatedAt(LocalDateTime.now());
			post.setActive(true);

			// Gọi service với mảng file
			postService.savePost(post, imageFiles);

			redirectAttributes.addFlashAttribute("successMessage", "Đăng bài thành công!");
		} catch (Exception e) {
			redirectAttributes.addFlashAttribute("errorMessage", "Lỗi đăng bài: " + e.getMessage());
		}
		return "redirect:/operator/community";
	}

	// 3. Like bài viết
	@PostMapping("/community/like/{id}")
	public String likePost(@PathVariable("id") Long id, HttpSession session) {
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null)
			return "redirect:/login";

		postService.toggleLike(id, currentUser);
		return "redirect:/operator/community";
	}

	// 4. Bình luận
	@PostMapping("/community/comment/{postId}")
	public String addComment(@PathVariable("postId") Long postId, @RequestParam("content") String content,
			HttpSession session) {
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null)
			return "redirect:/login";

		postService.addComment(postId, content, currentUser);
		return "redirect:/operator/community";
	}

	// 5. Xóa bài viết
	@GetMapping("/community/delete/{id}")
	public String deletePost(@PathVariable("id") Long id, HttpSession session, RedirectAttributes redirectAttributes) {
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null)
			return "redirect:/login";

		try {
			postService.deletePost(id, currentUser);
			redirectAttributes.addFlashAttribute("successMessage", "Đã xóa bài viết.");
		} catch (Exception e) {
			redirectAttributes.addFlashAttribute("errorMessage", "Lỗi: " + e.getMessage());
		}
		return "redirect:/operator/community";
	}

	// 6. Xử lý Update bài viết 
	@PostMapping("/community/update")
	public String updatePost(@RequestParam("id") Long id, @RequestParam("content") String content,
			@RequestParam(value = "imageFiles", required = false) MultipartFile[] imageFiles, HttpSession session,
			RedirectAttributes redirectAttributes) {
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null)
			return "redirect:/login";

		try {
			Post oldPost = postService.findById(id);

			// Check quyền: Chỉ tác giả mới được sửa
			if (oldPost != null && oldPost.getAuthor().getUserId().equals(currentUser.getUserId())) {
				oldPost.setContent(content);

				boolean hasNewImages = imageFiles != null && imageFiles.length > 0 && !imageFiles[0].isEmpty();

				if (hasNewImages) {
					// Nếu chọn ảnh mới -> Xóa sạch ảnh cũ
					postService.deletePostImages(oldPost);
				}

				// Lưu ảnh mới 
				postService.savePost(oldPost, imageFiles);

				redirectAttributes.addFlashAttribute("successMessage", "Đã cập nhật bài viết.");
			} else {
				redirectAttributes.addFlashAttribute("errorMessage", "Bạn không có quyền sửa bài này.");
			}
		} catch (Exception e) {
			redirectAttributes.addFlashAttribute("errorMessage", "Lỗi cập nhật: " + e.getMessage());
		}
		return "redirect:/operator/community";
	}

	// 7. Xóa bình luận
	@GetMapping("/community/comment/delete/{id}")
	public String deleteComment(@PathVariable("id") Long commentId, HttpSession session,
			RedirectAttributes redirectAttributes) {
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null)
			return "redirect:/login";

		try {
			postService.deleteComment(commentId, currentUser);
			// redirectAttributes.addFlashAttribute("successMessage", "Đã xóa bình luận.");
		} catch (Exception e) {
			redirectAttributes.addFlashAttribute("errorMessage", "Lỗi: " + e.getMessage());
		}
		return "redirect:/operator/community";
	}

	// 8. Xem trang cá nhân của người khác 
	@GetMapping("/community/profile/{userId}")
	public String showUserProfile(@PathVariable("userId") Long userId, HttpSession session, Model model) {
		User currentUser = (User) session.getAttribute("currentUser");
		if (currentUser == null || !"OPERATOR".equals(currentUser.getRole())) {
			return "redirect:/login";
		}

		// 1. Lấy thông tin người cần xem profile
		User targetUser = userService.findById(userId); 
		if (targetUser == null) {
			return "redirect:/operator/community";
		}

		// 2. Lấy danh sách bài viết CỦA USER ĐÓ
		List<Post> userPosts = postService.getPostsByAuthor(targetUser);

		model.addAttribute("targetUser", targetUser);
		model.addAttribute("posts", userPosts);
		model.addAttribute("myInfo", currentUser);
		model.addAttribute("activePage", "community"); 

		return "operator/profile"; 
	}

	// ==========================================
	// HÀM PHỤ TRỢ (Charts)
	// ==========================================
	private void prepareChartData(Model model) {
		LocalDateTime sevenDaysAgo = LocalDateTime.now().minusDays(6).withHour(0).withMinute(0);
		List<Request> recentRequests = requestRepo.findByCreatedAtAfter(sevenDaysAgo);

		List<String> labels = new ArrayList<>();
		List<Long> dataTotal = new ArrayList<>();
		List<Long> dataNew = new ArrayList<>();
		List<Long> dataProcessing = new ArrayList<>();
		List<Long> dataDone = new ArrayList<>();

		DateTimeFormatter dtf = DateTimeFormatter.ofPattern("dd/MM");

		for (int i = 0; i < 7; i++) {
			LocalDate date = LocalDate.now().minusDays(6 - i);
			labels.add(date.format(dtf));

			List<Request> reqsInDay = recentRequests.stream().filter(r -> r.getCreatedAt().toLocalDate().isEqual(date))
					.collect(Collectors.toList());

			dataTotal.add((long) reqsInDay.size());
			dataNew.add(reqsInDay.stream().filter(r -> "NEW".equals(r.getStatus())).count());
			dataProcessing.add(reqsInDay.stream()
					.filter(r -> "PROCESSING".equals(r.getStatus()) || "ASSIGNED".equals(r.getStatus())).count());
			dataDone.add(reqsInDay.stream().filter(r -> "DONE".equals(r.getStatus())).count());
		}

		model.addAttribute("chartLabels", labels);
		model.addAttribute("chartDataTotal", dataTotal);
		model.addAttribute("chartDataNew", dataNew);
		model.addAttribute("chartDataProcessing", dataProcessing);
		model.addAttribute("chartDataDone", dataDone);

		List<Request> allRequests = requestRepo.findAll();
		List<Map<String, Object>> heatmapData = new ArrayList<>();
		Map<String, Integer> freqMap = new HashMap<>();

		for (Request r : allRequests) {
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
	}
}