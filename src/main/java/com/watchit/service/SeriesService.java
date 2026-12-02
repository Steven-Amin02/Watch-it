package com.watchit.service;

import com.watchit.domain.model.Movie;
import com.watchit.domain.model.Series;
import com.watchit.domain.validation.Validators;
import com.watchit.exception.DuplicateResourceException;
import com.watchit.exception.ResourceNotFoundException;
import com.watchit.repository.MovieRepository;
import com.watchit.repository.SeriesRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Manages curated movie series and franchises.
 */
public final class SeriesService {
    private final SeriesRepository seriesRepository;
    private final MovieRepository movieRepository;
    private final IdGenerator idGenerator;
    private final Clock clock;

    public SeriesService(
            SeriesRepository seriesRepository,
            MovieRepository movieRepository,
            IdGenerator idGenerator,
            Clock clock
    ) {
        this.seriesRepository = Objects.requireNonNull(seriesRepository);
        this.movieRepository = Objects.requireNonNull(movieRepository);
        this.idGenerator = Objects.requireNonNull(idGenerator);
        this.clock = Objects.requireNonNull(clock);
    }

    public record SeriesDetails(Series series, List<Movie> movies) {
    }

    public Series createSeries(String name, String description, LocalDate releaseDate) {
        String cleanName = Validators.requireNonBlank(name, "Series name");
        Validators.validateNotFutureDate(releaseDate, LocalDate.now(clock), "Series release date");

        if (seriesRepository.findByNameIgnoreCase(cleanName).isPresent()) {
            throw new DuplicateResourceException("A series named '" + cleanName + "' already exists.");
        }

        String id = idGenerator.nextId("S", seriesRepository::existsById);
        Series series = new Series(id, cleanName, description, releaseDate);
        return seriesRepository.save(series);
    }

    public Series addMovieToSeries(String seriesId, String movieId) {
        Series series = getSeriesById(seriesId);
        if (!movieRepository.existsById(movieId)) {
            throw new ResourceNotFoundException("Movie not found with ID: " + movieId);
        }
        series.addMovieId(movieId);
        return seriesRepository.save(series);
    }

    public Series removeMovieFromSeries(String seriesId, String movieId) {
        Series series = getSeriesById(seriesId);
        series.removeMovieId(movieId);
        return seriesRepository.save(series);
    }

    public void deleteSeries(String seriesId) {
        if (!seriesRepository.deleteById(seriesId)) {
            throw new ResourceNotFoundException("Series not found with ID: " + seriesId);
        }
    }

    public List<Series> listAllSeries() {
        return seriesRepository.findAll();
    }

    public Series getSeriesById(String seriesId) {
        return seriesRepository.findById(seriesId)
                .orElseThrow(() -> new ResourceNotFoundException("Series not found with ID: " + seriesId));
    }

    public SeriesDetails getSeriesDetails(String seriesId) {
        Series series = getSeriesById(seriesId);
        List<Movie> movies = series.getMovieIds().stream()
                .map(movieRepository::findById)
                .flatMap(Optional::stream)
                .toList();
        return new SeriesDetails(series, movies);
    }
}
