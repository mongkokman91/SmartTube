package com.liskovsoft.smartyoutubetv2.common.exoplayer.controller;

import com.google.android.exoplayer2.C;
import com.google.android.exoplayer2.PlaybackParameters;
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
}
