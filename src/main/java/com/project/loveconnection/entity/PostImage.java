package com.project.loveconnection.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "post_images")
public class PostImage {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private String imageUrl; 

	@ManyToOne
	@JoinColumn(name = "post_id")
	private Post post;

	public PostImage() {
	}

	public PostImage(String imageUrl, Post post) {
		this.imageUrl = imageUrl;
		this.post = post;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public String getImageUrl() {
		return imageUrl;
	}

	public void setImageUrl(String imageUrl) {
		this.imageUrl = imageUrl;
	}

	public Post getPost() {
		return post;
	}

	public void setPost(Post post) {
		this.post = post;
	}
}