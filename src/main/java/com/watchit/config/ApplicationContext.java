package com.watchit.config;

import com.watchit.repository.AdminRepository;
import com.watchit.repository.MovieRepository;
import com.watchit.repository.PaymentRepository;
import com.watchit.repository.PlanRepository;
import com.watchit.repository.SeriesRepository;
import com.watchit.repository.UserRepository;
import com.watchit.repository.WatchRecordRepository;
import com.watchit.repository.json.JsonAdminRepository;
import com.watchit.repository.json.JsonMovieRepository;
import com.watchit.repository.json.JsonPaymentRepository;
import com.watchit.repository.json.JsonPlanRepository;
import com.watchit.repository.json.JsonSeriesRepository;
import com.watchit.repository.json.JsonUserRepository;
import com.watchit.repository.json.JsonWatchRecordRepository;
import com.watchit.security.PasswordHasher;
import com.watchit.security.Pbkdf2PasswordHasher;
import com.watchit.service.AdminAnalyticsService;
import com.watchit.service.AuthService;
import com.watchit.service.DiscoveryService;
import com.watchit.service.IdGenerator;
import com.watchit.service.MovieService;
import com.watchit.service.PaymentService;
import com.watchit.service.SeedDataService;
import com.watchit.service.SeriesService;
import com.watchit.service.SubscriptionService;
import com.watchit.service.WatchService;

import java.nio.file.Path;
import java.time.Clock;
import java.util.Objects;

/**
 * Manual dependency injection container wiring repositories, security, and services.
 * Avoids static mutable global state and enables clean isolated integration testing.
 */
public final class ApplicationContext {
    private final AppConfig config;
    private final Clock clock;
    private final PasswordHasher passwordHasher;
    private final IdGenerator idGenerator;

    private final UserRepository userRepository;
    private final AdminRepository adminRepository;
    private final MovieRepository movieRepository;
    private final SeriesRepository seriesRepository;
    private final PlanRepository planRepository;
    private final WatchRecordRepository watchRecordRepository;
    private final PaymentRepository paymentRepository;

    private final AuthService authService;
    private final MovieService movieService;
    private final SeriesService seriesService;
    private final DiscoveryService discoveryService;
    private final PaymentService paymentService;
    private final SubscriptionService subscriptionService;
    private final WatchService watchService;
    private final AdminAnalyticsService analyticsService;
    private final SeedDataService seedDataService;

    public ApplicationContext(AppConfig config) {
        this(config, Clock.systemDefaultZone());
    }

    public ApplicationContext(AppConfig config, Clock clock) {
        this.config = Objects.requireNonNull(config, "AppConfig cannot be null");
        this.clock = Objects.requireNonNull(clock, "Clock cannot be null");

        Path dataDir = config.dataDirectory();
        this.passwordHasher = new Pbkdf2PasswordHasher();
        this.idGenerator = new IdGenerator();

        this.userRepository = new JsonUserRepository(dataDir.resolve("users.json"));
        this.adminRepository = new JsonAdminRepository(dataDir.resolve("admins.json"));
        this.movieRepository = new JsonMovieRepository(dataDir.resolve("movies.json"));
        this.seriesRepository = new JsonSeriesRepository(dataDir.resolve("series.json"));
        this.planRepository = new JsonPlanRepository(dataDir.resolve("plans.json"));
        this.watchRecordRepository = new JsonWatchRecordRepository(dataDir.resolve("watch-records.json"));
        this.paymentRepository = new JsonPaymentRepository(dataDir.resolve("payments.json"));

        this.authService = new AuthService(userRepository, adminRepository, passwordHasher, idGenerator);
        this.movieService = new MovieService(movieRepository, idGenerator, clock);
        this.seriesService = new SeriesService(seriesRepository, movieRepository, idGenerator, clock);
        this.discoveryService = new DiscoveryService(movieRepository, watchRecordRepository);
        this.paymentService = new PaymentService(paymentRepository, idGenerator, clock);
        this.subscriptionService = new SubscriptionService(userRepository, planRepository, paymentService, clock);
        this.watchService = new WatchService(userRepository, movieRepository, planRepository, watchRecordRepository, idGenerator, clock);
        this.analyticsService = new AdminAnalyticsService(
                userRepository,
                adminRepository,
                movieRepository,
                seriesRepository,
                watchRecordRepository,
                paymentRepository,
                planRepository,
                subscriptionService
        );
        this.seedDataService = new SeedDataService(
                planRepository,
                adminRepository,
                userRepository,
                movieRepository,
                seriesRepository,
                passwordHasher,
                clock
        );
    }

    public void initialize() {
        seedDataService.seedIfEmpty();
    }

    public AppConfig getConfig() {
        return config;
    }

    public Clock getClock() {
        return clock;
    }

    public AuthService getAuthService() {
        return authService;
    }

    public MovieService getMovieService() {
        return movieService;
    }

    public SeriesService getSeriesService() {
        return seriesService;
    }

    public DiscoveryService getDiscoveryService() {
        return discoveryService;
    }

    public PaymentService getPaymentService() {
        return paymentService;
    }

    public SubscriptionService getSubscriptionService() {
        return subscriptionService;
    }

    public WatchService getWatchService() {
        return watchService;
    }

    public AdminAnalyticsService getAnalyticsService() {
        return analyticsService;
    }
}
