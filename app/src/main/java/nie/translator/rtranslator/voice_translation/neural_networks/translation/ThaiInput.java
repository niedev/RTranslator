package nie.translator.rtranslator.voice_translation.neural_networks.translation;

import java.util.regex.Pattern;

final class ThaiInput {
    private ThaiInput() {}

    // Without a sentence boundary the Mozilla model may drop the final noun,
    // including in English pivot output used for Persian.
    private static final Pattern REQUEST = Pattern.compile(
            "(?:ฉัน|ผม)ไม่ต้องการ[ก-ฺเ-๎]{1,32}");

    static String forMozilla(String source, String target, String input) {
        if ("tha".equals(source) && ("eng".equals(target) || "fas".equals(target))
                && REQUEST.matcher(input).matches()) {
            return input + ".";
        }
        return input;
    }
}
