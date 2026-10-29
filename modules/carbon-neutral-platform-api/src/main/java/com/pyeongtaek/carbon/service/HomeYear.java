package com.pyeongtaek.carbon.service;

import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Calendar-year reporting: past years end on December 31, current year ends today. */
public final class HomeYear {
    private HomeYear() {}
    public static int resolve(Integer requested, LocalDate today) {
        int year = requested == null ? today.getYear() : requested;
        if (year < 1900 || year > today.getYear())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid reporting year");
        return year;
    }
    public static LocalDate today() { return LocalDate.now(ZoneId.of("Asia/Seoul")); }
    public static LocalDate endDate(int year, LocalDate today) {
        return year == today.getYear() ? today : LocalDate.of(year, 12, 31);
    }
}
