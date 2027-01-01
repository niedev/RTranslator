package nie.translator.rtranslator.voice_translation.neural_networks.voice;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class PersianTranscriptTest {
    @Test public void mapsRegionalCodesToWhisperLanguages() {
        for (String code : new String[]{"fa", "fas", "fas-IRN", "fa-IR"}) {
            assertEquals("fa", WhisperLocale.whisperCode(code));
        }
        for (String tag : "eng-USA eng-AUS eng-CAN eng-GBR eng-NZL eng-IRL ara-OMN ara-IRQ ara-EGY ara-ARE ara-SAU ara-QAT ara-BHR ara-SYR ara-LBN por-BRA por-PRT spa-ARG spa-CHL deu-AUT fra-CHE zho-HKG ben-BGD".split(" ")) {
            assertEquals(tag.substring(0, 3), WhisperLocale.whisperCode(tag));
        }
        assertEquals(true, WhisperLocale.usesTraditionalScript("zho-HKG"));
        assertEquals(false, WhisperLocale.usesTraditionalScript("zho"));
        assertEquals("zho", WhisperLocale.whisperCode("zho-TWN"));
        assertEquals("fan", WhisperLocale.whisperCode("fan"));
    }

    @Test public void normalizesOnlyPersianAndPreservesJoiners() {
        String mixed = "مي‌روم كتاب ۱۲ ABC";
        assertEquals("می‌روم کتاب ۱۲ ABC", PersianTranscript.normalize(mixed, "fas"));
        assertEquals(mixed, PersianTranscript.normalize(mixed, "ara"));
        assertEquals("", PersianTranscript.normalize("", "fas"));
    }
}
