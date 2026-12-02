package com.watchit.service;

import com.watchit.domain.model.Admin;
import com.watchit.domain.model.CastMember;
import com.watchit.domain.model.Director;
import com.watchit.domain.model.Language;
import com.watchit.domain.model.Movie;
import com.watchit.domain.model.Plan;
import com.watchit.domain.model.PlanTier;
import com.watchit.domain.model.Series;
import com.watchit.domain.model.Subscription;
import com.watchit.domain.model.User;
import com.watchit.repository.AdminRepository;
import com.watchit.repository.MovieRepository;
import com.watchit.repository.PlanRepository;
import com.watchit.repository.SeriesRepository;
import com.watchit.repository.UserRepository;
import com.watchit.security.PasswordHasher;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Idempotently initializes default subscription plans and starter catalog data on first launch.
 */
public final class SeedDataService {
    private final PlanRepository planRepository;
    private final AdminRepository adminRepository;
    private final UserRepository userRepository;
    private final MovieRepository movieRepository;
    private final SeriesRepository seriesRepository;
    private final PasswordHasher passwordHasher;
    private final Clock clock;

    public SeedDataService(
            PlanRepository planRepository,
            AdminRepository adminRepository,
            UserRepository userRepository,
            MovieRepository movieRepository,
            SeriesRepository seriesRepository,
            PasswordHasher passwordHasher,
            Clock clock
    ) {
        this.planRepository = Objects.requireNonNull(planRepository);
        this.adminRepository = Objects.requireNonNull(adminRepository);
        this.userRepository = Objects.requireNonNull(userRepository);
        this.movieRepository = Objects.requireNonNull(movieRepository);
        this.seriesRepository = Objects.requireNonNull(seriesRepository);
        this.passwordHasher = Objects.requireNonNull(passwordHasher);
        this.clock = Objects.requireNonNull(clock);
    }

    public void seedIfEmpty() {
        ensureDefaultPlans();

        if (adminRepository.count() == 0 && userRepository.count() == 0 && movieRepository.count() == 0) {
            seedStarterAccounts();
            seedStarterCatalog();
        }
    }

    public void ensureDefaultPlans() {
        if (!planRepository.existsById(PlanTier.NONE)) {
            planRepository.save(new Plan(
                    PlanTier.NONE, 0, 0.0, "None", 0, 0, "No streaming access"));
        }
        if (!planRepository.existsById(PlanTier.BASIC)) {
            planRepository.save(new Plan(
                    PlanTier.BASIC, 5, 10.0, "SD", 2, 0, "Standard library access"));
        }
        if (!planRepository.existsById(PlanTier.STANDARD)) {
            planRepository.save(new Plan(
                    PlanTier.STANDARD, 15, 20.0, "HD", 4, 2, "Expanded library, HD streaming, family sharing"));
        }
        if (!planRepository.existsById(PlanTier.PREMIUM)) {
            planRepository.save(new Plan(
                    PlanTier.PREMIUM, 50, 35.0, "4K UHD", 10, 4, "Full library, 4K HDR, early releases, priority support"));
        }
    }

    private void seedStarterAccounts() {
        LocalDate today = LocalDate.now(clock);

        Admin defaultAdmin = new Admin(
                "A-10001",
                "admin",
                passwordHasher.hash("Admin@1234"),
                "admin@watchit.admin.com",
                "System",
                "Administrator"
        );
        adminRepository.save(defaultAdmin);

        User demoUser = new User(
                "U-10001",
                "alex",
                passwordHasher.hash("Watch@1234"),
                "alex@watchit.com",
                "Alex",
                "Morgan"
        );
        demoUser.setSubscription(Subscription.active(PlanTier.STANDARD, today, true));
        userRepository.save(demoUser);
    }

