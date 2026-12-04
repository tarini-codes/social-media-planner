package com.example.social_media_planner.controller;

import com.example.social_media_planner.model.Post;
import com.example.social_media_planner.model.PostStatus;
import com.example.social_media_planner.model.Users;
import com.example.social_media_planner.repository.PostRepository;
import com.example.social_media_planner.repository.UserRepository;
import com.example.social_media_planner.service.SocialMediaService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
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

    private Post createPost(Long id, Users owner, PostStatus status) {
        Post post = new Post();
        post.setId(id);
        post.setPlatform("Telegram");
        post.setCaption("Hello");
        post.setStatus(status);
        post.setOwner(owner);
        return post;
    }

    private LocalDateTime futureTime() {
        return LocalDateTime.now(ZoneId.of("Asia/Kolkata")).plusDays(1);
    }

    private Post createFormPost(Long id, LocalDateTime scheduledTime) {
        Post form = new Post();
        form.setId(id);
        form.setPlatform("Telegram");
        form.setCaption("Updated caption");
        form.setScheduledTime(scheduledTime);
        return form;
    }

    private void loginAs(Users user) {
        when(authentication.getName()).thenReturn(user.getUsername());
        when(userRepository.findByUsername(user.getUsername())).thenReturn(user);
    }

    // ---------- delete tests ----------

    @Test
    void owner_canDeleteOwnPost() {
        Users alice = createUser(1L, "alice");
        loginAs(alice);
        when(postRepository.findById(10L)).thenReturn(Optional.of(createPost(10L, alice, PostStatus.PENDING)));

        String view = postController.deletePost(10L, authentication);

        assertEquals("redirect:/posts", view);
        verify(postRepository).deleteById(10L);
    }

    @Test
    void nonOwner_cannotDeleteOthersPost() {
        Users alice = createUser(1L, "alice");
        Users bob = createUser(2L, "bob");
        loginAs(bob);
        when(postRepository.findById(10L)).thenReturn(Optional.of(createPost(10L, alice, PostStatus.PENDING)));

        assertThrows(SecurityException.class, () -> postController.deletePost(10L, authentication));

        verify(postRepository, never()).deleteById(any());
    }

    // ---------- publish tests ----------

    @Test
    void publishNow_success_setsStatusPublished() {
        Users alice = createUser(1L, "alice");
        Post post = createPost(10L, alice, PostStatus.PENDING);
        loginAs(alice);
        when(postRepository.findById(10L)).thenReturn(Optional.of(post));
        when(socialMediaService.publishPost("Telegram", "Hello")).thenReturn(true);

        postController.publishPostNow(10L, authentication);

        assertEquals(PostStatus.PUBLISHED, post.getStatus());
        verify(postRepository).save(post);
    }

    @Test
    void publishNow_failure_keepsStatusPending() {
        Users alice = createUser(1L, "alice");
        Post post = createPost(10L, alice, PostStatus.PENDING);
        loginAs(alice);
        when(postRepository.findById(10L)).thenReturn(Optional.of(post));
        when(socialMediaService.publishPost("Telegram", "Hello")).thenReturn(false);

        postController.publishPostNow(10L, authentication);

        assertEquals(PostStatus.PENDING, post.getStatus());
        verify(postRepository, never()).save(any());
    }

    @Test
    void nonOwner_cannotPublishOthersPost() {
        Users alice = createUser(1L, "alice");
        Users bob = createUser(2L, "bob");
        loginAs(bob);
        when(postRepository.findById(10L)).thenReturn(Optional.of(createPost(10L, alice, PostStatus.PENDING)));

        assertThrows(SecurityException.class, () -> postController.publishPostNow(10L, authentication));

        verify(socialMediaService, never()).publishPost(any(), any());
    }

    @Test
    void publishNow_alreadyPublished_throwsConflict() {
        Users alice = createUser(1L, "alice");
        loginAs(alice);
        when(postRepository.findById(10L)).thenReturn(Optional.of(createPost(10L, alice, PostStatus.PUBLISHED)));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> postController.publishPostNow(10L, authentication));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(socialMediaService, never()).publishPost(any(), any());
    }

    // ---------- save / edit / validation tests ----------

    @Test
    void savePost_pastTime_throwsBadRequest() {
        Post form = createFormPost(null, LocalDateTime.now(ZoneId.of("Asia/Kolkata")).minusHours(1));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> postController.savePost(form, authentication));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(postRepository, never()).save(any());
    }

    @Test
    void savePost_newPost_ownerAndStatusComeFromServer() {
        Users alice = createUser(1L, "alice");
        loginAs(alice);
        Post form = createFormPost(null, futureTime());
        form.setStatus(PostStatus.PUBLISHED); // a malicious client tries to force this

        postController.savePost(form, authentication);

        ArgumentCaptor<Post> captor = ArgumentCaptor.forClass(Post.class);
        verify(postRepository).save(captor.capture());
        assertEquals(PostStatus.PENDING, captor.getValue().getStatus());
        assertEquals(alice, captor.getValue().getOwner());
    }

    @Test
    void savePost_editPublishedPost_throwsConflict() {
        Users alice = createUser(1L, "alice");
        loginAs(alice);
        when(postRepository.findById(10L)).thenReturn(Optional.of(createPost(10L, alice, PostStatus.PUBLISHED)));
        Post form = createFormPost(10L, futureTime());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> postController.savePost(form, authentication));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(postRepository, never()).save(any());
    }

    @Test
    void savePost_edit_cannotChangeOwnerOrStatus() {
        Users alice = createUser(1L, "alice");
        Users bob = createUser(2L, "bob");
        Post existing = createPost(10L, alice, PostStatus.PENDING);
        loginAs(alice);
        when(postRepository.findById(10L)).thenReturn(Optional.of(existing));

        Post form = createFormPost(10L, futureTime());
        form.setOwner(bob);
        form.setStatus(PostStatus.PUBLISHED);

        postController.savePost(form, authentication);

        assertEquals("Updated caption", existing.getCaption());
        assertEquals(alice, existing.getOwner());
        assertEquals(PostStatus.PENDING, existing.getStatus());
        verify(postRepository).save(existing);
    }
}