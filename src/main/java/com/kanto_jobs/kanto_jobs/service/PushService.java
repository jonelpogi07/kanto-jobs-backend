package com.kanto_jobs.kanto_jobs.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kanto_jobs.kanto_jobs.domain.Notification;
import com.kanto_jobs.kanto_jobs.domain.PushSubscription;
import com.kanto_jobs.kanto_jobs.domain.User;
import com.kanto_jobs.kanto_jobs.repository.PushSubscriptionRepository;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.security.Security;
import java.util.Map;

@Slf4j
@Service
public class PushService {
    private final PushSubscriptionRepository repository;
    private final ObjectMapper mapper;
    private final String publicKey;
    private final String privateKey;
    private final String subject;
    private nl.martijndwars.webpush.PushService client;

    public PushService(PushSubscriptionRepository repository, ObjectMapper mapper,
                       @Value("${push.vapid.public:}") String publicKey,
                       @Value("${push.vapid.private:}") String privateKey,
                       @Value("${push.vapid.subject:}") String subject) {
        this.repository = repository;
        this.mapper = mapper;
        this.publicKey = publicKey;
        this.privateKey = privateKey;
        this.subject = subject;
    }

    @PostConstruct
    void init() {
        if (!hasKeys()) return;
        try {
            if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
                Security.addProvider(new BouncyCastleProvider());
            }
            client = new nl.martijndwars.webpush.PushService(publicKey, privateKey, subject);
        } catch (Exception e) {
            log.warn("Web push disabled: invalid VAPID configuration", e);
            client = null;
        }
    }

    public boolean isEnabled() {
        return hasKeys() && client != null;
    }

    private boolean hasKeys() {
        return publicKey != null && !publicKey.isBlank() && privateKey != null && !privateKey.isBlank();
    }

    public String getPublicKey() {
        return isEnabled() ? publicKey : "";
    }

    /** Pushes to every subscription of the notification's user; never throws. */
    public void sendTo(Notification n) {
        push(n.getUser(), Map.of(
                "title", nz(n.getTitle()),
                "body", nz(n.getBody()),
                "link", nz(n.getLink())), "notification " + n.getId());
    }

    /** Pushes a chat message to every subscription of the recipient; no notifications row. Never throws. */
    public void sendChat(User recipient, String title, String body, String link, String tag) {
        push(recipient, Map.of(
                "title", nz(title),
                "body", nz(body),
                "link", nz(link),
                "tag", nz(tag),
                "kind", "chat"), "chat " + tag);
    }

    private void push(User user, Map<String, String> fields, String what) {
        if (!hasKeys()) return; // callers gate on isEnabled(); send() itself no-ops without a client
        try {
            String payload = mapper.writeValueAsString(fields);
            for (PushSubscription s : repository.findByUserId(user.getId())) {
                if (!PushEndpointValidator.isValid(s.getEndpoint())) {
                    log.warn("Skipping push to subscription {}: endpoint not allowed", s.getId());
                    continue;
                }
                try {
                    int status = send(s, payload);
                    if (status == 404 || status == 410) repository.deleteByEndpoint(s.getEndpoint());
                    else if (status >= 400) log.warn("Push to subscription {} failed with HTTP {}", s.getId(), status);
                } catch (Exception e) {
                    log.warn("Push to subscription {} failed: {}", s.getId(), e.toString());
                }
            }
        } catch (Exception e) {
            log.warn("Push for {} failed: {}", what, e.toString());
        }
    }

    private static String nz(String v) {
        return v == null ? "" : v;
    }

    /** Performs the HTTP call; returns the push service's status code. */
    int send(PushSubscription s, String payload) throws Exception {
        if (client == null) return 0;
        var req = new nl.martijndwars.webpush.Notification(s.getEndpoint(), s.getP256dh(), s.getAuth(), payload);
        // The library prepares the encrypted, VAPID-signed request; we send it with the JDK client because the
        // library's bundled async client sends no SNI and fails TLS against fcm.googleapis.com on Java 17.
        var post = client.preparePost(req, nl.martijndwars.webpush.Encoding.AES128GCM);
        var builder = java.net.http.HttpRequest.newBuilder(java.net.URI.create(s.getEndpoint()))
                .timeout(java.time.Duration.ofSeconds(10))
                .POST(java.net.http.HttpRequest.BodyPublishers.ofByteArray(
                        post.getEntity().getContent().readAllBytes()));
        for (var h : post.getAllHeaders()) {
            String name = h.getName();
            if (name.equalsIgnoreCase("Content-Length") || name.equalsIgnoreCase("Host")
                    || name.equalsIgnoreCase("Connection")) continue;
            builder.header(name, h.getValue());
        }
        return HTTP.send(builder.build(), java.net.http.HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private static final java.net.http.HttpClient HTTP = java.net.http.HttpClient.newBuilder()
            .connectTimeout(java.time.Duration.ofSeconds(10)).build();
}
