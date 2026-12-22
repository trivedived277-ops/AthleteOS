package com.athleteos.service;

import com.athleteos.dto.TournamentDtos.ResultResponse;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TournamentServiceTest {

    @Test
    void acceptsValidTournamentDates() {
        LocalDate start = LocalDate.of(2027, 3, 10);
        LocalDate end = LocalDate.of(2027, 3, 12);
        LocalDateTime deadline = LocalDateTime.of(2027, 3, 10, 23, 59);
        assertDoesNotThrow(() -> TournamentService.validateDates(start, end, deadline));
    }

    @Test
    void rejectsEndDateBeforeStartDate() {
        LocalDate start = LocalDate.of(2027, 3, 10);
        LocalDate end = LocalDate.of(2027, 3, 9);
        LocalDateTime deadline = LocalDateTime.of(2027, 3, 1, 18, 0);
        assertThrows(IllegalArgumentException.class,
            () -> TournamentService.validateDates(start, end, deadline));
    }

    @Test
    void rejectsDeadlineAfterStartDate() {
        LocalDate start = LocalDate.of(2027, 3, 10);
        LocalDate end = LocalDate.of(2027, 3, 12);
        LocalDateTime deadline = LocalDateTime.of(2027, 3, 11, 0, 0);
        assertThrows(IllegalArgumentException.class,
            () -> TournamentService.validateDates(start, end, deadline));
    }

    @Test
    void ordersStandingsByRankingThenScoreDescending() {
        ResultResponse a = new ResultResponse(1L, 1L, 1L, "Open", 1L, "Zoe", new BigDecimal("88"), 2, null, null);
        ResultResponse b = new ResultResponse(2L, 2L, 1L, "Open", 2L, "Alex", new BigDecimal("95"), 1, null, null);
        ResultResponse c = new ResultResponse(3L, 3L, 1L, "Open", 3L, "Maya", new BigDecimal("91"), null, null, null);
        ResultResponse d = new ResultResponse(4L, 4L, 1L, "Open", 4L, "Liam", new BigDecimal("94"), null, null, null);

        List<ResultResponse> sorted = List.of(a, b, c, d).stream()
            .sorted(TournamentService.standingComparator())
            .toList();

        assertEquals(List.of("Alex", "Zoe", "Liam", "Maya"),
            sorted.stream().map(ResultResponse::athleteName).toList());
    }
}
