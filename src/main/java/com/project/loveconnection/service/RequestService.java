package com.project.loveconnection.service;

import com.project.loveconnection.entity.Request;
import com.project.loveconnection.entity.User;
import com.project.loveconnection.repository.RequestRepository;
import com.project.loveconnection.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class RequestService {

	@Autowired
	private RequestRepository requestRepository;

	@Autowired
	private UserRepository userRepository;

	public List<Request> getAllRequests() {
		return requestRepository.findAll();
	}

	public Request findById(Long id) {
		return requestRepository.findById(id).orElse(null);
	}

	public List<Request> searchRequestsListForAdmin(String keyword, String status) {
		return requestRepository.searchRequestsList(keyword, status);
	}

	// --- HÀM CHO OPERATOR DASHBOARD ---
	public Page<Request> searchRequests(String keyword, String status, int page, int size) {
		if (keyword != null && keyword.trim().isEmpty())
			keyword = null;
		if (status != null && status.trim().isEmpty())
			status = null;

		// Sort theo ngày tạo mới nhất
		Pageable pageable = PageRequest.of(page - 1, size, Sort.by("createdAt").descending());
		return requestRepository.searchRequests(keyword, status, pageable);
	}

	@Transactional
	public Request save(Request request) {
		if (request.getRequestId() == null && request.getCreatedAt() == null) {
			request.setCreatedAt(LocalDateTime.now());
		}
		if (request.getRequestId() != null) {
			request.setUpdatedAt(LocalDateTime.now());
		}
		return requestRepository.save(request);
	}

	@Transactional
	public void delete(Long id) {
		if (requestRepository.existsById(id)) {
			requestRepository.deleteById(id);
		}
	}

	// --- CÁC HÀM VOLUNTEER  ---
	public Map<String, Long> getVolunteerStats(Long volunteerId) {
		User volunteer = userRepository.findById(volunteerId).orElse(null);
		Map<String, Long> stats = new HashMap<>(); // kq trả về dạng json
		if (volunteer == null)
			return stats;

		stats.put("NEW", requestRepository.countByStatus("NEW"));
		stats.put("ACTIVE",
				requestRepository.countByVolunteerAndStatusIn(volunteer, Arrays.asList("ASSIGNED", "PROCESSING")));
		stats.put("DONE", requestRepository.countByVolunteerAndStatus(volunteer, "DONE"));
		return stats;
	}

	public List<Request> getRequestsByStatus(String status) {
		return requestRepository.findByStatusOrderByCreatedAtDesc(status);
	}

	public List<Request> getTasksByVolunteerAndStatus(Long volunteerId, String... statuses) {
		User volunteer = userRepository.findById(volunteerId).orElse(null);
		if (volunteer == null)
			return new ArrayList<>();

		if (statuses.length == 1) {
			return requestRepository.findByVolunteerAndStatusOrderByUpdatedAtDesc(volunteer, statuses[0]);
		} else {
			return requestRepository.findByVolunteerAndStatusInOrderByUpdatedAtDesc(volunteer, Arrays.asList(statuses));
		}
	}

	public List<Request> getTop10NewRequests() {
		return requestRepository.findTop10ByStatusOrderByCreatedAtDesc("NEW");
	}

	@Transactional(rollbackFor = Exception.class)
	public Request volunteerAcceptRequest(Long requestId, Long volunteerId) throws Exception {
		Request request = requestRepository.findById(requestId)
				.orElseThrow(() -> new Exception("Yêu cầu không tồn tại"));
		if (!"NEW".equals(request.getStatus()))
			throw new Exception("Yêu cầu không khả dụng.");

		User volunteer = userRepository.findById(volunteerId).orElseThrow(() -> new Exception("Lỗi user volunteer."));

		request.setVolunteer(volunteer);
		request.setStatus("PROCESSING");
		request.setUpdatedAt(LocalDateTime.now());
		return requestRepository.save(request);
	}

	@Transactional(rollbackFor = Exception.class)
	public void volunteerCompleteRequest(Long requestId, Long volunteerId) throws Exception {
		Request request = requestRepository.findById(requestId)
				.orElseThrow(() -> new Exception("Yêu cầu không tồn tại"));
		if (request.getVolunteer() == null || !request.getVolunteer().getUserId().equals(volunteerId)) {
			throw new Exception("Không có quyền.");
		}
		request.setStatus("DONE");
		request.setUpdatedAt(LocalDateTime.now());
		requestRepository.save(request);
	}

	public Map<String, Object> getWeeklyDoneStats(Long volunteerId) {
		User volunteer = userRepository.findById(volunteerId).orElse(null);
		LocalDate today = LocalDate.now();
		LocalDate sevenDaysAgo = today.minusDays(6);
		List<Request> doneRequests = (volunteer != null)
				? requestRepository.findByVolunteerAndStatusAndUpdatedAtBetween(
						volunteer, "DONE", sevenDaysAgo.atStartOfDay(), today.atTime(23, 59, 59))
				: new ArrayList<>();

		List<String> labels = new ArrayList<>();
		List<Integer> data = new ArrayList<>();
		for (int i = 0; i < 7; i++) {
			LocalDate date = sevenDaysAgo.plusDays(i);
			labels.add(String.format("%02d/%02d", date.getDayOfMonth(), date.getMonthValue()));
			long count = doneRequests.stream().filter(r -> r.getUpdatedAt().toLocalDate().isEqual(date)).count();
			data.add((int) count);
		}
		Map<String, Object> result = new HashMap<>();
		result.put("labels", labels);
		result.put("data", data);
		return result;
	}
}