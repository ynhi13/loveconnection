package com.project.loveconnection.service;

import com.project.loveconnection.entity.Beneficiary;
import com.project.loveconnection.repository.BeneficiaryRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class BeneficiaryService {

	@Autowired
	private BeneficiaryRepository beneficiaryRepository;

	// Lấy danh sách tất cả người thụ hưởng
	public List<Beneficiary> getAllBeneficiaries() {
		return beneficiaryRepository.findAll();
	}

	// 1. Tìm kiếm và Phân trang
	public Page<Beneficiary> getBeneficiaries(String keyword, Boolean status, int page, int size) {
		Pageable pageable = PageRequest.of(page - 1, size, Sort.by("id").descending());
		
		return beneficiaryRepository.searchPage(keyword, status, pageable);
	}

	// 2. Tìm kiếm không phân trang
	public List<Beneficiary> searchBeneficiaries(String keyword, Boolean status) {
		
		return beneficiaryRepository.searchList(keyword, status);
	}

	// 3. Tìm theo ID 
	public Beneficiary findById(Long id) {
		return beneficiaryRepository.findById(id).orElse(null);
	}

	// 4. Lưu 
	public Beneficiary save(Beneficiary beneficiary) {
		return beneficiaryRepository.save(beneficiary);
	}

	// 5. Tìm kiếm theo số điện thoại
	public Beneficiary findByPhone(String phone) {
		
		return beneficiaryRepository.findByPhone(phone).orElse(null);
	}

	// 6. Khóa / Mở khóa 
	public void toggleStatus(Long id) {
		Optional<Beneficiary> opt = beneficiaryRepository.findById(id);
		if (opt.isPresent()) {
			Beneficiary b = opt.get();
			
			b.setStatus(!b.isStatus());
			beneficiaryRepository.save(b);
		} else {
			throw new RuntimeException("Không tìm thấy hồ sơ với ID: " + id);
		}
	}

	// 7. Xóa
	public void deleteBeneficiary(Long id) {
		beneficiaryRepository.deleteById(id);
	}
}