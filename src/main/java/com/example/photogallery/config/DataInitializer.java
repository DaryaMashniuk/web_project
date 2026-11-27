package com.example.photogallery.config;

import com.example.photogallery.entity.*;
import com.example.photogallery.repository.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

@Component
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final AlbumRepository albumRepository;
    private final PhotoRepository photoRepository;
    private final CommentRepository commentRepository;
    private final PermissionRepository permissionRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(UserRepository userRepository,
                           AlbumRepository albumRepository,
                           PhotoRepository photoRepository,
                           CommentRepository commentRepository,
                           PermissionRepository permissionRepository,
                           PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.albumRepository = albumRepository;
        this.photoRepository = photoRepository;
        this.commentRepository = commentRepository;
        this.permissionRepository = permissionRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (photoRepository.count() > 0) return;

        // Создаем пользователей через Builder
        User author1 = userRepository.save(User.builder()
                .username("nature_lover")
                .password(passwordEncoder.encode("pass123"))
                .avatarUrl("https://images.unsplash.com/photo-1535713875002-d1d0cf377fde")
                .roles(Set.of("ROLE_USER"))
                .build());

        User author2 = userRepository.save(User.builder()
                .username("urban_explorer")
                .password(passwordEncoder.encode("pass123"))
                .avatarUrl("https://images.unsplash.com/photo-1570295999919-56ceb5ecca61")
                .roles(Set.of("ROLE_USER"))
                .build());

        // Создаем альбомы через Builder
        Album albumNature = albumRepository.save(Album.builder()
                .name("Природа и Горы")
                .description("Красивые пейзажи")
                .ownerId(author1.getId())
                .build());

        Album albumCities = albumRepository.save(Album.builder()
                .name("Улицы Мира")
                .description("Архитектура и люди")
                .ownerId(author2.getId())
                .build());

        List<String[]> photoData = List.of(
                new String[]{"Закат в горах", "https://images.unsplash.com/photo-1506744038136-46273834b3fb", "nature,mountains"},
                new String[]{"Туманное утро", "https://images.unsplash.com/photo-1469474968028-56623f02e42e", "nature,forest"},
                new String[]{"Осенний лес", "https://images.unsplash.com/photo-1441974231531-c6227db76b6e", "autumn,trees"},
                new String[]{"Северное сияние", "https://images.unsplash.com/photo-1531366936337-7c912a4589a7", "aurora,night"},
                new String[]{"Морской прибой", "https://images.unsplash.com/photo-1507525428034-b723cf961d3e", "ocean,beach"},
                new String[]{"Небоскребы ночью", "https://images.unsplash.com/photo-1477959858617-67f30bc75b82", "city,architecture"},
                new String[]{"Старый мост", "https://images.unsplash.com/photo-1513635269975-59663e0ac1ad", "city,bridge"},
                new String[]{"Капли дождя", "https://images.unsplash.com/photo-1515694346937-94d85e41e6f0", "macro,water"}
        );

        for (int i = 0; i < 32; i++) {
            String[] sample = photoData.get(i % photoData.size());
            Long uploaderId = (i % 2 == 0) ? author1.getId() : author2.getId();
            Long albumId = (i % 2 == 0) ? albumNature.getId() : albumCities.getId();
            String authorName = (i % 2 == 0) ? "nature_lover" : "urban_explorer";

            // Создаем Photo через Builder
            Photo p = Photo.builder()
                    .title(sample[0] + " #" + (i + 1))
                    .description("Красивый снимок " + sample[0])
                    .author(authorName)
                    .imageUrl(sample[1])
                    .uploadedById(uploaderId)
                    .albumId(albumId)
                    .width(1920)
                    .height(1080 + (i * 10))
                    .tags(List.of(sample[2].split(",")))
                    .build();

            Photo saved = photoRepository.save(p);

            // Комментарии через Builder
            commentRepository.save(Comment.builder()
                    .text("Отличный кадр!")
                    .author(author2)
                    .photoId(saved.getId())
                    .build());

            if (i % 2 == 0) {
                commentRepository.save(Comment.builder()
                        .text("Какие настройки диафрагмы?")
                        .author(author1)
                        .photoId(saved.getId())
                        .build());
            }
            permissionRepository.save(Permission.builder()
                    .photoId(saved.getId())
                    .userId(uploaderId)
                    .level(PermissionLevel.ADMIN)
                    .build());

            permissionRepository.save(Permission.builder()
                    .photoId(saved.getId())
                    .userId((i % 2 == 0) ? author2.getId() : author1.getId())
                    .level(PermissionLevel.READ)
                    .build());        }

        System.out.println(">>> База данных успешно заполнена 32 фотографиями и связями для GraphQL!");
    }
}