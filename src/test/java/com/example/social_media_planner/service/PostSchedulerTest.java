package com.example.social_media_planner.controller.service;

import com.example.social_media_planner.model.Post;
import com.example.social_media_planner.model.PostStatus;
import com.example.social_media_planner.repository.PostRepository;
import com.example.social_media_planner.service.PostScheduler;
import com.example.social_media_planner.service.SocialMediaService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PostSchedulerTest {

    @Mock
    private PostRepository postRepository;

    @Mock
    private SocialMediaService socialMediaService;

    @InjectMocks
    private PostScheduler postScheduler;

    private LocalDateTime nowIst() {
        return LocalDateTime.now(ZoneId.of("Asia/Kolkata"));
    }

    private Post createPost(PostStatus status, LocalDateTime scheduledTime) {
        Post post = new Post();
        post.setPlatform("Telegram");
        post.setCaption("Hello");
        post.setStatus(status);
        post.setScheduledTime(scheduledTime);
        return post;
    }

    @Test
    void duePendingPost_isPublished() {
        Post post = createPost(PostStatus.PENDING, nowIst().minusMinutes(5));

        when(postRepository.findAll()).thenReturn(List.of(post));
        when(socialMediaService.publishPost("Telegram", "Hello")).thenReturn(true);

        postScheduler.processScheduledPosts();

        assertEquals(PostStatus.PUBLISHED, post.getStatus());
        verify(postRepository).save(post);
    }

    @Test
    void futurePost_isNotPublished() {
        Post post = createPost(PostStatus.PENDING, nowIst().plusHours(1));

        when(postRepository.findAll()).thenReturn(List.of(post));

        postScheduler.processScheduledPosts();

        assertEquals(PostStatus.PENDING, post.getStatus());
        verify(socialMediaService, never()).publishPost(any(), any());
    }

    @Test
    void alreadyPublishedPost_isSkipped() {
        Post post = createPost(PostStatus.PUBLISHED, nowIst().minusMinutes(5));

        when(postRepository.findAll()).thenReturn(List.of(post));

        postScheduler.processScheduledPosts();

        verify(socialMediaService, never()).publishPost(any(), any());
        verify(postRepository, never()).save(any());
    }

    @Test
    void failedPublish_keepsPostPending() {
        Post post = createPost(PostStatus.PENDING, nowIst().minusMinutes(5));

        when(postRepository.findAll()).thenReturn(List.of(post));
        when(socialMediaService.publishPost("Telegram", "Hello")).thenReturn(false);

        postScheduler.processScheduledPosts();

        assertEquals(PostStatus.PENDING, post.getStatus());
        verify(postRepository, never()).save(any());
    }
}