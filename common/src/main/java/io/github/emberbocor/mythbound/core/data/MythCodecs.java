package io.github.emberbocor.mythbound.core.data;

import java.util.HexFormat;
import java.util.Locale;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

public final class MythCodecs {
    /** {@code "#RRGGBB"} as an opaque ARGB color. */
    public static final Codec<Integer> HEX_COLOR = Codec.STRING.comapFlatMap(MythCodecs::parseColor,
            color -> String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF));
    /** Node and slot keys: lower case letters, digits, {@code _ - .}. */
    public static final Codec<String> KEY = Codec.STRING.validate(MythCodecs::validateKey);

    private MythCodecs() {
    }

    private static DataResult<Integer> parseColor(String value) {
        if (value.length() == 7 && value.charAt(0) == '#') {
            try {
                return DataResult.success(0xFF000000 | HexFormat.fromHexDigits(value, 1, 7));
            } catch (IllegalArgumentException ignored) {
                // falls through to the error
            }
        }
        return DataResult.error(() -> "Color must be \"#RRGGBB\", got '" + value + "'");
    }

    private static DataResult<String> validateKey(String value) {
        return !value.isEmpty() && value.chars().allMatch(c -> c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '-' || c == '.')
                ? DataResult.success(value)
                : DataResult.error(() -> "Key must use a-z 0-9 _ - . only, got '" + value + "'");
    }
}
