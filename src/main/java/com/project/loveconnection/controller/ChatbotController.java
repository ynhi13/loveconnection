package com.project.loveconnection.controller;

import com.project.loveconnection.entity.Request;
import com.project.loveconnection.repository.BeneficiaryRepository;
import com.project.loveconnection.repository.PostRepository;
import com.project.loveconnection.repository.RequestRepository;
import com.project.loveconnection.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/chatbot")
public class ChatbotController {

	@Autowired
	private RequestRepository requestRepo;

	@Autowired
	private UserRepository userRepo;

	@Autowired
	private BeneficiaryRepository beneficiaryRepo;

	@Autowired
	private PostRepository postRepo;

	@PostMapping("/ask")
	public ResponseEntity<Map<String, String>> askQuestion(@RequestBody Map<String, String> payload) {
		String question = payload.get("question");
		String answer = generateAnswer(question);

		Map<String, String> response = new HashMap<>();
		response.put("answer", answer);

		// Giả lập độ trễ nhỏ 
		try {
			Thread.sleep(300);
		} catch (InterruptedException e) {
		}

		return ResponseEntity.ok(response);
	}

	// 2. Logic xử lý câu hỏi dựa trên từ khóa và Repository
	private String generateAnswer(String question) {
		if (question == null || question.trim().isEmpty()) {
			return "Bạn hãy nhập câu hỏi nhé! Ví dụ: 'Hôm nay có bao nhiêu yêu cầu?'";
		}

		String lowerQ = question.toLowerCase();

		// --- NHÓM 1: THỐNG KÊ YÊU CẦU (REQUESTS) ---

		// Hỏi: "Hôm nay có bao nhiêu yêu cầu?"
		if (lowerQ.contains("hôm nay")
				&& (lowerQ.contains("yêu cầu") || lowerQ.contains("request") || lowerQ.contains("việc"))) {
			LocalDateTime startOfDay = LocalDateTime.of(LocalDate.now(), LocalTime.MIN);
			
			List<Request> todayRequests = requestRepo.findByCreatedAtAfter(startOfDay);
			int count = todayRequests.size();

			if (count == 0) {
				return "Hôm nay chưa có yêu cầu hỗ trợ nào mới được tạo.";
			} else {
				return "Hôm nay hệ thống đã tiếp nhận **" + count + "** yêu cầu mới. Hãy kiểm tra ngay nhé!";
			}
		}

		// Hỏi: "Có bao nhiêu việc mới?" / "Việc chưa xử lý"
		if (lowerQ.contains("mới") || lowerQ.contains("new") || lowerQ.contains("chưa xử lý")) {
			
			long newCount = requestRepo.countByStatus("NEW");
			return "Hiện tại đang có **" + newCount + "** yêu cầu ở trạng thái MỚI (NEW) đang chờ tiếp nhận.";
		}

		// Hỏi: "Đã hoàn thành bao nhiêu?"
		if (lowerQ.contains("hoàn thành") || lowerQ.contains("xong") || lowerQ.contains("done")) {
			long doneCount = requestRepo.countByStatus("DONE");
			return "Tuyệt vời! Cộng đồng chúng ta đã hoàn thành được **" + doneCount + "** yêu cầu hỗ trợ.";
		}

		// --- NHÓM 2: THỐNG KÊ NGƯỜI DÙNG ---

		// Hỏi: "Có bao nhiêu tình nguyện viên?"
		if (lowerQ.contains("tình nguyện viên") || lowerQ.contains("tnv") || lowerQ.contains("volunteer")) {
			
			long volCount = userRepo.countByRole("VOLUNTEER");
			return "Hệ thống hiện đang có **" + volCount + "** tình nguyện viên sẵn sàng hỗ trợ.";
		}

		// Hỏi: "Có bao nhiêu hoàn cảnh?" / "Người cần giúp"
		if (lowerQ.contains("hoàn cảnh") || lowerQ.contains("người cần giúp") || lowerQ.contains("beneficiary")) {
			
			long benCount = beneficiaryRepo.count();
			return "Hiện tại danh sách người cần hỗ trợ (Beneficiary) đang có **" + benCount + "** hồ sơ.";
		}

		// --- NHÓM 3: CHỨC NĂNG HỆ THỐNG ---

		if (lowerQ.contains("xin chào") || lowerQ.contains("hello") || lowerQ.contains("hi")) {
			return "Xin chào! Tôi là trợ lý ảo Love Connection. Tôi có thể giúp bạn tra cứu số liệu về: Yêu cầu, Tình nguyện viên, hoặc Hoàn cảnh khó khăn.";
		}

		if (lowerQ.contains("đăng bài") || lowerQ.contains("blog")) {
			long postCount = postRepo.count();
			return "Hiện đã có **" + postCount
					+ "** bài viết chia sẻ. Để đăng bài mới, bạn hãy vào mục 'Blog cộng đồng' nhé.";
		}

		if (lowerQ.contains("liên hệ") || lowerQ.contains("admin")) {
			return "Nếu gặp vấn đề kỹ thuật, vui lòng liên hệ Admin qua email: admin@loveconnection.com";
		}

		// --- Mặc định ---
		return "Xin lỗi, tôi chưa hiểu rõ câu hỏi. Bạn thử hỏi: 'Hôm nay có bao nhiêu yêu cầu?', 'Số lượng tình nguyện viên', hoặc 'Số việc đã hoàn thành' xem sao?";
	}
}