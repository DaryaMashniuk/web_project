package com.example.photogallery.repository;

import com.example.photogallery.entity.Album;
import org.springframework.data.jpa.repository.JpaRepository;
public interface AlbumRepository extends JpaRepository<Album, Long> {}