package nie.translator.rtranslator.voice_translation.neural_networks.translation;

import java.util.regex.Pattern;

/** Guard a polarity reversal seen in the English to Turkish Mozilla model. */
final class TurkishNegation {
    private TurkishNegation() {}

    // Restrict correction to a single, short, unquoted noun phrase.
    private static final Pattern NEGATIVE_NEED = Pattern.compile(
            "I (?:do not|don['’]t) need (?!(?:to|you|them|him|her|it)\\b)"
                    + "(?:(?:an?|the|my|your|more|any|some) )?[a-z]+[.!]?",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern AFFIRMATIVE = Pattern.compile(
            "^([-–] )?([\\p{L}’']+(?: [\\p{L}’']+){0,3} )(ihtiyacım var|lazım)([.!]?)$");

    static String correct(String source, String target, String input, String output) {
        if (!"eng".equals(source) || !"tur".equals(target) || output == null
                || !NEGATIVE_NEED.matcher(input.trim()).matches()) {
            return output;
        }
        java.util.regex.Matcher match = AFFIRMATIVE.matcher(output);
        if (!match.matches()) return output;
        String replacement = "lazım".equals(match.group(3)) ? "lazım değil" : "ihtiyacım yok";
        return match.replaceFirst("$1$2" + replacement + "$4");
    }
}
