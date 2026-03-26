package com.project.loveconnection.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import java.nio.file.Path;
import java.nio.file.Paths;

@Configuration
public class MvcConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        
        // =================================
        // 1. CẤU HÌNH CHO ẢNH BÀI VIẾT
        // =================================
    	
        exposeDirectory("uploads/posts", "/uploads/posts/**", registry);


        // ==================================
        // 2. CẤU HÌNH CHO AVATAR
        // ==================================
        
        exposeDirectory("uploads/avatars", "/images/avatars/**", registry);


        // ==================================
        // 3. CẤU HÌNH TÀI NGUYÊN TĨNH 
        // ==================================
        
        registry.addResourceHandler("/images/**")
                .addResourceLocations("classpath:/static/images/");
                
        registry.addResourceHandler("/css/**")
                .addResourceLocations("classpath:/static/css/");
                
        registry.addResourceHandler("/js/**")
                .addResourceLocations("classpath:/static/js/");
                
        registry.addResourceHandler("/static/**")
                .addResourceLocations("classpath:/static/");
    }

    /**
     * Hàm helper để map thư mục ngoài vào URL
     */
    private void exposeDirectory(String dirName, String pattern, ResourceHandlerRegistry registry) {
        Path uploadDir = Paths.get(dirName);
        
        String uploadPath = uploadDir.toUri().toString();

        registry.addResourceHandler(pattern)
                .addResourceLocations(uploadPath);
    }
}