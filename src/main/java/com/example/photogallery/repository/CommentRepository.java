package com.example.photogallery.repository;

import com.example.photogallery.entity.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface CommentRepository extends JpaRepository<Comment, Long> {
    List<Comment> findByPhotoIdIn(List<Long> photoIds);
    List<Comment> findByPhotoId(Long photoId);
    int countByPhotoId(Long photoId);
}