package com.thaniga.incidents.suggestion;

import java.util.regex.Pattern;

/** Hides emails and long numbers (phone, account, card) before text leaves this application. */
final class PersonalData {
    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+");
    private static final Pattern LONG_NUMBER = Pattern.compile("\\+?\\d(?:[ ()-]{0,2}\\d){7,18}");

    private PersonalData() { }

    static String hide(String text) {
        return LONG_NUMBER.matcher(EMAIL.matcher(text).replaceAll("[email]")).replaceAll("[number]");
    }
}
