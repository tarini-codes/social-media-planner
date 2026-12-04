package com.example.social_media_planner.service;

import com.example.social_media_planner.model.Post;
import com.example.social_media_planner.model.PostStatus;
import com.example.social_media_planner.repository.PostRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

@Component
public class PostScheduler {

    private static final Logger log = LoggerFactory.getLogger(PostScheduler.class);
    private static final ZoneId APP_ZONE = ZoneId.of("Asia/Kolkata");

    private final PostRepository postRepository;
    private final SocialMediaService socialMediaService;

    public PostScheduler(PostRepository postRepository, SocialMediaService socialMediaService) {
        this.postRepository = postRepository;
        this.socialMediaService = socialMediaService;
    }

    @Scheduled(fixedDelay = 30000)
    public void processScheduledPosts() {
        LocalDateTime now = LocalDateTime.now(APP_ZONE);
        List<Post> duePosts =
                postRepository.findByStatusAndScheduledTimeLessThanEqual(PostStatus.PENDING, now);

        for (Post post : duePosts) {
            try {
                if (socialMediaService.publishPost(post.getPlatform(), post.getCaption())) {
                    post.setStatus(PostStatus.PUBLISHED);
                    postRepository.save(post);
                } else {
                    log.warn("Post {} not published, will retry next run", post.getId());
                }
            } catch (Exception e) {
                // one bad post must not stop the others
                log.error("Scheduler failed for post {}: {}", post.getId(), e.getClass().getSimpleName());
            }
        }
    }
}