package kr.ac.syu.hnv.domain.member.service;

import kr.ac.syu.hnv.global.common.Texts;
import kr.ac.syu.hnv.global.exception.CustomException;

import java.net.URI;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

/** 프로필 링크는 HTTPS여야 하고, LinkedIn과 Google Scholar는 실제 서비스 주소여야 한다. */
final class ProfileUrlValidator {

    private static final Set<String> SCHOLAR_HOSTS = Set.of("scholar.google.com", "scholar.google.co.kr");

    private ProfileUrlValidator() {
    }

    static void requireWebsite(String url) {
        require(url, "website", uri -> true);
    }

    static void requireLinkedin(String url) {
        require(url, "linkedin", uri -> host(uri).equals("linkedin.com") || host(uri).endsWith(".linkedin.com"));
    }

    static void requireScholar(String url) {
        require(url, "scholar", uri -> SCHOLAR_HOSTS.contains(host(uri))
                && "/citations".equals(uri.getPath()) && hasUser(uri.getQuery()));
    }

    private static void require(String url, String kind, Predicate<URI> rule) {
        if (Texts.isBlank(url)) {
            return;
        }
        if (!isValid(url, rule)) {
            throw CustomException.invalid("Invalid HTTPS " + kind + " profile URL.");
        }
    }

    private static boolean isValid(String url, Predicate<URI> rule) {
        try {
            URI uri = URI.create(url);
            return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null
                    && uri.getRawUserInfo() == null && rule.test(uri);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static String host(URI uri) {
        return uri.getHost().toLowerCase(Locale.ROOT);
    }

    private static boolean hasUser(String query) {
        return query != null && Arrays.stream(query.split("&"))
                .anyMatch(parameter -> parameter.startsWith("user=") && parameter.length() > 5);
    }
}
