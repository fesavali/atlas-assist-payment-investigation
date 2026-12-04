package com.atlas.assist.util;

import com.atlas.assist.error.ApiException;
import java.util.Locale;
import java.util.regex.Pattern;

/** Normalisation and validation for values that do not arrive through a validated request body. */
public final class Inputs {

    private static final Pattern ACCOUNT = Pattern.compile("^[A-Z0-9][A-Z0-9-]{2,31}$");
    private static final Pattern REFERENCE = Pattern.compile("^[A-Z0-9][A-Z0-9-]{2,39}$");
    private static final Pattern IDEMPOTENCY_KEY = Pattern.compile("^[A-Za-z0-9._-]{8,64}$");

    private Inputs() {
    }

    public static String accountNumber(String raw) {
        return normalize(raw, ACCOUNT, "accountNumber");
    }

    public static String paymentReference(String raw) {
        return normalize(raw, REFERENCE, "paymentReference");
    }

    public static String idempotencyKey(String raw) {
        if (raw == null || !IDEMPOTENCY_KEY.matcher(raw).matches()) {
            throw ApiException.badRequest("INVALID_IDEMPOTENCY_KEY",
                    "Idempotency-Key header is required (8-64 characters: letters, digits, '.', '_' or '-')");
        }
        return raw;
    }

    private static String normalize(String raw, Pattern pattern, String field) {
        String value = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
        if (!pattern.matcher(value).matches()) {
            throw ApiException.badRequest("INVALID_INPUT", field + " is invalid");
        }
        return value;
    }
}
