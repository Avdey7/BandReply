package com.avdey.bandreply;

import java.util.regex.Pattern;

/** Recognises messages with sign-in codes. They never go to the band. */
final class Codes {
    private static final Pattern NUMBER = Pattern.compile("(?<![\\d.,$€₽:/])(?:[A-Z]{1,3}-)?\\d(?:[ -]?\\d){3,7}(?![\\d.,:/]\\d|\\d)");
    // Written without \\b, \\w and UNICODE_CHARACTER_CLASS: Android and desktop Java treat them differently, and Android refuses that flag.
    private static final Pattern WORD = Pattern.compile(
        "(?<![\\p{L}\\d])(?:codes?|otp|passcode|password|pin|verif\\p{L}*|2fa|one[- ]time|security|log ?in|sign[- ]?in|authenticat\\p{L}*|"
        + "код\\p{L}*|парол\\p{L}*|подтвержд\\p{L}*|вход\\p{L}*|авториз\\p{L}*|одноразов\\p{L}*)(?![\\p{L}\\d])",
        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    static boolean secret(String text) {
        return text != null && NUMBER.matcher(text).find() && WORD.matcher(text).find();
    }

    private Codes() {}
}
