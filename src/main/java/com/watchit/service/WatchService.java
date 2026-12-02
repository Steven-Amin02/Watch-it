package com.watchit.service;

import com.watchit.domain.model.Movie;
import com.watchit.domain.model.Plan;
import com.watchit.domain.model.PlanTier;
import com.watchit.domain.model.Subscription;
import com.watchit.domain.model.User;
import com.watchit.domain.model.WatchRecord;
import com.watchit.domain.validation.Validators;
import com.watchit.exception.ResourceNotFoundException;
import com.watchit.exception.SubscriptionException;
import com.watchit.repository.MovieRepository;
import com.watchit.repository.PlanRepository;
import com.watchit.repository.UserRepository;
import com.watchit.repository.WatchRecordRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Coordinates movie playback, subscription quota enforcement, user ratings, watch history, and To-Watch lists.
 */
public final class WatchService {
    private final UserRepository userRepository;
    private final MovieRepository movieRepository;
    private final PlanRepository planRepository;
    private final WatchRecordRepository watchRecordRepository;
    private final IdGenerator idGenerator;
    private final Clock clock;

    public WatchService(
            UserRepository userRepository,
            MovieRepository movieRepository,
            PlanRepository planRepository,
            WatchRecordRepository watchRecordRepository,
            IdGenerator idGenerator,
            Clock clock
    ) {
        this.userRepository = Objects.requireNonNull(userRepository);
        this.movieRepository = Objects.requireNonNull(movieRepository);
        this.planRepository = Objects.requireNonNull(planRepository);
        this.watchRecordRepository = Objects.requireNonNull(watchRecordRepository);
        this.idGenerator = Objects.requireNonNull(idGenerator);
        this.clock = Objects.requireNonNull(clock);
    }

    public record WatchResult(
            WatchRecord record,
            Movie movie,
            int moviesWatchedThisCycle,
            int moviesRemaining,
            String reminderMessage
    ) {
    }

    public WatchResult watchMovie(String userId, String movieIdOrTitle, Integer optionalRating) {
        Validators.validateRating(optionalRating);

        User user = getUser(userId);
        Movie movie = findMovie(movieIdOrTitle);
        Subscription sub = user.getSubscription();
        LocalDate today = LocalDate.now(clock);

        if (!sub.hasPaidPlan()) {
            throw new SubscriptionException("You need an active subscription plan to watch movies.");
        }
        if (sub.isExpired(today)) {
            throw new SubscriptionException("Your subscription expired on " + sub.getExpirationDate() + ". Please renew first.");
        }

        Plan plan = planRepository.findById(sub.getPlanTier())
                .orElseThrow(() -> new ResourceNotFoundException("Plan not found: " + sub.getPlanTier()));

        if (sub.getMoviesWatchedThisCycle() >= plan.getMaxMoviesPerMonth()) {
            throw new SubscriptionException(
                    "Monthly movie limit reached (" + plan.getMaxMoviesPerMonth() + " movies on " + plan.getTier().getDisplayName() + "). Upgrade your plan to watch more.");
        }

        // Apply state mutations and persist
        movie.incrementViews();
        if (optionalRating != null) {
            movie.recordRating(optionalRating);
        }
        movieRepository.save(movie);

        sub.incrementMoviesWatched();
        user.removeToWatchMovie(movie.getId());
        userRepository.save(user);

        WatchRecord record = new WatchRecord(
                idGenerator.nextId("W", watchRecordRepository::existsById),
                user.getId(),
                movie.getId(),
                movie.getTitle(),
                today,
                optionalRating
        );
        watchRecordRepository.save(record);

        int watched = sub.getMoviesWatchedThisCycle();
        int remaining = Math.max(0, plan.getMaxMoviesPerMonth() - watched);
        String reminder = null;
        if (remaining == 0 && plan.getTier() != PlanTier.PREMIUM) {
            reminder = "You have used all " + plan.getMaxMoviesPerMonth() + " movies for this cycle. Consider upgrading for a higher limit.";
        } else if (remaining == 1) {
            reminder = "Reminder: You have only 1 movie left in your current billing cycle.";
        }

        return new WatchResult(record, movie, watched, remaining, reminder);
    }

    public List<WatchRecord> getWatchHistory(String userId) {
        getUser(userId);
        return watchRecordRepository.findByUserId(userId);
    }

    public List<Movie> getToWatchList(String userId) {
        User user = getUser(userId);
        return user.getToWatchMovieIds().stream()
                .map(movieRepository::findById)
                .flatMap(Optional::stream)
                .toList();
    }

    public Movie addToWatchList(String userId, String movieIdOrTitle) {
        User user = getUser(userId);
        Movie movie = findMovie(movieIdOrTitle);
        user.addToWatchMovie(movie.getId());
        userRepository.save(user);
        return movie;
    }

    public boolean removeFromWatchList(String userId, String movieIdOrTitle) {
        User user = getUser(userId);
        Movie movie = findMovie(movieIdOrTitle);
        boolean removed = user.removeToWatchMovie(movie.getId());
        if (removed) {
            userRepository.save(user);
        }
        return removed;
    }

    private User getUser(String userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + userId));
    }

    private Movie findMovie(String movieIdOrTitle) {
        String trimmed = Validators.requireNonBlank(movieIdOrTitle, "Movie ID or title");
        return movieRepository.findById(trimmed)
                .or(() -> movieRepository.findByTitleIgnoreCase(trimmed))
                .orElseThrow(() -> new ResourceNotFoundException("Movie not found: " + trimmed));
    }
}
