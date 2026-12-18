package com.kanto_jobs.kanto_jobs.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;

class ExpoPushClientTest {

    @Test
    void mapsTicketErrors() throws Exception {
        ExpoPushClient client = spy(new ExpoPushClient(new ObjectMapper(), ""));
        doReturn("{\"data\":[{\"status\":\"ok\"},{\"status\":\"error\",\"details\":{\"error\":\"DeviceNotRegistered\"}}]}")
                .when(client).post(anyString());

        List<String> result = client.send(List.of(
                new ExpoPushClient.ExpoMessage("ExponentPushToken[a]", "t", "b", "chat", Map.of("link", "/x"), 1, "high"),
                new ExpoPushClient.ExpoMessage("ExponentPushToken[b]", "t", "b", "chat", Map.of("link", "/x"), 1, "high")));

        assertEquals(List.of("ok", "DeviceNotRegistered"), result);
    }
}
