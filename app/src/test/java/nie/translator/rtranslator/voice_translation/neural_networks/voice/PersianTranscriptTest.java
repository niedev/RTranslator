package nie.translator.rtranslator.voice_translation.neural_networks.voice;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class PersianTranscriptTest {
    @Test public void normalizesOnlyPersianAndPreservesJoiners() {
        String mixed = "مي‌روم كتاب ۱۲ ABC";
        assertEquals("می‌روم کتاب ۱۲ ABC", PersianTranscript.normalize(mixed, "fas"));
        assertEquals(mixed, PersianTranscript.normalize(mixed, "ara"));
        assertEquals("", PersianTranscript.normalize("", "fas"));
    }
}
