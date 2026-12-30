package com.github.tacowasa059.settingslocker.config;

/** 設定ファイルの文字列を、現在の値と同じ型に変換する。 */
public final class OptionValues {
    private OptionValues() {
    }

    /** 変換できない場合は null */
    public static Object parse(Object current, String text) {
        if (current instanceof Boolean) {
            if (text.equalsIgnoreCase("true")) return Boolean.TRUE;
            if (text.equalsIgnoreCase("false")) return Boolean.FALSE;
            return null;
        }
        if (current instanceof Integer || current instanceof Double) {
            double number;
            try {
                number = Double.parseDouble(text);
            } catch (NumberFormatException e) {
                return null;
            }
            if (!Double.isFinite(number)) return null;
            if (current instanceof Integer) return (int) Math.round(number);
            return number;
        }
        if (current instanceof Enum<?> value) {
            for (Object constant : value.getDeclaringClass().getEnumConstants()) {
                if (((Enum<?>) constant).name().equalsIgnoreCase(text)) return constant;
            }
        }
        return null;
    }
}
