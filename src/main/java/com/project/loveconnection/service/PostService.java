package com.project.loveconnection.service;

import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import com.project.loveconnection.entity.*;
import com.project.loveconnection.repository.*;

import jakarta.transaction.Transactional;

@Service
public class PostService {
	@Autowired
	private PostRepository postRepository;
	@Autowired
	private PostLikeRepository postLikeRepository;
	@Autowired
	private PostCommentRepository postCommentRepository;

	
	private final String UPLOAD_DIR = "uploads/posts/";

	// 1. Lấy danh sách bài viết
	public List<Post> getAllPosts() {
		return postRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
	}

	public List<Post> getAllActivePosts() {
		List<Post> allPosts = postRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
		// Dùng stream().filter(...) để lọc bỏ bài bị ẩn.
		return allPosts.stream().filter(Post::isActive).collect(Collectors.toList());
	}

	public Post findById(Long id) {
		return postRepository.findById(id).orElse(null);
	}

	// 2. Tạo hoặc Cập nhật bài viết
	public void savePost(Post post, MultipartFile[] files) throws IOException {

		Path uploadPath = Paths.get(UPLOAD_DIR);
		if (!Files.exists(uploadPath)) {
			Files.createDirectories(uploadPath);
		}

		if (files != null && files.length > 0) {
			for (MultipartFile file : files) {
				if (file.isEmpty())
					continue;

				String originalFilename = StringUtils.cleanPath(file.getOriginalFilename());
				String fileName = System.currentTimeMillis() + "_" + originalFilename;

				// Lưu file vào thư mục static
				try (var inputStream = file.getInputStream()) {
					Files.copy(inputStream, uploadPath.resolve(fileName), StandardCopyOption.REPLACE_EXISTING);
				}

				// Lưu thông tin vào DB
				PostImage postImage = new PostImage();
				postImage.setImageUrl(fileName);
				post.addImage(postImage);
			}
		}

		postRepository.save(post);
	}

	// 3. Xử lý Like
	public void toggleLike(Long postId, User user) {
		Post post = postRepository.findById(postId).orElseThrow();
		Optional<PostLike> existingLike = postLikeRepository.findByPostAndUser(post, user);
		if (existingLike.isPresent()) {
			postLikeRepository.delete(existingLike.get());
		} else {
			PostLike newLike = new PostLike();
			newLike.setPost(post);
			newLike.setUser(user);
			postLikeRepository.save(newLike);
		}
	}

	// 4. Bình luận
	public void addComment(Long postId, String content, User user) {
		Post post = postRepository.findById(postId).orElseThrow();
		PostComment comment = new PostComment();
		comment.setContent(content);
		comment.setPost(post);
		comment.setUser(user);
		comment.setCreatedAt(LocalDateTime.now());
		postCommentRepository.save(comment);
	}

	// 5. Xóa bài viết
	public void deletePost(Long postId, User currentUser) throws Exception {
		Post post = postRepository.findById(postId).orElseThrow();

		boolean isAdmin = false;
		if (currentUser.getRole() != null) {
			// Nếu role là String:
			isAdmin = currentUser.getRole().toString().equalsIgnoreCase("ADMIN")
					|| currentUser.getRole().toString().equalsIgnoreCase("ROLE_ADMIN");
			// Nếu role là Object: 
					//currentUser.getRole().getName().equals("ADMIN")
		}

		boolean isOwner = post.getAuthor().getUserId().equals(currentUser.getUserId());

		if (isAdmin || isOwner) {
			postRepository.delete(post);
		} else {
			throw new Exception("Bạn không có quyền xóa bài viết này.");
		}
	}

	// 6. Đổi trạng thái bài viết
	public void togglePostStatus(Long postId) {
		Post post = postRepository.findById(postId).orElseThrow(() -> new RuntimeException("Post not found"));
		post.setActive(!post.isActive());
		postRepository.save(post);
	}

	// 7. Đếm số bài viết mới trong ngày
	public long countPostsToday() {
		List<Post> allPosts = postRepository.findAll();
		return allPosts.stream().filter(post -> post.getCreatedAt().toLocalDate().equals(LocalDate.now())).count();
	}

	// Lấy bài viết active
	public List<Post> getLatestActivePosts(int limit) {
		List<Post> allPosts = postRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
		return allPosts.stream().filter(Post::isActive).limit(limit).collect(Collectors.toList());
	}

	// 8. Xóa bình luận
	public void deleteComment(Long commentId, User currentUser) throws Exception {
		PostComment comment = postCommentRepository.findById(commentId)
				.orElseThrow(() -> new Exception("Bình luận không tồn tại"));

		boolean isAuthor = comment.getUser().getUserId().equals(currentUser.getUserId());
		boolean isPostOwner = comment.getPost().getAuthor().getUserId().equals(currentUser.getUserId());

		boolean isAdmin = false;
		if (currentUser.getRole() != null) {
			isAdmin = currentUser.getRole().toString().equalsIgnoreCase("ADMIN");
		}

		if (isAuthor || isPostOwner || isAdmin) {
			postCommentRepository.delete(comment);
		} else {
			throw new Exception("Bạn không có quyền xóa bình luận này.");
		}
	}

	public Page<Post> searchPosts(String keyword, Boolean active, int pageNo, int pageSize) {
		// Tạo Pageable, sắp xếp ngày mới nhất lên đầu
		Pageable pageable = PageRequest.of(pageNo - 1, pageSize, Sort.by("createdAt").descending());
		return postRepository.searchPosts(keyword, active, pageable);
	}

	// 9. Lấy danh sách bài viết theo tác giả 
	public List<Post> getPostsByAuthor(User author) {
		
		return postRepository.findByAuthorOrderByCreatedAtDesc(author);
	}

	@Transactional // Xóa trong DB thành công
	public void deletePostImages(Post post) {
		// 1. (Tùy chọn) Xóa file ảnh vật lý trong thư mục uploads nếu muốn tiết kiệm
		// dung lượng ổ cứng
		/*
		 * List<PostImage> images = post.getImages(); if (images != null) { for
		 * (PostImage img : images) { // Code xóa file trên ổ cứng dựa vào
		 * img.getImageUrl() // FileUtils.delete(img.getImageUrl()); } }
		 */

		// Cấu hình Entity có orphanRemoval = true
		if (post.getImages() != null) {
			post.getImages().clear();
		}
	}
}