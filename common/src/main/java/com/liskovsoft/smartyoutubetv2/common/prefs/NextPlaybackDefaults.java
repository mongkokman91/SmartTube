package com.liskovsoft.smartyoutubetv2.common.prefs;

import java.util.Locale;

/** Defaults specific to the separately installed SmartTube Next app. */
public final class NextPlaybackDefaults {
    private static final String PACKAGE = "org.smarttube.silenceskip.next";

    private NextPlaybackDefaults() {}

    public static boolean appliesTo(String appId) {
        return PACKAGE.equals(appId);
    }

    public static String audioLanguage(String appId, String saved, String deviceLanguage) {
        return saved != null ? saved : appliesTo(appId) ? "zh" : deviceLanguage;
    }

    public static boolean silenceEnabled(String appId, String saved) {
        return saved == null ? appliesTo(appId) : Boolean.parseBoolean(saved);
    }

    public static boolean aggressiveSilence(String appId, String savedEnabled, boolean savedAggressive) {
        return savedEnabled == null ? appliesTo(appId) : savedAggressive;
    }

    public static boolean isMandarinTrack(String language) {
        if (language == null) {
            return false;
        }
        String normalized = language.trim().toLowerCase(Locale.ROOT);
        if (normalized.contains("(descriptive)") || normalized.contains("(secondary)")) {
            return false;
        }
        int annotation = normalized.indexOf(' ');
        String tag = (annotation < 0 ? normalized : normalized.substring(0, annotation)).replace('_', '-');
        // Explicit Mandarin and the Mandarin/Chinese group labels used by YouTube.
        if (tag.equals("cmn") || tag.startsWith("cmn-")) {
            return true;
        }
        // Don't treat Cantonese (including zh-yue) or ambiguous Hong Kong labels as Mandarin.
        return tag.equals("zh") || tag.equals("zh-cn") || tag.equals("zh-tw") || tag.equals("zh-sg")
                || tag.equals("zh-hans") || tag.startsWith("zh-hans-")
                || tag.equals("zh-hant") || tag.equals("zh-hant-tw");
    }
}
