package com.liskovsoft.smartyoutubetv2.common.exoplayer.controller;

import com.google.android.exoplayer2.C;
import com.google.android.exoplayer2.PlaybackParameters;
import com.google.android.exoplayer2.audio.DefaultAudioSink.DefaultAudioProcessorChain;
import com.google.android.exoplayer2.audio.SilenceSkippingAudioProcessor;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SilenceSkippingTest {
    @Test
    public void processorOnlyDropsPcmSilenceWhenEnabled() throws Exception {
        SilenceSkippingAudioProcessor processor = new SilenceSkippingAudioProcessor();
        processor.configure(8_000, 1, C.ENCODING_PCM_16BIT);
        assertFalse(PlaybackParameters.DEFAULT.skipSilence);
        assertFalse(processor.isActive());

        processor.setEnabled(new PlaybackParameters(1.5f, 1.0f, true).skipSilence);
        assertTrue(processor.isActive());

        // 200 ms of sound, 1 s of silence, and 200 ms of sound.
        ByteBuffer input = ByteBuffer.allocateDirect(11_200 * 2).order(ByteOrder.nativeOrder());
        for (int i = 0; i < 11_200; i++) {
            input.putShort((short) (i < 1_600 || i >= 9_600 ? 16_000 : 0));
        }
        input.flip();

        int outputFrames = 0;
        while (input.hasRemaining()) {
            int previousPosition = input.position();
            processor.queueInput(input);
            int frames = processor.getOutput().remaining() / 2;
            assertTrue(input.position() > previousPosition || frames > 0);
            outputFrames += frames;
        }
        processor.queueEndOfStream();
        outputFrames += processor.getOutput().remaining() / 2;

        // The processor keeps 20 ms at either side of the pause.
        assertEquals(7_680L, processor.getSkippedFrames());
        assertEquals(3_520, outputFrames);

        processor.setEnabled(new PlaybackParameters(1.5f, 1.0f, false).skipSilence);
        assertFalse(processor.isActive());
        assertEquals(0L, processor.getSkippedFrames());
    }

    @Test
    public void aggressiveCutsShorterPausesButLeavesVeryBriefGaps() throws Exception {
        assertEquals(0L, countSkippedFrames(PlaybackParameters.SKIP_SILENCE_REGULAR, 100, 16_000));
        assertEquals(672L, countSkippedFrames(PlaybackParameters.SKIP_SILENCE_AGGRESSIVE, 100, 16_000));
        assertEquals(0L, countSkippedFrames(PlaybackParameters.SKIP_SILENCE_AGGRESSIVE, 40, 16_000));
        assertEquals(7_872L, countSkippedFrames(PlaybackParameters.SKIP_SILENCE_AGGRESSIVE, 1_000, 16_000));
    }

    @Test
    public void aggressivePreservesQuietVoicedAudioInEitherStereoChannel() throws Exception {
        // A 500-Hz voiced signal at roughly -41 dBFS peak, with silence on the other channel.
        // Its zero crossings are too brief to count as silence; only the actual pause should trim.
        assertEquals(672L, countSkippedFrames(PlaybackParameters.SKIP_SILENCE_AGGRESSIVE, 100, 300));
    }

    @Test
    public void audioChainRetainsModeWithSpeedAndPitchChanges() {
        DefaultAudioProcessorChain chain = new DefaultAudioProcessorChain();
        PlaybackParameters regular = new PlaybackParameters(1.5f, 0.9f, true);
        PlaybackParameters aggressive = new PlaybackParameters(1.5f, 0.9f,
                PlaybackParameters.SKIP_SILENCE_AGGRESSIVE);

        assertEquals(PlaybackParameters.SKIP_SILENCE_REGULAR, regular.skipSilenceMode);
        assertFalse(regular.equals(aggressive));
        assertEquals(aggressive, chain.applyPlaybackParameters(aggressive));
        assertTrue(chain.applyPlaybackParameters(aggressive).skipSilence);
        assertEquals(regular, chain.applyPlaybackParameters(regular));
        assertFalse(chain.applyPlaybackParameters(PlaybackParameters.DEFAULT).skipSilence);
    }

    private static long countSkippedFrames(int mode, int pauseMs, int peak) throws Exception {
        SilenceSkippingAudioProcessor processor = new SilenceSkippingAudioProcessor();
        processor.configure(8_000, 2, C.ENCODING_PCM_16BIT);
        processor.setMode(mode);

        int pauseFrames = pauseMs * 8;
        int frames = 3_200 + pauseFrames;
        int outputFrames = 0;
        // Deliberately feed 13 ms at a time to exercise pauses split across input buffers.
        for (int start = 0; start < frames; start += 104) {
            int end = Math.min(frames, start + 104);
            ByteBuffer input = ByteBuffer.allocateDirect((end - start) * 4)
                    .order(ByteOrder.LITTLE_ENDIAN);
            for (int i = start; i < end; i++) {
                short signal = (short) ((i < 1_600 || i >= 1_600 + pauseFrames)
                        ? Math.round(peak * Math.cos(Math.PI * i / 8)) : 0);
                input.putShort(i < 1_600 ? signal : (short) 0);
                input.putShort(i < 1_600 ? (short) 0 : signal);
            }
            input.flip();
            while (input.hasRemaining()) {
                int previousPosition = input.position();
                processor.queueInput(input);
                int count = processor.getOutput().remaining() / 4;
                assertTrue(input.position() > previousPosition || count > 0);
                outputFrames += count;
            }
        }
        processor.queueEndOfStream();
        outputFrames += processor.getOutput().remaining() / 4;
        assertEquals(frames, outputFrames + processor.getSkippedFrames());
        return processor.getSkippedFrames();
    }
}