    private void seedStarterCatalog() {
        LocalDate today = LocalDate.now(clock);

        Director nolan = new Director("Christopher", "Nolan", "British", LocalDate.of(1970, 7, 30), "Male", "https://imdb.com/name/nm0634240");
        Director villeneuve = new Director("Denis", "Villeneuve", "Canadian", LocalDate.of(1967, 10, 3), "Male", "https://imdb.com/name/nm0898288");
        Director bong = new Director("Bong", "Joon-ho", "South Korean", LocalDate.of(1969, 9, 14), "Male", "https://imdb.com/name/nm0094435");
        Director darabont = new Director("Frank", "Darabont", "American", LocalDate.of(1959, 1, 28), "Male", "https://imdb.com/name/nm0001104");

        CastMember dicaprio = new CastMember("Leonardo", "DiCaprio", LocalDate.of(1974, 11, 11), "Male", "American");
        dicaprio.addAward("Academy Award for Best Actor");
        CastMember mcconaughey = new CastMember("Matthew", "McConaughey", LocalDate.of(1969, 11, 4), "Male", "American");
        CastMember bale = new CastMember("Christian", "Bale", LocalDate.of(1974, 1, 30), "Male", "British");
        CastMember chalamet = new CastMember("Timothee", "Chalamet", LocalDate.of(1995, 12, 27), "Male", "American");
        CastMember song = new CastMember("Song", "Kang-ho", LocalDate.of(1967, 1, 17), "Male", "South Korean");
        CastMember freeman = new CastMember("Morgan", "Freeman", LocalDate.of(1937, 6, 1), "Male", "American");

        Movie inception = new Movie("M-1001", "Inception", LocalDate.of(2010, 7, 16), 148, 8.8, "Sci-Fi", nolan, 160_000_000, 836_800_000, "https://watchit.cdn/posters/inception.jpg", "USA");
        inception.setLanguages(List.of(new Language("English", true, "US"), new Language("Arabic", false, "MENA"), new Language("Spanish", false, "ES")));
        inception.addCastMember(dicaprio);
        inception.setViews(420);
        inception.setUserRating(4.8);
        inception.setRatingCount(25);

        Movie interstellar = new Movie("M-1002", "Interstellar", LocalDate.of(2014, 11, 7), 169, 8.7, "Sci-Fi", nolan, 165_000_000, 731_000_000, "https://watchit.cdn/posters/interstellar.jpg", "USA");
        interstellar.setLanguages(List.of(new Language("English", true, "US"), new Language("French", false, "FR")));
        interstellar.addCastMember(mcconaughey);
        interstellar.setViews(510);
        interstellar.setUserRating(4.9);
        interstellar.setRatingCount(32);

        Movie darkKnight = new Movie("M-1003", "The Dark Knight", LocalDate.of(2008, 7, 18), 152, 9.0, "Action", nolan, 185_000_000, 1_006_000_000, "https://watchit.cdn/posters/dark-knight.jpg", "USA");
        darkKnight.setLanguages(List.of(new Language("English", true, "US"), new Language("German", false, "DE")));
        darkKnight.addCastMember(bale);
        darkKnight.setViews(640);
        darkKnight.setUserRating(4.9);
        darkKnight.setRatingCount(48);

        Movie dune = new Movie("M-1004", "Dune: Part Two", LocalDate.of(2024, 3, 1), 166, 8.5, "Sci-Fi", villeneuve, 190_000_000, 714_400_000, "https://watchit.cdn/posters/dune2.jpg", "USA");
        dune.setLanguages(List.of(new Language("English", true, "US"), new Language("Arabic", false, "MENA")));
        dune.addCastMember(chalamet);
        dune.setViews(310);
        dune.setUserRating(4.6);
        dune.setRatingCount(19);

        Movie parasite = new Movie("M-1005", "Parasite", LocalDate.of(2019, 5, 30), 132, 8.5, "Thriller", bong, 11_400_000, 263_100_000, "https://watchit.cdn/posters/parasite.jpg", "South Korea");
        parasite.setLanguages(List.of(new Language("Korean", true, "KR"), new Language("English", false, "US")));
        parasite.addCastMember(song);
        parasite.setViews(290);
        parasite.setUserRating(4.7);
        parasite.setRatingCount(21);

        Movie recentRelease = new Movie("M-1006", "Horizon Odyssey", today.minusDays(3), 124, 8.1, "Sci-Fi", villeneuve, 95_000_000, 210_000_000, "https://watchit.cdn/posters/horizon-odyssey.jpg", "Canada");
        recentRelease.setLanguages(List.of(new Language("English", true, "CA"), new Language("French", false, "CA")));
        recentRelease.addCastMember(chalamet);
        recentRelease.setViews(85);
        recentRelease.setUserRating(4.4);
        recentRelease.setRatingCount(8);

        Movie shawshank = new Movie("M-1007", "The Shawshank Redemption", LocalDate.of(1994, 9, 23), 142, 9.3, "Drama", darabont, 25_000_000, 73_300_000, "https://watchit.cdn/posters/shawshank.jpg", "USA");
        shawshank.setLanguages(List.of(new Language("English", true, "US"), new Language("Spanish", false, "ES")));
        shawshank.addCastMember(freeman);
        shawshank.setViews(580);
        shawshank.setUserRating(4.95);
        shawshank.setRatingCount(60);

        List.of(inception, interstellar, darkKnight, dune, parasite, recentRelease, shawshank)
                .forEach(movieRepository::save);

        Series nolanCollection = new Series(
                "S-1001",
                "Christopher Nolan Essentials",
                "Mind-bending blockbusters directed by Christopher Nolan.",
                LocalDate.of(2008, 7, 18)
        );
        nolanCollection.addMovieId(darkKnight.getId());
        nolanCollection.addMovieId(inception.getId());
        nolanCollection.addMovieId(interstellar.getId());
        seriesRepository.save(nolanCollection);
    }
}
