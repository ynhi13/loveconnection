package com.project.loveconnection.controller;

import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.project.loveconnection.entity.Beneficiary;
import com.project.loveconnection.entity.BeneficiaryRequestDTO;
import com.project.loveconnection.entity.Request;
import com.project.loveconnection.service.BeneficiaryService;
import com.project.loveconnection.service.RequestService;
import com.project.loveconnection.service.UserService;

@Controller
public class HomeController {

	@Autowired
	private BeneficiaryService beneficiaryService;

	@Autowired
	private RequestService requestService;

	@Autowired
	private UserService userService;

	@GetMapping("/")
	public String landingPage(Model model) {
		model.addAttribute("beneficiaryRequestDTO", new BeneficiaryRequestDTO());
		return "landing";
	}

	// Trang Chiến dịch
	@GetMapping("/campaigns")
	public String campaigns() {
		return "campaigns";
	}

	// Trang Về chúng tôi
	@GetMapping("/about")
	public String about() {
		return "about";
	}

	// Hiển thị trang liên hệ
	@GetMapping("/contact")
	public String showContactPage() {
		return "contact"; 
	}

	// Xử lý khi bấm nút Gửi tin nhắn
	@PostMapping("/contact")
	public String submitContactForm(@RequestParam("fullName") String fullName, @RequestParam("email") String email,
			@RequestParam("phone") String phone, @RequestParam("subject") String subject,
			@RequestParam("message") String message, Model model) {

		try {
			// Gọi service gửi mail
			userService.sendContactEmail(fullName, email, phone, subject, message);

			// Gửi thông báo thành công ra View
			model.addAttribute("successMessage", "Cảm ơn bạn! Yêu cầu của bạn đã được gửi thành công.");

		} catch (Exception e) {
			// Gửi thông báo lỗi nếu có vấn đề (vd: lỗi mạng, lỗi mail server)
			model.addAttribute("errorMessage", "Có lỗi xảy ra khi gửi tin nhắn. Vui lòng thử lại sau!");
			e.printStackTrace();
		}

		return "contact";
	}

	// Trang tham gia tình nguyện
	@GetMapping("/join-volunteer")
	public String joinVolunteer() {
		return "join-volunteer";
	}

	// Trang điều khoản
	@GetMapping("/terms")
	public String terms() {
		return "terms";
	}

	// Trung tâm trợ giúp
	@GetMapping("/help-center")
	public String helpCenter() {
		return "help-center";
	}

	// Tin tức
//    @GetMapping("/news")
//    public String news() {
//        return "news"; // Trỏ đến file templates/news.html
//    }

	// Chính sách bảo mật
	@GetMapping("/policy")
	public String policy() {
		return "policy";
	}

	@PostMapping("/public/request/submit")
	public String submitPublicRequest(@ModelAttribute BeneficiaryRequestDTO dto) {
		try {
			// 1. Kiểm tra Người dân (Beneficiary) dựa vào SĐT
			Beneficiary beneficiary = beneficiaryService.findByPhone(dto.getPhone());

			if (beneficiary == null) {
				// == TẠO NGƯỜI MỚI ==
				beneficiary = new Beneficiary();
				beneficiary.setFullName(dto.getFullName());
				beneficiary.setPhone(dto.getPhone());
				beneficiary.setAddress(dto.getAddress());
				beneficiary.setDob(dto.getDateOfBirth());

				beneficiary.setSituation(dto.getDescription());
				beneficiary.setStatus(true); // Active

				beneficiary = beneficiaryService.save(beneficiary);
			} else {
				// == NGƯỜI CŨ ==
				beneficiary.setAddress(dto.getAddress());
				beneficiaryService.save(beneficiary);
			}

			// 2. Tạo Request mới
			Request request = new Request();
			request.setTitle(dto.getTitle());

			// --- XỬ LÝ GỘP THÔNG TIN ---
			StringBuilder fullDescription = new StringBuilder();

			if (dto.getRequestType() != null) {
				fullDescription.append("[LOẠI HỖ TRỢ: ").append(dto.getRequestType()).append("] ");
			}
			if (dto.getUrgencyLevel() != null) {
				fullDescription.append("[MỨC ĐỘ: ").append(dto.getUrgencyLevel()).append("]\n");
			}
			fullDescription.append(dto.getDescription());

			request.setDescription(fullDescription.toString());

			request.setBeneficiary(beneficiary);
			request.setStatus("NEW"); 
			request.setCreatedAt(LocalDateTime.now());

			requestService.save(request);

			return "redirect:/?success=true#contact-form";

		} catch (Exception e) {
			e.printStackTrace();
			return "redirect:/?error=true#contact-form";
		}
	}
}