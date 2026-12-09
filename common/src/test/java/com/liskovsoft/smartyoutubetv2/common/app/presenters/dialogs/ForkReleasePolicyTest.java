package com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs;

import java.net.URI;
import org.junit.Test;
import static org.junit.Assert.*;

public class ForkReleasePolicyTest {
    private static final String TAG = "silence-next-v100001";
    private static final String URL = "https://github.com/mongkokman91/SmartTube/releases/download/"
            + TAG + "/" + ForkReleasePolicy.ASSET;
    private static final String DIGEST = "sha256:0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

    @Test public void onlyBoundedForkVersionTags() {
        assertEquals(100001L, ForkReleasePolicy.version(TAG));
        assertEquals(-1L, ForkReleasePolicy.version("32.80s"));
        assertEquals(-1L, ForkReleasePolicy.version("silence-next-v0100"));
        assertEquals(-1L, ForkReleasePolicy.version("silence-next-v2100000001"));
    }

    @Test public void exactAssetLocationDigestAndSize() {
        assertTrue(ForkReleasePolicy.isAsset(TAG, URL, DIGEST, 100));
        assertFalse(ForkReleasePolicy.isAsset(TAG, URL.replace("mongkokman91", "yuliskov"), DIGEST, 100));
        assertFalse(ForkReleasePolicy.isAsset(TAG, URL + "?extra=1", DIGEST, 100));
        assertFalse(ForkReleasePolicy.isAsset(TAG, URL, "md5:abcdef", 100));
        assertFalse(ForkReleasePolicy.isAsset(TAG, URL, DIGEST, ForkReleasePolicy.MAX_APK_BYTES + 1));
    }

    @Test public void onlyKnownHttpsAssetHosts() {
        assertTrue(ForkReleasePolicy.isDownloadHost(URI.create(URL)));
        assertTrue(ForkReleasePolicy.isDownloadHost(URI.create("https://release-assets.githubusercontent.com/x?a=b")));
        assertFalse(ForkReleasePolicy.isDownloadHost(URI.create("http://github.com/x")));
        assertFalse(ForkReleasePolicy.isDownloadHost(URI.create("https://github.com.example.org/x")));
        assertFalse(ForkReleasePolicy.isDownloadHost(URI.create("https://example.org@github.com/x")));
        assertFalse(ForkReleasePolicy.isDownloadHost(URI.create("https://github.com:8443/x")));
    }
}
