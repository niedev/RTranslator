package nie.translator.rtranslator.voice_translation.neural_networks.voice;

final class WhisperLocale {
    private WhisperLocale() {}

    static String whisperCode(String code) {
        String base = code.split("-", 2)[0];
        return "fas".equals(base) ? "fa" : base;
    }

    static boolean usesTraditionalScript(String code) {
        return "zho-TWN".equalsIgnoreCase(code) || "zho-HKG".equalsIgnoreCase(code);
    }
}
