package nie.translator.rtranslator.voice_translation.neural_networks.voice;

final class PersianTranscript {
    private PersianTranscript() {}

    // CustomLocale may append an ISO3 country, while Whisper only accepts "fa".
    static String whisperCode(String code) {
        if ("fas".equals(code) || code.startsWith("fas-") || code.startsWith("fa-")) {
            return "fa";
        }
        return code;
    }

    // Whisper may mix Arabic and Persian code points within the same utterance.
    static String normalize(String text, String language) {
        if (!"fas".equals(language) && !"fa".equals(language)) {
            return text;
        }
        return text.replace('ي', 'ی').replace('ك', 'ک');
    }
}
