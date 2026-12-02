package com.example.social_media_planner.controller;

import com.example.social_media_planner.model.Post;
import com.example.social_media_planner.model.Users;
import com.example.social_media_planner.repository.PostRepository;
import com.example.social_media_planner.repository.UserRepository;
import com.example.social_media_planner.service.SocialMediaService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PostControllerTest {

    @Mock
    private PostRepository postRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private SocialMediaService socialMediaService;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private PostController postController;

    // ---------- helper methods ----------

    private Users createUser(Long id, String username) {
        Users user = new Users();
        user.setId(id);
        user.setUsername(username);
        return user;
    }

    private Post createPost(Long id, Users owner) {
        Post post = new Post();
        post.setId(id);
        post.setPlatform("Telegram");
        post.setCaption("Hello");
        post.setStatus("Pending");
        post.setOwner(owner);
        return post;
    }

    // ---------- delete tests ----------

    @Test
    void owner_canDeleteOwnPost() {
        Users alice = createUser(1L, "alice");
        Post post = createPost(10L, alice);

        when(authentication.getName()).thenReturn("alice");
        when(userRepository.findByUsername("alice")).thenReturn(alice);
        when(postRepository.findById(10L)).thenReturn(Optional.of(post));

        String view = postController.deletePost(10L, authentication);

        assertEquals("redirect:/posts", view);
        verify(postRepository).deleteById(10L);
    }

    @Test
    void nonOwner_cannotDeleteOthersPost() {
        Users alice = createUser(1L, "alice");
        Users bob = createUser(2L, "bob");
        Post alicePost = createPost(10L, alice);

        when(authentication.getName()).thenReturn("bob");
        when(userRepository.findByUsername("bob")).thenReturn(bob);
        when(postRepository.findById(10L)).thenReturn(Optional.of(alicePost));

        assertThrows(SecurityException.class,
                () -> postController.deletePost(10L, authentication));

        verify(postRepository, never()).deleteById(any());
    }

    // ---------- publish tests ----------

    @Test
    void publishNow_success_setsStatusPublished() {
        Users alice = createUser(1L, "alice");
        Post post = createPost(10L, alice);

        when(authentication.getName()).thenReturn("alice");
        when(userRepository.findByUsername("alice")).thenReturn(alice);
        when(postRepository.findById(10L)).thenReturn(Optional.of(post));
        when(socialMediaService.publishPost("Telegram", "Hello")).thenReturn(true);

        postController.publishPostNow(10L, authentication);

        assertEquals("Published", post.getStatus());
        verify(postRepository).save(post);
    }

    @Test
    void publishNow_failure_keepsStatusPending() {
        Users alice = createUser(1L, "alice");
        Post post = createPost(10L, alice);

        when(authentication.getName()).thenReturn("alice");
        when(userRepository.findByUsername("alice")).thenReturn(alice);
        when(postRepository.findById(10L)).thenReturn(Optional.of(post));
        when(socialMediaService.publishPost("Telegram", "Hello")).thenReturn(false);

        postController.publishPostNow(10L, authentication);

        assertEquals("Pending", post.getStatus());
        verify(postRepository, never()).save(any());
    }

    @Test
    void nonOwner_cannotPublishOthersPost() {
        Users alice = createUser(1L, "alice");
        Users bob = createUser(2L, "bob");
        Post alicePost = createPost(10L, alice);

        when(authentication.getName()).thenReturn("bob");
        when(userRepository.findByUsername("bob")).thenReturn(bob);
        when(postRepository.findById(10L)).thenReturn(Optional.of(alicePost));

        assertThrows(SecurityException.class,
                () -> postController.publishPostNow(10L, authentication));

        verify(socialMediaService, never()).publishPost(any(), any());
    }
}