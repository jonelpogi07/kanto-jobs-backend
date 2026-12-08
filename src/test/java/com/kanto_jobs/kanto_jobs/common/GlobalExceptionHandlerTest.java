package com.kanto_jobs.kanto_jobs.common;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GlobalExceptionHandlerTest {
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void statusWithoutReasonStillReturnsItsStatus() {
        var res = handler.handle(new ResponseStatusException(HttpStatus.NOT_FOUND), new MockHttpServletRequest());
        assertEquals(404, res.getStatusCode().value());
        assertEquals("Not Found", res.getBody().get("message"));
    }

    @Test
    void missingEntityIsNotFound() {
        var res = handler.notFound(new NoSuchElementException(), new MockHttpServletRequest());
        assertEquals(404, res.getStatusCode().value());
    }
}
