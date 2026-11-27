package com.example.photogallery.controller;

import com.example.photogallery.entity.*;
import com.example.photogallery.repository.*;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.graphql.data.method.annotation.*;
import org.springframework.stereotype.Controller;

import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Controller
@RequiredArgsConstructor
public class PhotoGraphQlController {

    private final PhotoRepository photoRepository;
    private final UserRepository userRepository;
    private final AlbumRepository albumRepository;
    private final CommentRepository commentRepository;
    private final PermissionRepository permissionRepository;

    // ==================== QUERIES ====================

    @QueryMapping
    public Optional<Photo> photo(@Argument Long id) {
        return photoRepository.findById(id);
    }

    @QueryMapping
    public List<Photo> photos(@Argument Map<String, Object> filter,
                              @Argument Map<String, Object> sort,
                              @Argument Integer limit,
                              @Argument Integer offset) {

        int lim = (limit != null && limit > 0) ? limit : 20;
        int off = (offset != null && offset >= 0) ? offset : 0;
        int page = off / lim;

        Specification<Photo> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (filter != null) {
                if (filter.containsKey("titleContains")) {
                    predicates.add(cb.like(cb.lower(root.get("title")), "%" + filter.get("titleContains").toString().toLowerCase() + "%"));
                }
                if (filter.containsKey("uploaderId")) {
                    predicates.add(cb.equal(root.get("uploadedById"), Long.valueOf(filter.get("uploaderId").toString())));
                }
                if (filter.containsKey("albumId")) {
                    predicates.add(cb.equal(root.get("albumId"), Long.valueOf(filter.get("albumId").toString())));
                }
                if (filter.containsKey("uploadedFrom")) {
                    OffsetDateTime from = OffsetDateTime.parse(filter.get("uploadedFrom").toString());
                    predicates.add(cb.greaterThanOrEqualTo(root.get("uploadedAt"), from.toLocalDateTime()));
                }
                if (filter.containsKey("uploadedTo")) {
                    OffsetDateTime to = OffsetDateTime.parse(filter.get("uploadedTo").toString());
                    predicates.add(cb.lessThanOrEqualTo(root.get("uploadedAt"), to.toLocalDateTime()));
                }
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        List<Sort.Order> orders = new ArrayList<>();
        if (sort != null) {
            String field = mapSortField(sort.get("field").toString());
            Sort.Direction dir = "DESC".equalsIgnoreCase(String.valueOf(sort.get("direction"))) ? Sort.Direction.DESC : Sort.Direction.ASC;
            orders.add(new Sort.Order(dir, field));

            if (sort.containsKey("secondaryField") && sort.get("secondaryField") != null) {
                String secField = mapSortField(sort.get("secondaryField").toString());
                Sort.Direction secDir = "DESC".equalsIgnoreCase(String.valueOf(sort.get("secondaryDirection"))) ? Sort.Direction.DESC : Sort.Direction.ASC;
                orders.add(new Sort.Order(secDir, secField));
            }
        } else {
            orders.add(new Sort.Order(Sort.Direction.DESC, "uploadedAt"));
        }

        return photoRepository.findAll(spec, PageRequest.of(page, lim, Sort.by(orders))).getContent();
    }

    private String mapSortField(String field) {
        return switch (field) {
            case "TITLE" -> "title";
            case "WIDTH" -> "width";
            case "HEIGHT" -> "height";
            default -> "uploadedAt";
        };
    }

    // ==================== MUTATIONS ====================

    @MutationMapping
    public Photo createPhoto(@Argument Map<String, Object> input) {
        Long uploaderId = Long.valueOf(input.get("uploaderId").toString());
        User uploader = userRepository.findById(uploaderId)
                .orElseThrow(() -> new RuntimeException("Uploader user not found"));

        Long albumId = input.get("albumId") != null ? Long.valueOf(input.get("albumId").toString()) : null;
        Integer width = input.get("width") != null ? Integer.valueOf(input.get("width").toString()) : 1920;
        Integer height = input.get("height") != null ? Integer.valueOf(input.get("height").toString()) : 1080;
        @SuppressWarnings("unchecked")
        List<String> tags = (List<String>) input.getOrDefault("tags", List.of());

        // Создание сущности Photo через паттерн Builder
        Photo photo = Photo.builder()
                .title(input.get("title").toString())
                .description(input.getOrDefault("description", "").toString())
                .author(uploader.getUsername())
                .imageUrl(input.get("url").toString())
                .uploadedById(uploaderId)
                .albumId(albumId)
                .width(width)
                .height(height)
                .tags(tags)
                .build();

        return photoRepository.save(photo);
    }

    @MutationMapping
    public Photo updatePhoto(@Argument Long id, @Argument Map<String, Object> input) {
        Photo photo = photoRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Photo not found"));

        if (input.containsKey("title")) photo.setTitle(input.get("title").toString());
        if (input.containsKey("description")) photo.setDescription(input.get("description").toString());
        if (input.containsKey("albumId")) photo.setAlbumId(Long.valueOf(input.get("albumId").toString()));
        if (input.containsKey("width")) photo.setWidth(Integer.valueOf(input.get("width").toString()));
        if (input.containsKey("height")) photo.setHeight(Integer.valueOf(input.get("height").toString()));
        if (input.containsKey("tags")) {
            @SuppressWarnings("unchecked")
            List<String> tags = (List<String>) input.get("tags");
            photo.setTags(tags);
        }

        return photoRepository.save(photo);
    }

    @MutationMapping
    public Boolean deletePhoto(@Argument Long id) {
        if (!photoRepository.existsById(id)) return false;
        photoRepository.deleteById(id);
        return true;
    }

    // ==================== CALCULATED FIELDS ====================

    @SchemaMapping(typeName = "Photo", field = "url")
    public String url(Photo photo) {
        return photo.getImageUrl();
    }

    @SchemaMapping(typeName = "Photo", field = "commentsCount")
    public int commentsCount(Photo photo) {
        return commentRepository.countByPhotoId(photo.getId());
    }

    @SchemaMapping(typeName = "Photo", field = "aspectRatio")
    public Double aspectRatio(Photo photo) {
        if (photo.getHeight() == null || photo.getHeight() == 0) return 1.0;
        return (double) Math.round(((double) photo.getWidth() / photo.getHeight()) * 100.0) / 100.0;
    }

    @SchemaMapping(typeName = "Photo", field = "previewUrl")
    public String previewUrl(Photo photo) {
        return photo.getImageUrl() + "?w=300&h=200&fit=crop";
    }

    // ==================== BATCH MAPPINGS (N+1 OPTIMIZATION) ====================

    @BatchMapping(typeName = "Photo", field = "uploader")
    public Map<Photo, User> uploader(List<Photo> photos) {
        Set<Long> userIds = photos.stream().map(Photo::getUploadedById).collect(Collectors.toSet());
        Map<Long, User> userMap = userRepository.findAllById(userIds)
                .stream().collect(Collectors.toMap(User::getId, u -> u));

        return photos.stream().collect(Collectors.toMap(p -> p, p -> userMap.get(p.getUploadedById())));
    }

    @BatchMapping(typeName = "Photo", field = "album")
    public Map<Photo, Album> album(List<Photo> photos) {
        Set<Long> albumIds = photos.stream().map(Photo::getAlbumId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Album> albumMap = albumRepository.findAllById(albumIds)
                .stream().collect(Collectors.toMap(Album::getId, a -> a));

        return photos.stream().collect(Collectors.toMap(p -> p, p -> albumMap.getOrDefault(p.getAlbumId(), null)));
    }

    @BatchMapping(typeName = "Photo", field = "comments")
    public Map<Photo, List<Comment>> comments(List<Photo> photos) {
        List<Long> photoIds = photos.stream().map(Photo::getId).toList();
        List<Comment> allComments = commentRepository.findByPhotoIdIn(photoIds);

        Map<Long, List<Comment>> grouped = allComments.stream()
                .collect(Collectors.groupingBy(Comment::getPhotoId));

        return photos.stream().collect(Collectors.toMap(p -> p, p -> grouped.getOrDefault(p.getId(), List.of())));
    }

    @BatchMapping(typeName = "Photo", field = "permissions")
    public Map<Photo, List<Permission>> permissions(List<Photo> photos) {
        List<Long> photoIds = photos.stream().map(Photo::getId).toList();
        List<Permission> allPermissions = permissionRepository.findByPhotoIdIn(photoIds);

        Map<Long, List<Permission>> grouped = allPermissions.stream()
                .collect(Collectors.groupingBy(Permission::getPhotoId));

        return photos.stream().collect(Collectors.toMap(p -> p, p -> grouped.getOrDefault(p.getId(), List.of())));
    }
}