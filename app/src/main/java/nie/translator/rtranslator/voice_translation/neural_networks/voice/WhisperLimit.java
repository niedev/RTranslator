package nie.translator.rtranslator.voice_translation.neural_networks.voice;

final class WhisperLimit {
    private WhisperLimit() {}

    static boolean reached(int step, int promptLength, int speechBudget, int absoluteLimit) {
        // The last prompt token produces the first prediction. Leave room for EOS.
        int predictions = step - promptLength + 1;
        return step >= absoluteLimit || predictions > speechBudget;
    }
}
