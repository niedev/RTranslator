package nie.translator.rtranslator.voice_translation.neural_networks.translation;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class TurkishNegationTest {
    @Test public void preservesNegativeRequests() {
        assertEquals("Bir taksie ihtiyacım yok.", TurkishNegation.correct(
                "eng", "tur", "I do not need a taxi.", "Bir taksie ihtiyacım var."));
        assertEquals("- Yardıma ihtiyacım yok.", TurkishNegation.correct(
                "eng", "tur", "I don’t need help.", "- Yardıma ihtiyacım var."));
        assertEquals("Bir araba lazım değil.", TurkishNegation.correct(
                "eng", "tur", "I do not need a car.", "Bir araba lazım."));
    }

    @Test public void leavesUnrelatedOutputAlone() {
        String value = "Yardıma ihtiyacım var.";
        for (String input : new String[]{"I need help.", "I do not need to leave.",
                "I do not need help?", "I do not need coffee. I need help.",
                "I do not need a taxi, but I need help."}) {
            assertEquals(value, TurkishNegation.correct("eng", "tur", input, value));
        }
        assertEquals(value, TurkishNegation.correct("fas", "tur", "I do not need help.", value));
        assertEquals(value, TurkishNegation.correct("eng", "fas", "I do not need help.", value));
        String negative = "Yardıma ihtiyacım yok.";
        assertEquals(negative, TurkishNegation.correct("eng", "tur", "I do not need help.", negative));
    }
}
