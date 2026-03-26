package com.project.loveconnection.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import com.project.loveconnection.entity.PostLike;
import com.project.loveconnection.entity.Post;
import com.project.loveconnection.entity.User;

public interface PostLikeRepository extends JpaRepository<PostLike, Long> {
	
	Optional<PostLike> findByPostAndUser(Post post, User user);
}