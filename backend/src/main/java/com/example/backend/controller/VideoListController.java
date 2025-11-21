package com.example.backend.controller;

import com.example.backend.entity.Video;
import com.example.backend.repository.VideoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@CrossOrigin(origins = "http://localhost:3000")
@RequestMapping("/api/videos")
public class VideoListController {
    
    @Autowired
    private VideoRepository videoRepository;
    
    @GetMapping
    public ResponseEntity<List<Video>> getAllVideos() {
        List<Video> videos = videoRepository.findAll();
        return ResponseEntity.ok(videos);
    }
    
    @GetMapping("/{videoId}")
    public ResponseEntity<Video> getVideo(@PathVariable String videoId) {
        return videoRepository.findById(videoId)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }
}

