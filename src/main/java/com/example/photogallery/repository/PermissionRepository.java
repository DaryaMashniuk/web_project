// repository/PermissionRepository.java
package com.example.photogallery.repository;
import com.example.photogallery.entity.Permission;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface PermissionRepository extends JpaRepository<Permission, Long> {
    List<Permission> findByPhotoIdIn(List<Long> photoIds);
}