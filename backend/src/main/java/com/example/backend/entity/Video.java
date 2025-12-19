package com.example.backend.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "videos")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Video {
    
    @Id
    private String id;
    
    @Column(nullable = false)
    private String originalFilename;
    
    @Column(nullable = false)
    private Long fileSize;
    
    @Column(nullable = false)
    private String status; // processing, completed, error
    
    @Column(nullable = false)
    private Integer progress; // 0-100
    
    @Column
    private String videoUrl;
    
    @Column
    private String videoFilePath;
    
    @Column(length = 1000)
    private String errorMessage; // エラーメッセージ（無料枠上限など）
    
    @Column(nullable = false)
    private LocalDateTime createdAt;
    
    @Column
    private LocalDateTime updatedAt;
    
    @OneToMany(mappedBy = "video", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Subtitle> subtitles = new ArrayList<>();
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }
    
    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

