package nie.translator.rtranslator.voice_translation.neural_networks.translation;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class ThaiInputTest {
    @Test public void addsBoundaryBeforeDirectAndPivotTranslation() {
        String phrase = "ฉันไม่ต้องการแท็กซี่";
        for (String target : new String[]{"eng", "fas"}) {
            assertEquals(phrase + ".", ThaiInput.forMozilla("tha", target, phrase));
        }
    }

    @Test public void leavesOtherLanguagesAndPunctuationUnchanged() {
        String phrase = "ฉันไม่ต้องการแท็กซี่";
        for (String input : new String[]{phrase + ".", phrase + "?", phrase + "!", "ฉันต้องการน้ำ", ""}) {
            assertEquals(input, ThaiInput.forMozilla("tha", "eng", input));
        }
        assertEquals(phrase, ThaiInput.forMozilla("tha", "jpn", phrase));
        assertEquals(phrase, ThaiInput.forMozilla("eng", "fas", phrase));
    }
}
