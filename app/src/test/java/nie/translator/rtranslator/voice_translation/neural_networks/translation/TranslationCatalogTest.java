package nie.translator.rtranslator.voice_translation.neural_networks.translation;

import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import javax.xml.parsers.DocumentBuilderFactory;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

public class TranslationCatalogTest {
    // The encoder and decoder use the same language table.
    @Test public void fullCatalogResolvesEnglishAndPersianInBothDirections() throws Exception {
        File catalog = new File("src/main/res/raw/madlad_supported_launguages_all.xml");
        NodeList languages = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(catalog).getElementsByTagName("language");
        Map<String, String> codes = new HashMap<>();
        for (int i = 0; i < languages.getLength(); i++) {
            Element language = (Element) languages.item(i);
            codes.put(language.getElementsByTagName("code").item(0).getTextContent(),
                    language.getElementsByTagName("code_madlad").item(0).getTextContent());
        }
        String expected = "fas:fa eng:en jpn:ja kor:ko zho:zh zho-TWN:zh zho-HKG:zh ara:ar tur:tr deu:de fra:fr spa:es rus:ru hye:hy kat:ka tuk:tk pus:ps hin:hi urd:ur ben:bn kin:rw por:pt ita:it gsw:gsw roh:rm nld:nl swe:sv tgk:tg uzb:uz nep:ne aze:az ell:el ukr:uk bel:be msa:ms ind:id mya:my tha:th";
        for (String pair : expected.split(" ")) {
            String[] parts = pair.split(":");
            assertEquals(parts[0], parts[1], codes.get(parts[0]));
        }
    }
}
