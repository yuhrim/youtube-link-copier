package com.lemoncode.youtubelinkcopier;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds a YouTube link inside arbitrary shared text and reduces it to a minimal,
 * working URL: https, canonical host, no tracking parameters.
 *
 * Pure Java on purpose: no android.* classes, so it is unit-testable on a desktop JVM.
 */
public final class YouTubeUrlNormalizer {

    static final String CANONICAL_HOST = "www.youtube.com";

    /** Optional scheme + optional subdomain + one of the three YouTube domains + optional path. */
    private static final Pattern CANDIDATE = Pattern.compile(
            "(?i)(?<![\\w.@-])(?:(?:https?)://)?(?:(?:www|m|music)\\.)?"
                    + "(?:youtube\\.com|youtu\\.be|youtube-nocookie\\.com)(?::\\d+)?(?:/[^\\s]*)?"
    );

    private static final String TRAILING_JUNK = ".,;:!?'\"»«…)]}>*";

    private static final Pattern VIDEO_ID = Pattern.compile("[A-Za-z0-9_-]{11}");
    private static final Pattern PLAYLIST_ID = Pattern.compile("[A-Za-z0-9_-]{2,100}");
    private static final Pattern CHANNEL_ID = Pattern.compile("[A-Za-z0-9_-]{10,80}");
    private static final Pattern HANDLE = Pattern.compile("@[A-Za-z0-9._-]{2,60}");
    private static final Pattern TIME_VALUE = Pattern.compile("[0-9A-Za-z]{1,12}");

    /** Channel sub-pages that are meaningful parts of the address. */
    private static final Set<String> CHANNEL_SECTIONS = new HashSet<>(Arrays.asList(
            "videos", "shorts", "playlists", "streams", "live", "featured", "about",
            "community", "podcasts", "courses", "releases", "store", "posts"
    ));

    private YouTubeUrlNormalizer() {
    }

    /**
     * Returns the normalized URL of the first YouTube link found in {@code text},
     * or {@code null} when the text holds no supported YouTube link.
     */
    public static String findAndNormalize(String text) {
        if (text == null || text.isEmpty()) {
            return null;
        }
        Matcher matcher = CANDIDATE.matcher(text);
        while (matcher.find()) {
            String candidate = stripTrailingJunk(matcher.group());
            if (candidate.isEmpty()) {
                continue;
            }
            String normalized = normalize(candidate);
            if (normalized != null) {
                return normalized;
            }
        }
        return null;
    }

