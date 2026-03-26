package com.project.loveconnection.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.project.loveconnection.entity.Post;
import com.project.loveconnection.entity.User;

public interface PostRepository extends JpaRepository<Post, Long> {
	
	@Query("SELECT p FROM Post p WHERE "
			+ "(:keyword IS NULL OR p.content LIKE %:keyword% OR p.author.fullName LIKE %:keyword%) "
			+ "AND (:active IS NULL OR p.isActive = :active)")
	Page<Post> searchPosts(@Param("keyword") String keyword, @Param("active") Boolean active, Pageable pageable);

	// Tìm bài viết của 1 người cụ thể, sắp xếp mới nhất lên đầu
	List<Post> findByAuthorOrderByCreatedAtDesc(User author);
}