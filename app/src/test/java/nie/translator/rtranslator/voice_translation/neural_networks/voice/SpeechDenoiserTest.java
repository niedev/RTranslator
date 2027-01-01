package nie.translator.rtranslator.voice_translation.neural_networks.voice;

import java.util.Random;
import org.junit.Test;
import static org.junit.Assert.*;

public class SpeechDenoiserTest {
    @Test public void preservesSilenceAndShortReplies() {
        float[] silence = new float[16000];
        SpeechDenoiser.clean(silence);
        assertArrayEquals(new float[16000], silence, 0f);
        float[] shortReply = new float[6399];
        shortReply[200] = 0.6f;
        float[] original = shortReply.clone();
        SpeechDenoiser.clean(shortReply);
        assertArrayEquals(original, shortReply, 0f);
    }

    @Test public void preservesChangingSpeechLikeBursts() {
        Random random = new Random(11);
        float[] clip = new float[32000];
        for (int i = 0; i < clip.length; i++) {
            // Alternating quiet consonants and louder voiced intervals, no steady floor.
            double level = i % 4000 < 1500 ? 0.002 : 0.08;
            clip[i] = (float) (level * (Math.sin(i * 0.09) + random.nextGaussian()));
        }
        float[] original = clip.clone();
        SpeechDenoiser.clean(clip);
        assertArrayEquals(original, clip, 0f);
    }

    @Test public void reducesBackgroundWithoutLosingSpeechBursts() {
        Random random = new Random(73);
        float[] clip = new float[32037];
        double before = 0;
        for (int i = 0; i < clip.length; i++) {
            clip[i] = (float) (0.03 * random.nextGaussian());
            if (i >= 12000 && i < 20000) clip[i] += 0.3f * Math.sin(i * 0.1);
            if (i < 10000) before += clip[i] * clip[i];
        }
        float[] repeat = clip.clone();
        SpeechDenoiser.clean(clip);
        SpeechDenoiser.clean(repeat);
        assertArrayEquals(clip, repeat, 0f);
        double after = 0, speech = 0;
        for (int i = 0; i < clip.length; i++) {
            assertTrue(Math.abs(clip[i]) <= 1f);
            if (i < 10000) after += clip[i] * clip[i];
            if (i >= 12000 && i < 20000) speech += clip[i] * clip[i];
        }
        assertTrue(after < before * 0.65);
        assertTrue(speech / 8000 > 0.032);
    }
}
