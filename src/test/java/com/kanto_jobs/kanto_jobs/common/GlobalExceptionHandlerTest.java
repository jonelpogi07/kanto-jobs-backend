package com.kanto_jobs.kanto_jobs.common;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

import java.util.NoSuchElementException;

import org.springframework.http.HttpMethod;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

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

    @Test
    void unreadableBodyIsBadRequest() {
        var res = handler.badRequest(new HttpMessageNotReadableException("x", new MockHttpInputMessage(new byte[0])), new MockHttpServletRequest());
        assertEquals(400, res.getStatusCode().value());
        assertEquals("Request body is invalid", res.getBody().get("message"));
    }

    @Test
    void typeMismatchIsBadRequest() {
        var ex = new MethodArgumentTypeMismatchException("abc", Long.class, "id", null, new NumberFormatException());
        var res = handler.badRequest(ex, new MockHttpServletRequest());
        assertEquals(400, res.getStatusCode().value());
        assertEquals("Invalid value for id", res.getBody().get("message"));
    }

    @Test
    void unknownRouteIsNotFound() {
        var res = handler.noRoute(new NoResourceFoundException(HttpMethod.GET, "api/v1/nope"), new MockHttpServletRequest());
        assertEquals(404, res.getStatusCode().value());
    }
}
