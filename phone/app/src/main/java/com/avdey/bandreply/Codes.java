package com.avdey.bandreply;

import java.util.regex.Pattern;

/** Recognises messages with sign-in codes. They never go to the band. */
final class Codes {
    private static final Pattern NUMBER = Pattern.compile("(?<![\\d.,$€₽:/])(?:[A-Z]{1,3}-)?\\d(?:[ -]?\\d){3,7}(?![\\d.,:/]\\d|\\d)");
    private static final Pattern WORD = Pattern.compile(
        "(?iu)\\b(code|codes|otp|passcode|password|pin|verif\\w*|2fa|one[- ]time|security|log ?in|sign[- ]?in|authenticat\\w*|"
        + "код\\w*|парол\\w*|подтвержд\\w*|вход\\w*|авториз\\w*|одноразов\\w*)\\b", Pattern.UNICODE_CHARACTER_CLASS);

    static boolean secret(String text) {
        return text != null && NUMBER.matcher(text).find() && WORD.matcher(text).find();
    }

    private Codes() {}
}
