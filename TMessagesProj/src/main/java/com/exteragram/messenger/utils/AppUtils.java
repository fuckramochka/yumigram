package com.exteragram.messenger.utils;

import org.telegram.messenger.FileLog;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.math.BigInteger;

/** Plugin-runtime utility methods adapted to yumigram's logging and version format. */
public final class AppUtils {
    private AppUtils() {
    }

    public static void log(String message) {
        FileLog.d(message);
    }

    public static void log(Throwable error) {
        FileLog.e(error);
    }

    public static void log(String message, Throwable error) {
        FileLog.e(message, error);
    }

    public static String stackTraceToString(Throwable error) {
        if (error == null) {
            return "";
        }
        StringWriter writer = new StringWriter();
        error.printStackTrace(new PrintWriter(writer));
        return writer.toString();
    }

    public static int compareVersionValues(String left, String right) {
        String[] a = parseVersion(left);
        String[] b = parseVersion(right);
        int length = Math.max(a.length, b.length);
        for (int i = 0; i < length; i++) {
            BigInteger av = i < a.length ? new BigInteger(a[i]) : BigInteger.ZERO;
            BigInteger bv = i < b.length ? new BigInteger(b[i]) : BigInteger.ZERO;
            int result = av.compareTo(bv);
            if (result != 0) {
                return result;
            }
        }
        return 0;
    }

    public static boolean compareVersions(String operator, String left, String right) {
        return applyOperator(operator, compareVersionValues(left, right));
    }

    public static boolean compareVersions(String operator, int left, int right) {
        return applyOperator(operator, Integer.compare(left, right));
    }

    private static boolean applyOperator(String operator, int comparison) {
        switch (operator) {
            case "==": return comparison == 0;
            case ">": return comparison > 0;
            case "<": return comparison < 0;
            case ">=": return comparison >= 0;
            case "<=": return comparison <= 0;
            default: throw new IllegalArgumentException("Unsupported version operator: " + operator);
        }
    }

    private static String[] parseVersion(String version) {
        if (version == null || !version.matches("\\d+(?:\\.\\d+)*")) {
            throw new IllegalArgumentException("Invalid numeric version: " + version);
        }
        return version.split("\\.");
    }
}
