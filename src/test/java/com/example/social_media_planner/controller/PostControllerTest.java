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
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.ZoneId;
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

    private Post formPost(Long id, String platform, String caption, LocalDateTime time) {
        Post post = new Post();
        post.setId(id);
        post.setPlatform(platform);
        post.setCaption(caption);
        post.setScheduledTime(time);
        return post;
    }

    private LocalDateTime inOneHour() {
        return LocalDateTime.now(ZoneId.of("Asia/Kolkata")).plusHours(1);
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

    @Test
    void publishNow_alreadyPublished_isRejected_andNothingIsSent() {
        Users alice = createUser(1L, "alice");
        Post post = createPost(10L, alice);
        post.setStatus("Published");

        when(authentication.getName()).thenReturn("alice");
        when(userRepository.findByUsername("alice")).thenReturn(alice);
        when(postRepository.findById(10L)).thenReturn(Optional.of(post));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> postController.publishPostNow(10L, authentication));

        assertEquals(409, ex.getStatusCode().value());
        verify(socialMediaService, never()).publishPost(any(), any());
    }

    // ---------- save / edit tests ----------

    @Test
    void editPendingPost_updatesAllowedFields_keepsStatusAndOwner() {
        Users alice = createUser(1L, "alice");
        Post existing = createPost(10L, alice);

        when(authentication.getName()).thenReturn("alice");
        when(userRepository.findByUsername("alice")).thenReturn(alice);
        when(postRepository.findById(10L)).thenReturn(Optional.of(existing));

        Post form = formPost(10L, "LinkedIn", "Updated caption", inOneHour());
        String view = postController.savePost(form, authentication);

        assertEquals("redirect:/posts", view);
        assertEquals("LinkedIn", existing.getPlatform());
        assertEquals("Updated caption", existing.getCaption());
        assertEquals("Pending", existing.getStatus());
        assertEquals(alice, existing.getOwner());
        verify(postRepository).save(existing);
    }

    @Test
    void editPublishedPost_isRejected() {
        Users alice = createUser(1L, "alice");
        Post published = createPost(10L, alice);
        published.setStatus("Published");

        when(authentication.getName()).thenReturn("alice");
        when(userRepository.findByUsername("alice")).thenReturn(alice);
        when(postRepository.findById(10L)).thenReturn(Optional.of(published));

        Post form = formPost(10L, "Telegram", "New caption", inOneHour());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> postController.savePost(form, authentication));

        assertEquals(409, ex.getStatusCode().value());
        verify(postRepository, never()).save(any());
    }

    @Test
    void newPost_alwaysStartsPending_evenIfClientSendsPublished() {
        Users alice = createUser(1L, "alice");

        when(authentication.getName()).thenReturn("alice");
        when(userRepository.findByUsername("alice")).thenReturn(alice);

        Post form = formPost(null, "Telegram", "Hello", inOneHour());
        form.setStatus("Published");

        postController.savePost(form, authentication);

        assertEquals("Pending", form.getStatus());
        assertEquals(alice, form.getOwner());
        verify(postRepository).save(form);
    }

    @Test
    void pastScheduledTime_isRejected() {
        LocalDateTime oneHourAgo = LocalDateTime.now(ZoneId.of("Asia/Kolkata")).minusHours(1);
        Post form = formPost(null, "Telegram", "Hello", oneHourAgo);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> postController.savePost(form, authentication));

        assertEquals(400, ex.getStatusCode().value());
        verify(postRepository, never()).save(any());
    }

    @Test
    void blankCaption_isRejected() {
        Post form = formPost(null, "Telegram", "   ", inOneHour());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> postController.savePost(form, authentication));

        assertEquals(400, ex.getStatusCode().value());
        verify(postRepository, never()).save(any());
    }
}