package nie.translator.rtranslator.voice_translation.neural_networks.voice;

import org.junit.Test;
import static org.junit.Assert.*;

public class WhisperLimitTest {
    @Test public void shortSpeechGetsItsFullBudgetBeforeEos() {
        assertFalse(WhisperLimit.reached(4, 4, 3, 445));
        assertFalse(WhisperLimit.reached(6, 4, 3, 445));
        assertTrue(WhisperLimit.reached(7, 4, 3, 445));
    }

    @Test public void neverExceedDecoderLimit() {
        assertFalse(WhisperLimit.reached(444, 4, 445, 445));
        assertTrue(WhisperLimit.reached(445, 4, 445, 445));
    }
}
