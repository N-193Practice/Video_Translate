package com.example.backend.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Entity
@Table(name = "subtitles")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Subtitle {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "video_id", nullable = false)
    private Video video;
    
    @Column(nullable = false)
    private String lang; // ja, en, fr, etc.
    
    @Column(nullable = false)
    private String label; // 日本語, 英語, etc.
    
    @Column(nullable = false)
    private String subtitleUrl;
    
    @Column
    private String subtitleFilePath;
}

