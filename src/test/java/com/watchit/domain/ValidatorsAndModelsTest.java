package com.watchit.domain;

import com.watchit.domain.model.CardBrand;
import com.watchit.domain.model.CastMember;
import com.watchit.domain.model.Director;
import com.watchit.domain.model.Movie;
import com.watchit.domain.model.PlanTier;
import com.watchit.domain.model.Subscription;
import com.watchit.domain.validation.Validators;
import com.watchit.exception.ValidationException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.*;

class ValidatorsAndModelsTest {

    @Test
    void cardValidationDetectsVisaMastercardAndRejectsInvalidLuhn() {
        assertEquals(CardBrand.VISA, Validators.detectAndValidateCardNumber("4532-0151-1283-0366"));
        assertEquals(CardBrand.MASTERCARD, Validators.detectAndValidateCardNumber("5425233430109903"));
        assertEquals("****-****-****-0366", Validators.maskCardNumber("4532 0151 1283 0366"));

        assertThrows(ValidationException.class, () -> Validators.detectAndValidateCardNumber("4532015112830367")); // bad Luhn
        assertThrows(ValidationException.class, () -> Validators.detectAndValidateCardNumber("378282246310005")); // Amex / 15 digits
        assertThrows(ValidationException.class, () -> Validators.validateCvv("12"));
        assertThrows(ValidationException.class, () -> Validators.validateCardExpiry(YearMonth.of(2020, 1), YearMonth.of(2026, 6)));
    }

    @Test
    void movieComputesProfitabilityAndRollingAverageUserRating() {
        Director director = new Director("Christopher", "Nolan", "British",
                LocalDate.of(1970, 7, 30), "Male", "https://imdb.com/name/nm0634240");
        Movie movie = new Movie("M-1", "Inception", LocalDate.of(2010, 7, 16),
                148, 8.8, "Sci-Fi", director, 160_000_000, 836_800_000, "", "USA");

        assertEquals(676_800_000.0, movie.getProfitability(), 0.01);

        movie.recordRating(5);
        movie.recordRating(4);
        assertEquals(2, movie.getRatingCount());
        assertEquals(4.5, movie.getUserRating(), 0.01);

        assertThrows(ValidationException.class, () -> movie.recordRating(6));
    }

    @Test
    void castMemberAndDirectorDoNotThrowNpeAndComputeMetadataCorrectly() {
        CastMember actor = new CastMember("Leonardo", "DiCaprio", LocalDate.of(1974, 11, 11), "Male", "American");
        assertEquals("Leonardo DiCaprio", actor.getFullName());

        Director director = new Director("Denis", "Villeneuve", "Canadian",
                LocalDate.of(1967, 10, 3), "Male", "https://example.com/denis");
        assertEquals("Denis Villeneuve", director.getFullName());
        assertEquals(58, director.computeAge(LocalDate.of(2026, 5, 1)));

        assertThrows(ValidationException.class, () -> director.setSocialMediaUrl("not-a-url"));
    }

    @Test
    void subscriptionTracksExpirationAndInstanceScopedMovieCounts() {
        LocalDate start = LocalDate.of(2026, 1, 1);
        Subscription sub1 = Subscription.active(PlanTier.BASIC, start, false);
        Subscription sub2 = Subscription.active(PlanTier.BASIC, start, false);

        sub1.incrementMoviesWatched();
        sub1.incrementMoviesWatched();
        assertEquals(2, sub1.getMoviesWatchedThisCycle());
        assertEquals(0, sub2.getMoviesWatchedThisCycle(), "Quota must be isolated per user instance");

        assertTrue(sub1.isActive(LocalDate.of(2026, 1, 15)));
        assertFalse(sub1.isExpiringSoon(LocalDate.of(2026, 1, 15)));
        assertTrue(sub1.isExpiringSoon(LocalDate.of(2026, 1, 29)));
        assertTrue(sub1.isExpired(LocalDate.of(2026, 2, 1)));
    }
}
