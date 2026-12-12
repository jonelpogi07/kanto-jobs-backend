package com.kanto_jobs.kanto_jobs.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kanto_jobs.kanto_jobs.common.GeoUtil;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class RoadDistanceServiceTest {
    private final HttpClient http = mock(HttpClient.class);
    private final RoadDistanceService service = new RoadDistanceService(new ObjectMapper(), http);

    @SuppressWarnings("unchecked")
    private void respond(int status, String body) throws Exception {
        HttpResponse<String> res = mock(HttpResponse.class);
        when(res.statusCode()).thenReturn(status);
        when(res.body()).thenReturn(body);
        when(http.send(any(), any(HttpResponse.BodyHandler.class))).thenReturn(res);
    }

    @Test
    void okRouteUsesOsrmMeters() throws Exception {
        respond(200, "{\"code\":\"Ok\",\"routes\":[{\"distance\":3040}]}");
        var d = service.distance(10.0, 120.0, 10.02, 120.02);
        assertEquals(3.04, d.km(), 1e-9);
        assertFalse(d.estimated());
    }

    @Test
    void noRouteFallsBackToHaversineTimes1_3() throws Exception {
        respond(200, "{\"code\":\"NoRoute\"}");
        assertFallback();
    }

    @Test
    void ioErrorFallsBack() throws Exception {
        when(http.send(any(), any(HttpResponse.BodyHandler.class))).thenThrow(new IOException("down"));
        assertFallback();
    }

    @Test
    void timeoutFallsBack() throws Exception {
        when(http.send(any(), any(HttpResponse.BodyHandler.class))).thenThrow(new HttpTimeoutException("slow"));
        assertFallback();
    }

    @Test
    void garbageBodyFallsBack() throws Exception {
        respond(200, "<html>");
        assertFallback();
    }

    @Test
    void samePinIsZeroWithoutCallingOsrm() throws Exception {
        var d = service.distance(10.0, 120.0, 10.0, 120.0);
        assertEquals(0.0, d.km());
        assertFalse(d.estimated());
        verifyNoInteractions(http);
    }

    private void assertFallback() {
        var d = service.distance(10.0, 120.0, 10.02, 120.02);
        assertEquals(GeoUtil.haversineKm(10.0, 120.0, 10.02, 120.02) * 1.3, d.km(), 1e-9);
        assertTrue(d.estimated());
    }
}
