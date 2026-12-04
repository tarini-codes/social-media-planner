package com.example.social_media_planner.controller;

import com.example.social_media_planner.model.Post;
import com.example.social_media_planner.model.Users;
import com.example.social_media_planner.repository.PostRepository;
import com.example.social_media_planner.repository.UserRepository;
import com.example.social_media_planner.service.SocialMediaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import com.example.social_media_planner.model.PostStatus;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Set;

@Controller
public class PostController {

    private static final int MAX_CAPTION_LENGTH = 255;
    private static final ZoneId APP_ZONE = ZoneId.of("Asia/Kolkata");
    private static final Set<String> ALLOWED_PLATFORMS =
            Set.of("LinkedIn", "Twitter", "Instagram", "Telegram", "Facebook");

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SocialMediaService socialMediaService;

    private Users getLoggedInUser(Authentication authentication) {
        return userRepository.findByUsername(authentication.getName());
    }

    @GetMapping({"/", "/posts"})
    public String viewHomePage(@RequestParam(value = "platform", required = false) String platform,
                               @RequestParam(value = "page", defaultValue = "0") int page,
                               @RequestParam(value = "size", defaultValue = "5") int size,
                               Authentication authentication,
                               Model model) {

        Users currentUser = getLoggedInUser(authentication);
        Pageable pageable = PageRequest.of(page, size, Sort.by("scheduledTime").descending());
        Page<Post> postPage;

        if (platform != null && !platform.isEmpty() && !platform.equals("All")) {
            postPage = postRepository.findAllByOwnerAndPlatform(currentUser, platform, pageable);
        } else {
            postPage = postRepository.findAllByOwner(currentUser, pageable);
        }

        model.addAttribute("post", new Post());
        model.addAttribute("posts", postPage.getContent());
        model.addAttribute("currentPage", page);
        model.addAttribute("totalPages", postPage.getTotalPages());
        model.addAttribute("selectedPlatform", platform);
        model.addAttribute("username", currentUser.getUsername());

        return "posts";
    }

    @PostMapping("/posts/publish/{id}")
    public String publishPostNow(@PathVariable("id") Long id, Authentication authentication) {
        Post post = postRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("No post id: " + id));

        checkOwnership(post, authentication);

        // The button is hidden for published posts, but a direct POST must not send it twice
        if (post.getStatus() == PostStatus.PUBLISHED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Post is already published.");
        }

        boolean success = socialMediaService.publishPost(post.getPlatform(), post.getCaption());
        if (success) {
            post.setStatus(PostStatus.PUBLISHED);
            postRepository.save(post);
        }

        return "redirect:/posts";
    }

    @PostMapping("/posts")
    public String savePost(@ModelAttribute("post") Post formPost, Authentication authentication) {
        validatePostInput(formPost);

        if (formPost.getId() == null) {
            // New post: owner comes from the session, status always starts as Pending
            formPost.setOwner(getLoggedInUser(authentication));
            formPost.setStatus(PostStatus.PENDING);
            postRepository.save(formPost);
        } else {
            Post existing = postRepository.findById(formPost.getId())
                    .orElseThrow(() -> new IllegalArgumentException("Invalid post Id"));
            checkOwnership(existing, authentication);
            ensureEditable(existing);

            // Copy only the fields the user may change. Status and owner stay as they are.
            existing.setPlatform(formPost.getPlatform());
            existing.setCaption(formPost.getCaption());
            existing.setScheduledTime(formPost.getScheduledTime());
            postRepository.save(existing);
        }
        return "redirect:/posts";
    }

    @PostMapping("/posts/delete/{id}")
    public String deletePost(@PathVariable("id") Long id, Authentication authentication) {
        Post post = postRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("No post id: " + id));
        checkOwnership(post, authentication);
        postRepository.deleteById(id);
        return "redirect:/posts";
    }

    @GetMapping("/posts/edit/{id}")
    public String showUpdateForm(@PathVariable("id") Long id, Authentication authentication, Model model) {
        Post post = postRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Invalid post Id:" + id));
        checkOwnership(post, authentication);
        ensureEditable(post);

        Users currentUser = getLoggedInUser(authentication);
        Pageable pageable = PageRequest.of(0, 5, Sort.by("scheduledTime").descending());
        Page<Post> postPage = postRepository.findAllByOwner(currentUser, pageable);

        model.addAttribute("post", post);
        model.addAttribute("posts", postPage.getContent());
        model.addAttribute("currentPage", 0);
        model.addAttribute("totalPages", postPage.getTotalPages());
        model.addAttribute("selectedPlatform", "All");
        model.addAttribute("username", currentUser.getUsername());

        return "posts";
    }

    private void validatePostInput(Post post) {
        if (post.getCaption() == null || post.getCaption().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Caption is required.");
        }
        if (post.getCaption().length() > MAX_CAPTION_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Caption must be at most " + MAX_CAPTION_LENGTH + " characters.");
        }
        if (post.getPlatform() == null || !ALLOWED_PLATFORMS.contains(post.getPlatform())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please choose a valid platform.");
        }
        if (post.getScheduledTime() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Schedule time is required.");
        }
        if (post.getScheduledTime().isBefore(LocalDateTime.now(APP_ZONE))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Schedule time cannot be in the past.");
        }
    }

    private void ensureEditable(Post post) {
        if (post.getStatus() == PostStatus.PUBLISHED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Published posts cannot be edited.");
        }
    }

    private void checkOwnership(Post post, Authentication authentication) {
        Users currentUser = getLoggedInUser(authentication);
        if (!post.getOwner().getId().equals(currentUser.getId())) {
            throw new SecurityException("You do not have permission to access this post");
        }
    }
}