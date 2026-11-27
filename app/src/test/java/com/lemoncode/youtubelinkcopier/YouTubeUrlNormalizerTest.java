package com.lemoncode.youtubelinkcopier;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class YouTubeUrlNormalizerTest {

    private static final String VIDEO = "dQw4w9WgXcQ";

    private void ok(String input, String expected) {
        assertEquals(expected, YouTubeUrlNormalizer.findAndNormalize(input));
    }

    private void rejected(String input) {
        assertNull(YouTubeUrlNormalizer.findAndNormalize(input));
    }

    // 5.1 plain video, tracking parameters removed
    @Test
    public void plainVideoDropsTracking() {
        ok("https://www.youtube.com/watch?v=" + VIDEO + "&si=TRACKING_CODE",
                "https://www.youtube.com/watch?v=" + VIDEO);
    }

    @Test
    public void plainVideoDropsAllExtraParameters() {
        ok("https://www.youtube.com/watch?v=" + VIDEO
                        + "&feature=share&pp=ygUL&ab_channel=SomeChannel&si=abc&utm_source=x",
                "https://www.youtube.com/watch?v=" + VIDEO);
    }

    // 5.2 video inside a playlist -> standalone video link
    @Test
    public void videoInPlaylistBecomesVideoOnly() {
        ok("https://www.youtube.com/watch?v=" + VIDEO + "&list=PLabcdefghijklmnop&index=3&si=TRACKING_CODE",
                "https://www.youtube.com/watch?v=" + VIDEO);
    }

    // 5.3 Shorts keep their format
    @Test
    public void shortsKeepFormat() {
        ok("https://www.youtube.com/shorts/" + VIDEO + "?si=TRACKING_CODE",
                "https://www.youtube.com/shorts/" + VIDEO);
    }

    @Test
    public void shortsKeepStartTime() {
        ok("https://www.youtube.com/shorts/" + VIDEO + "?si=x&t=12",
                "https://www.youtube.com/shorts/" + VIDEO + "?t=12");
    }

    // 5.4 playlists keep list
    @Test
    public void playlistKeepsList() {
        ok("https://www.youtube.com/playlist?list=PLabcdefghijklmnop&si=TRACKING_CODE",
                "https://www.youtube.com/playlist?list=PLabcdefghijklmnop");
    }

    @Test
    public void playlistWithoutListIsRejected() {
        rejected("https://www.youtube.com/playlist?si=TRACKING_CODE");
    }

    // 5.5 channels
    @Test
    public void channelHandle() {
        ok("https://www.youtube.com/@SomeChannel?si=TRACKING_CODE",
                "https://www.youtube.com/@SomeChannel");
    }

    @Test
    public void channelHandleWithUnderscoreAndDot() {
        ok("https://www.youtube.com/@Mr.Beast_2/videos?si=abc",
                "https://www.youtube.com/@Mr.Beast_2/videos");
    }

    @Test
    public void channelId() {
        ok("https://www.youtube.com/channel/UC1234567890abcdefghijkl?si=x",
                "https://www.youtube.com/channel/UC1234567890abcdefghijkl");
    }

    @Test
    public void channelCustomName() {
        ok("https://www.youtube.com/c/SomeName/shorts",
                "https://www.youtube.com/c/SomeName/shorts");
    }

    @Test
    public void channelLegacyUser() {
        ok("http://m.youtube.com/user/SomeUser/playlists?feature=share",
                "https://www.youtube.com/user/SomeUser/playlists");
    }

    @Test
    public void channelUnknownSectionIsDropped() {
        ok("https://www.youtube.com/@SomeChannel/unknownthing",
                "https://www.youtube.com/@SomeChannel");
    }

    // 5.6 short links
    @Test
    public void shortLinkBecomesWatchUrl() {
        ok("https://youtu.be/" + VIDEO + "?si=TRACKING_CODE",
                "https://www.youtube.com/watch?v=" + VIDEO);
    }

    @Test
    public void shortLinkKeepsTime() {
        ok("https://youtu.be/" + VIDEO + "?t=1m30s&si=x",
                "https://www.youtube.com/watch?v=" + VIDEO + "&t=1m30s");
    }

    @Test
    public void shortLinkWithListDropsList() {
        ok("https://youtu.be/" + VIDEO + "?list=PLabcdefghijklmnop&index=2",
                "https://www.youtube.com/watch?v=" + VIDEO);
    }

    // 6. protocol / host normalisation
    @Test
    public void httpBecomesHttps() {
        ok("http://www.youtube.com/watch?v=" + VIDEO,
                "https://www.youtube.com/watch?v=" + VIDEO);
    }

    @Test
    public void mobileAndMusicHostsBecomeCanonical() {
        ok("https://m.youtube.com/watch?v=" + VIDEO, "https://www.youtube.com/watch?v=" + VIDEO);
        ok("https://music.youtube.com/watch?v=" + VIDEO + "&si=x",
                "https://www.youtube.com/watch?v=" + VIDEO);
        ok("https://youtube.com/watch?v=" + VIDEO, "https://www.youtube.com/watch?v=" + VIDEO);
    }

    @Test
    public void bareHostWithoutScheme() {
        ok("youtube.com/watch?v=" + VIDEO, "https://www.youtube.com/watch?v=" + VIDEO);
        ok("www.youtube.com/shorts/" + VIDEO, "https://www.youtube.com/shorts/" + VIDEO);
    }

    @Test
    public void embedAndNoCookieBecomeWatch() {
        ok("https://www.youtube.com/embed/" + VIDEO + "?rel=0",
                "https://www.youtube.com/watch?v=" + VIDEO);
        ok("https://www.youtube-nocookie.com/embed/" + VIDEO,
                "https://www.youtube.com/watch?v=" + VIDEO);
    }

    @Test
    public void startParameterIsKept() {
        ok("https://www.youtube.com/watch?v=" + VIDEO + "&start=42&si=x",
                "https://www.youtube.com/watch?v=" + VIDEO + "&t=42");
    }

    // 4. extraction out of arbitrary shared text
    @Test
    public void titleAroundUrlIsIgnored() {
        ok("Never Gonna Give You Up (Official Video)\nhttps://youtu.be/" + VIDEO + "?si=x\nSome channel",
                "https://www.youtube.com/watch?v=" + VIDEO);
    }

    @Test
    public void russianTitleAndUrl() {
        ok("Рик Эстли — Never Gonna Give You Up\n"
                        + "https://www.youtube.com/watch?v=" + VIDEO + "&list=PLx&index=4&pp=abc\n"
                        + "Канал: Rick Astley",
                "https://www.youtube.com/watch?v=" + VIDEO);
    }

    @Test
    public void urlInParenthesesWithTrailingPunctuation() {
        ok("Смотрите (https://youtu.be/" + VIDEO + ").", "https://www.youtube.com/watch?v=" + VIDEO);
        ok("[https://www.youtube.com/shorts/" + VIDEO + "],", "https://www.youtube.com/shorts/" + VIDEO);
        ok("«https://www.youtube.com/playlist?list=PL123abc»",
                "https://www.youtube.com/playlist?list=PL123abc");
    }

    @Test
    public void firstYoutubeLinkWins() {
        ok("https://example.com/x https://youtu.be/aaaaaaaaaaa https://youtu.be/bbbbbbbbbbb",
                "https://www.youtube.com/watch?v=aaaaaaaaaaa");
    }

    @Test
    public void firstValidYoutubeLinkWinsWhenEarlierOneIsBroken() {
        ok("https://www.youtube.com/watch?v=bad https://youtu.be/" + VIDEO,
                "https://www.youtube.com/watch?v=" + VIDEO);
    }

    // 4. reject non-YouTube and lookalikes
    @Test
    public void nonYoutubeTextIsRejected() {
        rejected("Просто текст без ссылки");
        rejected("");
        assertNull(YouTubeUrlNormalizer.findAndNormalize(null));
        rejected("https://vimeo.com/123456789");
        rejected("https://example.com/watch?v=" + VIDEO);
    }

    @Test
    public void lookalikeDomainsAreRejected() {
        rejected("https://notyoutube.com/watch?v=" + VIDEO);
        rejected("https://youtube.com.evil.example/watch?v=" + VIDEO);
        rejected("https://youtu.be.evil.example/" + VIDEO);
        rejected("https://evilyoutube.com/watch?v=" + VIDEO);
        rejected("https://youtube.co/watch?v=" + VIDEO);
        rejected("https://my-youtube.com/watch?v=" + VIDEO);
    }

    @Test
    public void oddTextPrefixNeverLeaksIntoResult() {
        // whatever surrounds the link, only a clean https YouTube URL may come out
        String out = YouTubeUrlNormalizer.findAndNormalize(
                "javascript:alert(1)//youtube.com/watch?v=" + VIDEO);
        assertEquals("https://www.youtube.com/watch?v=" + VIDEO, out);
    }

    // 6. no double separators / broken encoding
    @Test
    public void outputHasNoBrokenSeparators() {
        String out = YouTubeUrlNormalizer.findAndNormalize(
                "https://www.youtube.com/watch?v=" + VIDEO + "&si=x&&list=PL1&");
        assertEquals("https://www.youtube.com/watch?v=" + VIDEO, out);
        assertEquals(1, count(out, '?'));
    }

    @Test
    public void playlistWithEmptyParamsIsClean() {
        String out = YouTubeUrlNormalizer.findAndNormalize(
                "https://www.youtube.com/playlist?list=PL123abc&si=&pp=");
        assertEquals("https://www.youtube.com/playlist?list=PL123abc", out);
    }

    @Test
    public void encodedChannelNameIsNotDoubleEncoded() {
        String out = YouTubeUrlNormalizer.findAndNormalize(
                "https://www.youtube.com/c/My%20Channel/videos");
        assertEquals("https://www.youtube.com/c/My%20Channel/videos", out);
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == c) {
                n++;
            }
        }
        return n;
    }
}
