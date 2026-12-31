/*
 * Copyright 2016 Luca Martino.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copyFile of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package nie.translator.rtranslator.tools;

import android.content.Context;
import android.icu.util.ULocale;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.Set;

public class CustomLocale implements Comparable<CustomLocale>, Serializable {
    @NonNull
    private Locale locale;
    @Nullable
    private String cachedDisplayName;
    @Nullable
    private String cachedIso3Language = null;
    @Nullable
    private final transient Context context;

    public CustomLocale(@Nullable Context context, String language, String country, String variant) {
        locale = new Locale(language, country, variant);
        this.context = context;
        initCacheValues();
    }

    public CustomLocale(@Nullable Context context, String languageCode, String countryCode) {
        locale = new Locale(languageCode, countryCode);
        this.context = context;
        initCacheValues();
    }

    public CustomLocale(@Nullable Context context, String languageCode){
        locale = new Locale(languageCode);
        this.context = context;
        initCacheValues();
    }

    public CustomLocale(@Nullable Context context, @NonNull Locale locale) {
        this.locale = locale;
        this.context = context;
        initCacheValues();
    }

    public CustomLocale(CustomLocale language){
        this.context = language.context;
        this.locale = language.locale;
        this.cachedDisplayName = language.cachedDisplayName;
        this.cachedIso3Language = language.cachedIso3Language;
    }

    public static CustomLocale getInstance(@Nullable Context context, String code) {
        CustomLocale locale = null;
        if ("zho-HKG".equals(code)) code = "zho-HK";
        if ("zho-TWN".equals(code)) code = "zho-TW";
        String[] languageCode = code.split("-");
        if (languageCode.length == 1) {
            locale = new CustomLocale(context, new Locale(languageCode[0]));
        } else if (languageCode.length == 2) {
            locale = new CustomLocale(context, new Locale(languageCode[0], languageCode[1]));
        } else if (languageCode.length >= 3) {
            locale = new CustomLocale(context, new Locale(languageCode[0], languageCode[1], languageCode[2]));
        }
        return locale;
    }


    public String getLanguage() {
        return locale.getLanguage();
    }

    public String getScript() {
        return locale.getScript();
    }

    public String getCountry() {
        return locale.getCountry();
    }

    public String getVariant() {
        return locale.getVariant();
    }

    public String getExtension(char key) {
        return locale.getExtension(key);
    }

    public Set<Character> getExtensionKeys() {
        return locale.getExtensionKeys();
    }

    public Set<String> getUnicodeLocaleAttributes() {
        return locale.getUnicodeLocaleAttributes();
    }

    public String getUnicodeLocaleType(String key) {
        return locale.getUnicodeLocaleType(key);
    }

    public Set<String> getUnicodeLocaleKeys() {
        return locale.getUnicodeLocaleKeys();
    }

    public String toString() {
        return locale.toString();
    }

    public String toLanguageTag() {
        return locale.toLanguageTag();
    }

    /**
     * This method returns the ISO3 language code of this CustomLocale.
     * @return ISO3 language code
     * @throws MissingResourceException
     */
    public String getCode() throws MissingResourceException {
        /*
         * This method is cached because locale.getISO3Language() is a relatively heavy operation (circa 0.5 ms),
         * and without cache this can impact the performance where this method
         * is called for operations regarding a lot of languages (> 400), for example in the languages list dialogs.
         */
        if (cachedIso3Language == null) {
            cachedIso3Language = locale.getISO3Language();
        }
        return cachedIso3Language;
    }

    public String getISO3Country() {
        try {
            return locale.getISO3Country();
        }catch (Exception e){
            return "";
        }
    }

    public boolean isTraditionalChinese() {
        return "zho".equals(getCode()) && ("TWN".equals(getISO3Country()) || "HKG".equals(getISO3Country()));
    }

    public String getCompleteCode() {
        final StringBuilder language = new StringBuilder(locale.getISO3Language());
        final String country = locale.getISO3Country();
        if (!TextUtils.isEmpty(country)) {
            language.append("-");
            language.append(country);
        }
        return language.toString();
    }

    public String getDisplayLanguage() {
        return locale.getDisplayName();
    }

    public String getDisplayLanguage(Locale locale) {
        return locale.getDisplayLanguage(locale);
    }

    public String getDisplayScript() {
        return locale.getDisplayScript();
    }

    public String getDisplayScript(Locale inLocale) {
        return locale.getDisplayScript(inLocale);
    }

    public String getDisplayCountry() {
        return locale.getDisplayCountry();
    }

    public String getDisplayCountry(Locale locale) {
        return locale.getDisplayCountry(locale);
    }

    public String getDisplayVariant() {
        return locale.getDisplayVariant();
    }

    public String getDisplayVariant(Locale inLocale) {
        return locale.getDisplayVariant(inLocale);
    }

    public String getDisplayNameWithTTS(ArrayList<CustomLocale> ttsLanguages) {
        String name = getDisplayName();
        if (containsLanguage(ttsLanguages, this)) {
            return name;
        } else {
            return name + " (no TTS)";    // Notice that users cannot use TTS for this language.
        }
    }

    public String getDisplayName() {
        return getDisplayName(true);
    }

    public String getDisplayName(boolean showVariant) {
        /**
         * This method is cached because locale.getDisplayName() and the conversion of the first letter to uppercase, together,
         * are relatively heavy operations (circa 1 ms), and without cache this can impact the performance where this method
         * is called for operations regarding a lot of languages (> 400), for example in the languages list dialogs.
         */
        if (cachedDisplayName != null && showVariant) {
            return cachedDisplayName;
        }

        String name = locale.getDisplayName();
        if(showVariant) {
            // for Chinese we distinguish the variants
            if (getCompleteCode().equals("zho")) {
                name = ULocale.forLanguageTag("zh-Hans-CN").getDisplayName();
            } else if (getCompleteCode().equals("zho-TWN")) {
                name = ULocale.forLanguageTag("zh-Hant-TW").getDisplayName();
            } else if (getCompleteCode().equals("zho-HKG")) {
                name = ULocale.forLanguageTag("zh-Hant-HK").getDisplayName();
            }
        }
        if(name.length() <= 3){  //if the name of the language is not provided by the locale (in this case we will have the 3 letter language code)
            int resId = context != null ?
                    context.getResources().getIdentifier(getCode(), "string", context.getPackageName())
                    : 0;
            if(resId != 0){
                name = context.getString(resId);
            }else{
                name = locale.getDisplayName(new Locale("eng"));
            }
        }
        if (!name.isEmpty()) {
            cachedDisplayName = name.substring(0, 1).toUpperCase(locale) + name.substring(1);   //we convert the first letter to uppercase
        } else {
            cachedDisplayName = "";
        }

        return cachedDisplayName;
    }

    public String getDisplayName(Locale locale) {
        return locale.getDisplayName(locale);
    }

    @Override
    public Object clone() {
        return locale.clone();
    }

    @Override
    public int compareTo(CustomLocale o) {
        return getDisplayName().compareTo(((CustomLocale) o).getDisplayName());
    }

    @Override
    public boolean equals(Object obj) {
        if (obj instanceof CustomLocale) {
            CustomLocale locale = (CustomLocale) obj;
            if (equalsLanguage(locale)) {  //compare of the languages
                return getCountry().equals(locale.getCountry());  //we compare also the countries (if they are both undefined they will be equal)
            }
        }
        return false;
    }

    public boolean equalsLanguage(CustomLocale locale) {
        if (getCode() != null && locale != null && locale.getCode() != null) {
            return getCode().equals(locale.getCode());
        } else {
            return false;
        }
    }

    public static boolean containsLanguage(ArrayList<CustomLocale> array, CustomLocale locale) {
        boolean found = false;
        if (array != null && locale != null) {
            for (int i = 0; i < array.size() && !found; i++) {
                found = locale.equalsLanguage(array.get(i));
            }
        }
        return found;
    }

    public static int search(@Nullable ArrayList<CustomLocale> array, @Nullable CustomLocale locale) {
        int index = -1;
        if (array != null && locale != null) {
            // look for a locale that matches perfectly
            for (int i = 0; i < array.size() && index == -1; i++) {
                if (locale.equals(array.get(i))) {
                    index = i;
                }
            }
            // if we don't find anything, we look for a locale for which at least the language matches
            for (int i = 0; i < array.size() && index == -1; i++) {
                if (locale.equalsLanguage(array.get(i))) {
                    index = i;
                }
            }
        }
        return index;
    }

    public Locale getLocale() {
        return locale;
    }

    public static CustomLocale getDefault(Context context) {
        return new CustomLocale(context, Locale.getDefault().getLanguage());
    }

    private void initCacheValues(){
        getDisplayName();
        getCode();
    }
}
