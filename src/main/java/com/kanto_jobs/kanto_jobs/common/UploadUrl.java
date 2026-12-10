package com.kanto_jobs.kanto_jobs.common;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;

/** Stored document/image links must point at our own Cloudinary uploads. */
@Component
public class UploadUrl {
    private static final String HOST = "res.cloudinary.com";
    private static final String MSG = "Upload the file again — the link isn't from our uploads";
    // Set once at startup from cloudinary.url (cloudinary://key:secret@CLOUD). Blank in plain unit tests.
    private static volatile String configuredCloud = "";

    @Value("${cloudinary.url:}")
    private String cloudinaryUrl;

    @PostConstruct
    void init() { configure(cloudinaryUrl); }

    /** Public so tests that share a JVM with a Spring context can pin the cloud name. */
    public static void configure(String cloudinaryUrl) { configuredCloud = cloudNameOf(cloudinaryUrl); }

    /** Cloud name = the part after '@' in the Cloudinary URL; never touches key/secret. */
    public static String cloudNameOf(String cloudinaryUrl) {
        if (cloudinaryUrl == null) return "";
        int at = cloudinaryUrl.lastIndexOf('@');
        if (at < 0) return "";
        String s = cloudinaryUrl.substring(at + 1);
        int end = s.length();
        for (char c : new char[]{'?', '/'}) { int i = s.indexOf(c); if (i >= 0 && i < end) end = i; }
        return s.substring(0, end);
    }

    public static void requireUploadUrl(String url, boolean required) {
        requireUploadUrl(url, required, configuredCloud);
    }

    /** shortcut: blank cloudName skips only the /<cloud>/ path check (https + host still enforced); in prod it is always set. */
    public static void requireUploadUrl(String url, boolean required, String cloudName) {
        if (url == null || url.isBlank()) {
            if (required) throw bad();
            return;
        }
        try {
            URI u = new URI(url.trim());
            boolean cloudOk = cloudName == null || cloudName.isBlank()
                    || (u.getRawPath() != null && u.getRawPath().startsWith("/" + cloudName + "/"));
            if ("https".equals(u.getScheme()) && HOST.equals(u.getHost()) && u.getRawUserInfo() == null && cloudOk) return;
        } catch (java.net.URISyntaxException ignored) { }
        throw bad();
    }

    private static ResponseStatusException bad() { return new ResponseStatusException(HttpStatus.BAD_REQUEST, MSG); }
}
