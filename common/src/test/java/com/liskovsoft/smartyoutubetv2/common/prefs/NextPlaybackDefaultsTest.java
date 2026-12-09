package com.liskovsoft.smartyoutubetv2.common.prefs;

import org.junit.Test;

import static org.junit.Assert.*;

public class NextPlaybackDefaultsTest {
    private static final String NEXT = "org.smarttube.silenceskip.next";
    private static final String OTHER = "com.example.stable";

    @Test public void aggressiveOnlyWhenNextAndUnset() {
        assertTrue(NextPlaybackDefaults.silenceEnabled(NEXT, null));
        assertTrue(NextPlaybackDefaults.aggressiveSilence(NEXT, null, false));
        assertFalse(NextPlaybackDefaults.silenceEnabled(OTHER, null));
        assertFalse(NextPlaybackDefaults.aggressiveSilence(OTHER, null, false));
        assertFalse(NextPlaybackDefaults.silenceEnabled(NEXT, "false"));
        assertTrue(NextPlaybackDefaults.silenceEnabled(NEXT, "true"));
        assertFalse(NextPlaybackDefaults.aggressiveSilence(NEXT, "true", false));
        assertTrue(NextPlaybackDefaults.aggressiveSilence(NEXT, "true", true));
    }

    @Test public void defaultsToMandarinButKeepsExplicitOriginalOrDifferentLanguage() {
        assertEquals("zh", NextPlaybackDefaults.audioLanguage(NEXT, null, "en"));
        assertEquals("en", NextPlaybackDefaults.audioLanguage(OTHER, null, "en"));
        assertEquals("", NextPlaybackDefaults.audioLanguage(NEXT, "", "en"));
        assertEquals("ja", NextPlaybackDefaults.audioLanguage(NEXT, "ja", "en"));
    }

    @Test public void matchesMandarinAndExcludesCantoneseAndNarration() {
        for (String track : new String[]{"zh (dubbed-auto)", "zh-CN (dubbed)", "zh-Hans (dubbed)",
                "zh-TW (original)", "zh-Hant-TW (dubbed)", "cmn-Hant-TW (dubbed)"}) {
            assertTrue(track, NextPlaybackDefaults.isMandarinTrack(track));
        }
        for (String track : new String[]{null, "en (original)", "zh-CN (descriptive)",
                "zh-TW (secondary)", "yue-HK (dubbed)", "zh-HK (dubbed)", "zh-yue (dubbed)"}) {
            assertFalse(track, NextPlaybackDefaults.isMandarinTrack(track));
        }
    }
}
