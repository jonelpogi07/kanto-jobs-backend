package com.kanto_jobs.kanto_jobs.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kanto_jobs.kanto_jobs.common.GeoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;

/** Road distance via public OSRM; any failure falls back to haversine x 1.3, flagged estimated. */
@Service
public class RoadDistanceService {
    public record RoadDistance(double km, boolean estimated) {}

    private static final Duration TIMEOUT = Duration.ofSeconds(2);

    private final ObjectMapper mapper;
    private final HttpClient http;

    @Autowired
    public RoadDistanceService(ObjectMapper mapper) {
        this(mapper, HttpClient.newBuilder().connectTimeout(TIMEOUT).build());
    }

    RoadDistanceService(ObjectMapper mapper, HttpClient http) {
        this.mapper = mapper;
        this.http = http;
    }

    public RoadDistance distance(double fromLat, double fromLng, double toLat, double toLng) {
        if (fromLat == toLat && fromLng == toLng) return new RoadDistance(0.0, false);
        try {
            String url = String.format(Locale.ROOT,
                "https://router.project-osrm.org/route/v1/driving/%f,%f;%f,%f?overview=false",
                fromLng, fromLat, toLng, toLat);
            HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(TIMEOUT)
                .header("User-Agent", "KantoJobs/1.0 (delivery fee quote)")
                .GET().build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() == 200) {
                JsonNode root = mapper.readTree(res.body());
                JsonNode meters = root.path("routes").path(0).path("distance");
                if ("Ok".equals(root.path("code").asText()) && meters.isNumber()) {
                    return new RoadDistance(meters.asDouble() / 1000.0, false);
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            // IO, timeout, bad JSON: fall through to the estimate
        }
        return new RoadDistance(GeoUtil.haversineKm(fromLat, fromLng, toLat, toLng) * 1.3, true);
    }
}
