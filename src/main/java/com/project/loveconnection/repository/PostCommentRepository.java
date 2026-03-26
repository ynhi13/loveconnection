package com.project.loveconnection.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.project.loveconnection.entity.PostComment;

public interface PostCommentRepository extends JpaRepository<PostComment, Long> {
}