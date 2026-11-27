package com.coditas.visitor.common;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Half-open time range [from, to). */
public record TimeRange(Instant from, Instant to) {

    /** The whole office-local day for {@code date}. */
    public static TimeRange ofDay(LocalDate date, ZoneId zone) {
        return new TimeRange(date.atStartOfDay(zone).toInstant(), date.plusDays(1).atStartOfDay(zone).toInstant());
    }

    /** Office-local days from {@code fromDate} to {@code toDate}, both inclusive. */
    public static TimeRange ofDays(LocalDate fromDate, LocalDate toDate, ZoneId zone) {
        if (toDate.isBefore(fromDate)) {
            throw new IllegalArgumentException("'to' date must not be before 'from' date");
        }
        return new TimeRange(fromDate.atStartOfDay(zone).toInstant(), toDate.plusDays(1).atStartOfDay(zone).toInstant());
    }
}
