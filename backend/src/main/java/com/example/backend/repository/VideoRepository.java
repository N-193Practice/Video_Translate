package com.example.backend.repository;

import com.example.backend.entity.Video;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface VideoRepository extends JpaRepository<Video, String> {
    // findById メソッドは JpaRepository から継承されているため、明示的な宣言は不要
}

