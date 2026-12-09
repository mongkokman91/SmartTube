package com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs;

import java.net.URI;

final class ForkReleasePolicy {
    static final String PACKAGE = "org.smarttube.silenceskip.next";
    static final String ASSET = "SmartTube-Silence-Skip-Next-universal.apk";
    @SuppressWarnings("java:S1075")
    static final String ENDPOINT = "https://api.github.com/repos/mongkokman91/SmartTube/releases/latest";
    private static final String TAG_PREFIX = "silence-next-v";
    private static final String DOWNLOAD = "https://github.com/mongkokman91/SmartTube/releases/download/";
    static final long MAX_APK_BYTES = 128L * 1024 * 1024;

    private ForkReleasePolicy() {
    }

    static long version(String tag) {
        if (tag == null || !tag.matches("silence-next-v[1-9][0-9]{0,9}")) {
            return -1;
        }
        long version = Long.parseLong(tag.substring(TAG_PREFIX.length()));
        return version <= 2100000000 ? version : -1;
    }

    static boolean isAsset(String tag, String url, String digest, long size) {
        return version(tag) > 0 && (DOWNLOAD + tag + "/" + ASSET).equals(url)
                && digest != null && digest.matches("sha256:[0-9a-f]{64}")
                && size > 0 && size <= MAX_APK_BYTES;
    }

    static boolean isDownloadHost(URI uri) {
        if (!"https".equals(uri.getScheme()) || uri.getRawUserInfo() != null
                || (uri.getPort() != -1 && uri.getPort() != 443)) {
            return false;
        }
        return "github.com".equals(uri.getHost()) || "release-assets.githubusercontent.com".equals(uri.getHost())
                || "objects.githubusercontent.com".equals(uri.getHost());
    }
}
