package nie.translator.rtranslator.voice_translation.neural_networks.voice;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class PersianTranscriptTest {
    @Test public void resolvesRegionalPersianWithoutDroppingOtherVariants() {
        for (String code : new String[]{"fa", "fas", "fas-IRN", "fa-IR"}) {
            assertEquals("fa", PersianTranscript.whisperCode(code));
        }
        assertEquals("zho-TWN", PersianTranscript.whisperCode("zho-TWN"));
        assertEquals("fan", PersianTranscript.whisperCode("fan"));
    }

    @Test public void normalizesOnlyPersianAndPreservesJoiners() {
        String mixed = "مي‌روم كتاب ۱۲ ABC";
        assertEquals("می‌روم کتاب ۱۲ ABC", PersianTranscript.normalize(mixed, "fas"));
        assertEquals(mixed, PersianTranscript.normalize(mixed, "ara"));
        assertEquals("", PersianTranscript.normalize("", "fas"));
    }
}
