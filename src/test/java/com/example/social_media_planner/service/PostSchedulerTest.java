package com.example.social_media_planner.service;

import com.example.social_media_planner.model.Post;
import com.example.social_media_planner.model.PostStatus;
import com.example.social_media_planner.repository.PostRepository;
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
import static org.mockito.ArgumentMatchers.eq;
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

    private Post createPost(String caption) {
        Post post = new Post();
        post.setPlatform("Telegram");
        post.setCaption(caption);
        post.setStatus(PostStatus.PENDING);
        post.setScheduledTime(LocalDateTime.now(ZoneId.of("Asia/Kolkata")).minusMinutes(5));
        return post;
    }

    private void duePostsAre(Post... posts) {
        when(postRepository.findByStatusAndScheduledTimeLessThanEqual(
                eq(PostStatus.PENDING), any(LocalDateTime.class)))
                .thenReturn(List.of(posts));
    }

    @Test
    void duePost_isPublished() {
        Post post = createPost("Hello");
        duePostsAre(post);
        when(socialMediaService.publishPost("Telegram", "Hello")).thenReturn(true);

        postScheduler.processScheduledPosts();

        assertEquals(PostStatus.PUBLISHED, post.getStatus());
        verify(postRepository).save(post);
    }

    @Test
    void noDuePosts_nothingIsPublished() {
        duePostsAre();

        postScheduler.processScheduledPosts();

        verify(socialMediaService, never()).publishPost(any(), any());
        verify(postRepository, never()).save(any());
    }

    @Test
    void failedPublish_keepsPostPending() {
        Post post = createPost("Hello");
        duePostsAre(post);
        when(socialMediaService.publishPost("Telegram", "Hello")).thenReturn(false);

        postScheduler.processScheduledPosts();

        assertEquals(PostStatus.PENDING, post.getStatus());
        verify(postRepository, never()).save(any());
    }

    @Test
    void oneFailingPost_doesNotStopTheOthers() {
        Post bad = createPost("bad");
        Post good = createPost("good");
        duePostsAre(bad, good);
        when(socialMediaService.publishPost("Telegram", "bad")).thenThrow(new RuntimeException("boom"));
        when(socialMediaService.publishPost("Telegram", "good")).thenReturn(true);

        postScheduler.processScheduledPosts();

        assertEquals(PostStatus.PENDING, bad.getStatus());
        assertEquals(PostStatus.PUBLISHED, good.getStatus());
    }
}