package com.watchit.service;

import com.watchit.domain.model.Movie;
import com.watchit.domain.model.PaymentStatus;
import com.watchit.domain.model.PaymentTransaction;
import com.watchit.domain.model.Plan;
import com.watchit.domain.model.PlanTier;
import com.watchit.domain.model.User;
import com.watchit.domain.model.WatchRecord;
import com.watchit.exception.ResourceNotFoundException;
import com.watchit.repository.AdminRepository;
import com.watchit.repository.MovieRepository;
import com.watchit.repository.PaymentRepository;
import com.watchit.repository.PlanRepository;
import com.watchit.repository.SeriesRepository;
import com.watchit.repository.UserRepository;
import com.watchit.repository.WatchRecordRepository;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Provides user-level and platform-wide analytics for administrators
 * (implements the previously unimplemented Admin.viewUserStats).
 */
public final class AdminAnalyticsService {
    private final UserRepository userRepository;
    private final AdminRepository adminRepository;
    private final MovieRepository movieRepository;
    private final SeriesRepository seriesRepository;
    private final WatchRecordRepository watchRecordRepository;
    private final PaymentRepository paymentRepository;
    private final PlanRepository planRepository;
    private final SubscriptionService subscriptionService;

    public AdminAnalyticsService(
            UserRepository userRepository,
            AdminRepository adminRepository,
            MovieRepository movieRepository,
            SeriesRepository seriesRepository,
            WatchRecordRepository watchRecordRepository,
            PaymentRepository paymentRepository,
            PlanRepository planRepository,
            SubscriptionService subscriptionService
    ) {
        this.userRepository = Objects.requireNonNull(userRepository);
        this.adminRepository = Objects.requireNonNull(adminRepository);
        this.movieRepository = Objects.requireNonNull(movieRepository);
        this.seriesRepository = Objects.requireNonNull(seriesRepository);
        this.watchRecordRepository = Objects.requireNonNull(watchRecordRepository);
        this.paymentRepository = Objects.requireNonNull(paymentRepository);
        this.planRepository = Objects.requireNonNull(planRepository);
        this.subscriptionService = Objects.requireNonNull(subscriptionService);
    }

    public record UserStats(
            User user,
            int totalWatches,
            int uniqueMoviesWatched,
            Double averageRatingGiven,
            String favoriteGenre,
            PlanTier currentTier,
            int moviesWatchedThisCycle,
            int monthlyQuota,
            int toWatchCount,
            double totalSpend
    ) {
    }

    public record PlatformStats(
            long totalUsers,
            long totalAdmins,
            long totalMovies,
            long totalSeries,
            long totalMovieViews,
            long totalWatchRecords,
            double totalRevenue,
            Map<PlanTier, Long> subscriptionsByTier,
            Movie mostWatchedMovie,
            Movie highestRatedMovie
    ) {
    }

    public UserStats getUserStats(String userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + userId));

        List<WatchRecord> records = watchRecordRepository.findByUserId(userId);
        int totalWatches = records.size();
        int uniqueMovies = (int) records.stream().map(WatchRecord::movieId).distinct().count();

        OptionalDouble avgOpt = records.stream()
                .map(WatchRecord::rating)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .average();
        Double averageRating = avgOpt.isPresent() ? Math.round(avgOpt.getAsDouble() * 100.0) / 100.0 : null;

        Map<String, Integer> genreCounts = new HashMap<>();
        for (WatchRecord record : records) {
            movieRepository.findById(record.movieId())
                    .ifPresent(movie -> genreCounts.merge(movie.getGenre(), 1, Integer::sum));
        }
        String favoriteGenre = genreCounts.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse("None");

        PlanTier tier = user.getSubscription().getPlanTier();
        int monthlyQuota = planRepository.findById(tier).map(Plan::getMaxMoviesPerMonth).orElse(0);

        double totalSpend = paymentRepository.findByUserId(userId).stream()
                .filter(p -> p.status() == PaymentStatus.COMPLETED)
                .mapToDouble(PaymentTransaction::amount)
                .sum();

        return new UserStats(
                user,
                totalWatches,
                uniqueMovies,
                averageRating,
                favoriteGenre,
                tier,
                user.getSubscription().getMoviesWatchedThisCycle(),
                monthlyQuota,
                user.getToWatchMovieIds().size(),
                totalSpend
        );
    }

    public List<UserStats> getAllUserStats() {
        return userRepository.findAll().stream()
                .map(u -> getUserStats(u.getId()))
                .toList();
    }

    public PlatformStats getPlatformStats() {
        List<Movie> movies = movieRepository.findAll();
        long totalViews = movies.stream().mapToLong(Movie::getViews).sum();

        double totalRevenue = paymentRepository.findAll().stream()
                .filter(p -> p.status() == PaymentStatus.COMPLETED)
                .mapToDouble(PaymentTransaction::amount)
                .sum();

        Movie mostWatched = movies.stream()
                .max(Comparator.comparingInt(Movie::getViews).thenComparingDouble(Movie::getImdbScore))
                .orElse(null);

        Movie highestRated = movies.stream()
                .max(Comparator.comparingDouble(Movie::getImdbScore).thenComparingDouble(Movie::getUserRating))
                .orElse(null);

        return new PlatformStats(
                userRepository.count(),
                adminRepository.count(),
                movies.size(),
                seriesRepository.count(),
                totalViews,
                watchRecordRepository.count(),
                totalRevenue,
                subscriptionService.getSubscriptionCountsByTier(),
                mostWatched,
                highestRated
        );
    }
}
