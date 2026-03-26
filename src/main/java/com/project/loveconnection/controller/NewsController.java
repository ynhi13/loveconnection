package com.project.loveconnection.controller;

import java.io.IOException;
import java.security.Principal;
import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import com.project.loveconnection.entity.Post;
import com.project.loveconnection.entity.User;
import com.project.loveconnection.service.PostService;
import com.project.loveconnection.service.UserService;

@Controller
@RequestMapping("/news")
public class NewsController {

	@Autowired
	private PostService postService;
	@Autowired
	private UserService userService;

	// 1. XEM TIN TỨC
	@GetMapping
	public String showNewsFeed(Model model, Principal principal) {
		if (principal != null) {
			User currentUser = userService.findByEmail(principal.getName());
			model.addAttribute("currentUser", currentUser);
		} else {
			model.addAttribute("currentUser", null);
		}

		model.addAttribute("posts", postService.getLatestActivePosts(10));
		return "news";
	}

	// 2. ĐĂNG BÀI
	@PostMapping("/create")
	public String createPost(@RequestParam("content") String content,
			@RequestParam(value = "imageFiles", required = false) MultipartFile[] imageFiles, // Mảng file
			Principal principal) throws IOException {

		if (principal == null)
			return "redirect:/login";

		User user = userService.findByEmail(principal.getName());

		Post post = new Post();
		post.setContent(content);
		post.setAuthor(user);
		post.setCreatedAt(LocalDateTime.now());
		post.setActive(true);

		postService.savePost(post, imageFiles);

		return "redirect:/news";
	}

	// 3. THẢ TIM
	@GetMapping("/like/{id}")
	public String likePost(@PathVariable Long id, Principal principal) {
		if (principal == null)
			return "redirect:/login";

		User user = userService.findByEmail(principal.getName());
		postService.toggleLike(id, user);
		return "redirect:/news";
	}

	// 4. BÌNH LUẬN
	@PostMapping("/comment")
	public String commentPost(@RequestParam("postId") Long postId, @RequestParam("content") String content,
			Principal principal) {
		if (principal == null)
			return "redirect:/login";

		User user = userService.findByEmail(principal.getName());
		postService.addComment(postId, content, user);
		return "redirect:/news";
	}

	// 5. XÓA BÀI
	@GetMapping("/delete/{id}")
	public String deletePost(@PathVariable Long id, Principal principal) {
		if (principal == null)
			return "redirect:/login";

		User user = userService.findByEmail(principal.getName());
		try {
			postService.deletePost(id, user);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "redirect:/news";
	}

	// 6. XÓA BÌNH LUẬN
	@GetMapping("/comment/delete/{id}")
	public String deleteComment(@PathVariable("id") Long commentId, Principal principal) {
		if (principal == null)
			return "redirect:/login";

		User user = userService.findByEmail(principal.getName());
		try {
			// Service sẽ kiểm tra: user là chủ comment hoặc chủ bài viết mới được xóa
			postService.deleteComment(commentId, user);
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "redirect:/news";
	}
}