    /**
     * Normalizes a single URL. Returns {@code null} when it is not a supported YouTube address.
     */
    public static String normalize(String rawUrl) {
        if (rawUrl == null) {
            return null;
        }
        String url = rawUrl.trim();
        if (url.isEmpty()) {
            return null;
        }

        String lower = url.toLowerCase(Locale.ROOT);
        if (lower.startsWith("//")) {
            url = "https:" + url;
        } else if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            if (!looksLikeBareYouTubeHost(lower)) {
                return null; // other schemes (ftp:, javascript:, ...) are not ours
            }
            url = "https://" + url;
        }

        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException e) {
            return null;
        }

        String scheme = uri.getScheme();
        if (scheme == null) {
            return null;
        }
        scheme = scheme.toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https")) {
            return null;
        }

        String host = uri.getHost();
        if (host == null) {
            return null;
        }
        host = host.toLowerCase(Locale.ROOT);
        if (host.endsWith(".")) {
            host = host.substring(0, host.length() - 1);
        }

        boolean shortHost = host.equals("youtu.be") || host.equals("www.youtu.be") || host.equals("m.youtu.be");
        boolean fullHost = host.equals("youtube.com") || host.equals("www.youtube.com")
                || host.equals("m.youtube.com") || host.equals("music.youtube.com")
                || host.equals("youtube-nocookie.com") || host.equals("www.youtube-nocookie.com");
        if (!shortHost && !fullHost) {
            return null;
        }

        List<String> segments = splitPath(uri.getRawPath());
        if (segments.isEmpty()) {
            return null;
        }
        Map<String, String> params = parseQuery(uri.getRawQuery());

        String first = segments.get(0).toLowerCase(Locale.ROOT);

        // youtu.be/VIDEO_ID
        if (shortHost) {
            return buildVideo(segments.get(0), false, timeParam(params));
        }

        if (first.equals("watch")) {
            String video = params.get("v");
            if (video != null && VIDEO_ID.matcher(video).matches()) {
                return buildVideo(video, false, timeParam(params));
            }
            String list = params.get("list");
            if (list != null && PLAYLIST_ID.matcher(list).matches()) {
                return buildPlaylist(list);
            }
            return null;
        }

        if (first.equals("shorts")) {
            if (segments.size() > 1 && VIDEO_ID.matcher(segments.get(1)).matches()) {
                return buildVideo(segments.get(1), true, timeParam(params));
            }
            return null;
        }

        if (first.equals("embed") || first.equals("v") || first.equals("e") || first.equals("live")) {
            if (segments.size() > 1 && VIDEO_ID.matcher(segments.get(1)).matches()) {
                return buildVideo(segments.get(1), false, timeParam(params));
            }
            return null;
        }

        if (first.equals("playlist")) {
            String list = params.get("list");
            if (list != null && PLAYLIST_ID.matcher(list).matches()) {
                return buildPlaylist(list);
            }
            return null;
        }

        return buildChannel(first, segments);
    }

    private static boolean looksLikeBareYouTubeHost(String lower) {
        return lower.startsWith("youtube.com/") || lower.startsWith("www.youtube.com/")
                || lower.startsWith("m.youtube.com/") || lower.startsWith("music.youtube.com/")
                || lower.startsWith("youtu.be/") || lower.startsWith("www.youtu.be/")
                || lower.startsWith("youtube-nocookie.com/") || lower.startsWith("www.youtube-nocookie.com/");
    }

    private static String buildVideo(String videoId, boolean shorts, String time) {
        StringBuilder sb = new StringBuilder("https://").append(CANONICAL_HOST);
        sb.append(shorts ? "/shorts/" : "/watch?v=").append(videoId);
        if (time != null) {
            sb.append(shorts ? "?t=" : "&t=").append(time);
        }
        return sb.toString();
    }

    private static String buildPlaylist(String listId) {
        return "https://" + CANONICAL_HOST + "/playlist?list=" + listId;
    }

    private static String buildChannel(String first, List<String> segments) {
        StringBuilder sb = new StringBuilder("https://").append(CANONICAL_HOST);
        String section;
        if (first.startsWith("@")) {
            String handle = segments.get(0);
            if (!HANDLE.matcher(handle).matches()) {
                return null;
            }
            sb.append('/').append(handle);
            section = segments.size() > 1 ? segments.get(1) : null;
        } else if (first.equals("channel")) {
            if (segments.size() < 2 || !CHANNEL_ID.matcher(segments.get(1)).matches()) {
                return null;
            }
            sb.append("/channel/").append(segments.get(1));
            section = segments.size() > 2 ? segments.get(2) : null;
        } else if (first.equals("c") || first.equals("user")) {
            if (segments.size() < 2 || segments.get(1).isEmpty()) {
                return null;
            }
            sb.append('/').append(first).append('/').append(encodeSegment(segments.get(1)));
            section = segments.size() > 2 ? segments.get(2) : null;
        } else {
            return null;
        }

        if (section != null) {
            String canonicalSection = section.toLowerCase(Locale.ROOT);
            if (CHANNEL_SECTIONS.contains(canonicalSection)) {
                sb.append('/').append(canonicalSection);
            }
        }
        return sb.toString();
    }

    private static String timeParam(Map<String, String> params) {
        String t = params.get("t");
        if (t == null) {
            t = params.get("start");
        }
        if (t != null && TIME_VALUE.matcher(t).matches()) {
            return t;
        }
        return null;
    }

    private static String stripTrailingJunk(String value) {
        int end = value.length();
        while (end > 0 && TRAILING_JUNK.indexOf(value.charAt(end - 1)) >= 0) {
            end--;
        }
        return value.substring(0, end);
    }

    /** Splits a raw path into decoded segments, dropping empties. */
    private static List<String> splitPath(String rawPath) {
        List<String> out = new ArrayList<>();
        if (rawPath == null || rawPath.isEmpty() || rawPath.equals("/")) {
            return out;
        }
        for (String part : rawPath.split("/")) {
            if (!part.isEmpty()) {
                out.add(percentDecode(part));
            }
        }
        return out;
    }

    private static Map<String, String> parseQuery(String rawQuery) {
        Map<String, String> out = new LinkedHashMap<>();
        if (rawQuery == null || rawQuery.isEmpty()) {
            return out;
        }
        for (String pair : rawQuery.split("&")) {
            if (pair.isEmpty()) {
                continue;
            }
            int eq = pair.indexOf('=');
            String key = eq >= 0 ? pair.substring(0, eq) : pair;
            String value = eq >= 0 ? pair.substring(eq + 1) : "";
            key = percentDecode(key).toLowerCase(Locale.ROOT);
            if (!key.isEmpty() && !out.containsKey(key)) {
                out.put(key, percentDecode(value));
            }
        }
        return out;
    }

    /** Percent-decoder that, unlike URLDecoder, leaves '+' untouched (valid in a path/query value). */
    private static String percentDecode(String input) {
        if (input.indexOf('%') < 0) {
            return input;
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(input.length());
        int i = 0;
        while (i < input.length()) {
            char c = input.charAt(i);
            if (c == '%' && i + 2 < input.length()) {
                int hi = Character.digit(input.charAt(i + 1), 16);
                int lo = Character.digit(input.charAt(i + 2), 16);
                if (hi >= 0 && lo >= 0) {
                    bytes.write((hi << 4) + lo);
                    i += 3;
                    continue;
                }
            }
            int codePoint = input.codePointAt(i);
            byte[] encoded = new String(Character.toChars(codePoint)).getBytes(StandardCharsets.UTF_8);
            bytes.write(encoded, 0, encoded.length);
            i += Character.charCount(codePoint);
        }
        return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
    }

    /** Percent-encodes a path segment, keeping '@' (channel handles) readable. */
    static String encodeSegment(String segment) {
        StringBuilder sb = new StringBuilder();
        for (byte b : segment.getBytes(StandardCharsets.UTF_8)) {
            int c = b & 0xFF;
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                    || c == '-' || c == '_' || c == '.' || c == '~' || c == '@' || c == '+') {
                sb.append((char) c);
            } else {
                sb.append('%');
                sb.append(Character.toUpperCase(Character.forDigit((c >> 4) & 0xF, 16)));
                sb.append(Character.toUpperCase(Character.forDigit(c & 0xF, 16)));
            }
        }
        return sb.toString();
    }
}
