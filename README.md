# 🚀 Social Media Planner

![CI](https://github.com/tarini-codes/social-media-planner/actions/workflows/ci.yml/badge.svg)

A full-stack Spring Boot application to schedule, manage, and automatically publish social media posts — featuring user authentication, post ownership enforcement, a background scheduler, and live publishing via the Telegram Bot API.

🔗 **Live demo (Render):** https://social-media-planner-6.onrender.com/login

🔑 **No setup needed:** open the login page and click "Create an account" to register your own (takes 10 seconds).

> ⏳ **Heads up:** Hosted on a free tier, so the first load after idle can take 1-2 minutes. Please wait for the login page to appear. The background scheduler runs only while the app is awake.

---

## Features

- **User authentication** — Spring Security form-based login with BCrypt password hashing; every user has their own account
- **Post ownership enforcement** — users can only view, edit, delete, or publish their own posts; attempting to access another user's post is blocked server-side and handled gracefully, not just hidden in the UI
- **Automated scheduling** — a background `@Scheduled` job checks every 30 seconds for posts whose scheduled time has arrived and publishes them automatically, with no manual trigger needed
- **Live Telegram publishing** — posts scheduled for the Telegram platform are actually sent via the Telegram Bot API when their time arrives
- **Multi-platform support** — posts can be tagged for LinkedIn, Twitter, Instagram, Telegram, or Facebook; Telegram is fully wired to a live publishing integration, while the other platforms are supported in the UI and data model for future extension (their APIs require paid access or business account verification not pursued in this project's scope). Non-Telegram platforms use a simulated publisher that only logs the action and marks the post as `Published`.
- **Input validation** — request-level validation on registration (`@NotBlank`, `@Size`) with clean, field-level error messages
- **Centralized exception handling** — a global `@ControllerAdvice` catches ownership violations and invalid requests, rendering a friendly error page instead of a stack trace; unknown pages and missing static resources return a clean 404 without error-level log noise
- **Externalized secrets** — database credentials and the Telegram bot token are environment-based, never hardcoded
- **Platform filtering & pagination** — view posts by platform, with a paginated post history
- **Automated tests + CI** — unit tests run on every push via GitHub Actions

## Tech Stack

| Layer | Technology |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 4.1.1 |
| Security | Spring Security (form login), BCrypt |
| Persistence | Spring Data JPA + Hibernate |
| Database | PostgreSQL (Neon, cloud-hosted) |
| Frontend | Thymeleaf, Bootstrap 5 |
| Integration | Telegram Bot API |
| Testing | JUnit 5, Mockito |
| CI | GitHub Actions |
| Deployment | Render (Docker-based) |
| Build | Maven |

## How It Works

1. A user registers and logs in — every post they create is tied to their account via an `owner` relationship on the `Post` entity
2. When scheduling a post, they pick a platform, write a caption, and choose a future date/time
3. A background scheduler (`PostScheduler`) runs every 30 seconds, checking the database for posts marked `Pending` whose scheduled time has passed
4. For posts tagged **Telegram**, the scheduler calls `SocialMediaService.publishPost()`, which sends the caption to the configured Telegram chat via the Bot API. On success, the post's status updates to `Published`
5. Users can also publish a post manually, edit it, or delete it — but only if they own it; ownership is checked server-side on every action, not just hidden via the UI

## Architecture Overview

```
User → Spring Security (form login) → PostController
                                          ↓
                                    Ownership Check
                                          ↓
                          GlobalExceptionHandler (on violation)
                                          ↓
                                    PostRepository
                                          ↑
        PostScheduler (every 30s) → SocialMediaService → Telegram Bot API
```

- `SecurityConfig` enforces that every route except `/register` and `/login` requires authentication
- `CustomUserDetailsService` loads user credentials from the database for Spring Security to validate on login
- `PostController` resolves the logged-in user from the `Authentication` object and checks post ownership before any edit, delete, or publish action
- `PostScheduler` runs independently of user requests, polling the database and triggering real publishing for due posts
- `GlobalExceptionHandler` intercepts ownership violations (`SecurityException`) and invalid requests, rendering a clean error page

## Security Design Notes

- **Passwords are never stored in plain text** — BCrypt hashing via Spring Security's `PasswordEncoder`
- **Post ownership is enforced server-side, not just hidden in the UI.** Every edit/delete/publish action checks that the logged-in user is the post's owner before proceeding, regardless of what URL is requested directly
- **Secrets are environment-based.** Database credentials and the Telegram bot token (`TELEGRAM_BOT_TOKEN`, `TELEGRAM_CHAT_ID`) are injected via environment variables — locally via a git-ignored `application-local.properties`, and in production via Render's environment variable settings
- **A leaked secret was detected and rotated.** During development, a Telegram bot token was briefly exposed in git history via GitHub's secret scanning. It was immediately revoked through BotFather and reissued once identified, and `.gitignore` rules were tightened to prevent recurrence — a practical lesson in why rotating a leaked credential matters more than just removing it from the latest commit
- **State-changing actions use POST with CSRF tokens.** Edits cannot change a post's owner or status.
- **Telegram publishing uses a configured bot and chat ID.** The current setup uses one configured Telegram destination rather than separate chat IDs for individual users. Avoid scheduling sensitive or personal content through the public demo.

## Tests

Unit tests (JUnit 5 + Mockito) run without a database or Spring context, and are executed automatically on every push through GitHub Actions. They cover:

- Post ownership enforcement (owner vs non-owner for delete and publish)
- Manual publish behaviour (success sets `Published`, failure keeps `Pending`)
- Scheduler behaviour (due, future, already-published, and failed posts)
- Edit protection (published posts cannot be edited) and post validation
- Post status handling using the `PostStatus` enum

Run locally with:

```bash
./mvnw test
```

## Running Locally

1. Clone the repo:

```bash
git clone https://github.com/tarini-codes/social-media-planner.git
```

2. Create `src/main/resources/application-local.properties` (it is git-ignored):

```properties
spring.datasource.url=jdbc:postgresql://<host>/<database>?sslmode=require
spring.datasource.username=your_db_username
spring.datasource.password=your_db_password
telegram.bot.token=your_telegram_bot_token
telegram.chat.id=your_telegram_chat_id
```

The URL must start with `jdbc:postgresql://`. Use a separate development database (for example a second free Neon project), never the production one.

3. Run with the `local` profile active:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

4. Visit `http://localhost:8081/register` to create an account, then log in and start scheduling posts.

## Future Improvements

- Per-user Telegram chat ID (currently one configured chat)
- Retry limit and FAILED status for unsuccessful publishes
- Real LinkedIn/Twitter/Instagram/Facebook integrations (currently simulated)
- Per-user timezone support (currently IST)
- Database migrations with Flyway instead of ddl-auto=update
- Integration tests with MockMvc for security rules (CSRF, login redirect)

## What This Project Demonstrates

This started as a simple CRUD app for scheduling posts and was extended into a multi-user system with real authentication, ownership-based access control, and genuine automation — the scheduler doesn't just mark posts as "done," it actually publishes them to Telegram in real time. Each stage (auth → ownership enforcement → exception handling → secrets management → scheduler verification) was built and tested independently, both locally and in a live cloud deployment, including a real incident where a leaked credential was caught and rotated. Core logic (ownership checks and scheduler) is also covered by automated unit tests running in CI.

## Screenshots

### Authentication
![Register](screenshots/register-page.png)
![Login](screenshots/login-page.png)

### Post Management
![Schedule Post](screenshots/schedule-post.png)
![Post History](screenshots/post-history.png)

### Live Telegram Publishing
![Telegram Message Received](screenshots/telegram-published.png)

### Ownership Protection
![Access Denied for Non-Owner](screenshots/ownership-error.png)