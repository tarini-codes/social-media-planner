package com.example.social_media_planner.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

@Service
public class SocialMediaService {

    private static final Logger log = LoggerFactory.getLogger(SocialMediaService.class);

    private final RestTemplate restTemplate;

    @Value("${telegram.bot.token}")
    private String telegramBotToken;

    @Value("${telegram.chat.id}")
    private String telegramChatId;

    public SocialMediaService() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.restTemplate = new RestTemplate(factory);
    }

    public boolean publishPost(String platform, String caption) {
        try {
            switch (platform.toLowerCase()) {
                case "telegram":
                    return publishToTelegram(caption);
                case "linkedin":
                case "twitter":
                case "instagram":
                case "facebook":
                    return publishMockPlatform(platform, caption);
                default:
                    log.warn("Unsupported platform: {}", platform);
                    return false;
            }
        } catch (Exception e) {
            // Log only the exception type. The message of RestTemplate errors can contain
            // the full request URL, which includes the bot token.
            log.error("Publishing to {} failed: {}", platform, e.getClass().getSimpleName());
            return false;
        }
    }

    private boolean publishToTelegram(String caption) {
        String url = "https://api.telegram.org/bot" + telegramBotToken + "/sendMessage";

        Map<String, String> payload = new HashMap<>();
        payload.put("chat_id", telegramChatId);
        payload.put("text", "Scheduled Auto-Post:\n\n" + caption);

        ResponseEntity<String> response = restTemplate.postForEntity(url, payload, String.class);
        return response.getStatusCode().is2xxSuccessful();
    }

    private boolean publishMockPlatform(String platform, String caption) {
        log.info("Simulated publish for platform: {}", platform);
        return true;
    }
}