/*
Copyright (c) 2002 JSON.org

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

   http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
*/
package org.codehaus.jettison.json;

import java.math.BigDecimal;

/**
 * A JSONTokener takes a source string and extracts characters and tokens from
 * it. It is used by the JSONObject and JSONArray constructors to parse
 * JSON source strings.
 * @author JSON.org
 * @version 2
 */
public class JSONTokener {

    private static final String USE_BIGDECIMAL_JSONTOKENER_KEY = "jettison.json.jsontokener.use_bigdecimal";
    public static final boolean USE_BIGDECIMAL_JSONTOKENER = Boolean.getBoolean( USE_BIGDECIMAL_JSONTOKENER_KEY );
    protected boolean useBigDecimal = USE_BIGDECIMAL_JSONTOKENER; 

    final static int DEFAULT_OBJECT_KEY_LIMIT = 1000000;

    static volatile int OBJECT_KEY_LIMIT = DEFAULT_OBJECT_KEY_LIMIT;

    final static int DEFAULT_NUMBER_LENGTH_LIMIT = 1000;

    static volatile int NUMBER_LENGTH_LIMIT = DEFAULT_NUMBER_LENGTH_LIMIT;

    /**
     * Set the maximum length of a number that is parsed as a BigDecimal, when
     * BigDecimal parsing is enabled (the
     * "jettison.json.jsontokener.use_bigdecimal" system property). The time
     * taken to parse a BigDecimal grows faster than linearly with its length.
     * The default value is 1000.
     * @param newNumberLengthLimit the new number length limit to set
     */
    public static void setGlobalNumberLengthLimit(int newNumberLengthLimit) {
        NUMBER_LENGTH_LIMIT = newNumberLengthLimit;
    }

    /**
     * Get the maximum length of a number that is parsed as a BigDecimal.
     * The default value is 1000.
     * @return the number length limit
     */
    public static int getGlobalNumberLengthLimit() {
        return NUMBER_LENGTH_LIMIT;
    }


    /**
     * The index of the next character.
     */
    private int myIndex;


    /**
     * The source string being tokenized.
     */
    private String mySource;


    private int threshold = OBJECT_KEY_LIMIT;

    /**
     * The value of a limit that isn't set for this tokener, so that the
     * global limit applies.
     */
    private static final int USE_GLOBAL_LIMIT = -1;

    private int recursionDepthLimit = USE_GLOBAL_LIMIT;

    private int arrayLengthLimit = USE_GLOBAL_LIMIT;

    private int numberLengthLimit = USE_GLOBAL_LIMIT;

    private int recursionDepth;

    /**
     * Construct a JSONTokener from a string.
     *
     * @param s     A source string.
     */
    public JSONTokener(String s) {
        this.myIndex = 0;
        this.mySource = stripByteOrderMark(s).trim();
        this.threshold = OBJECT_KEY_LIMIT;
    }

    /**
     * Construct a JSONTokener from a string.
     *
     * @param s     A source string.
     * @param threshold     A source threshold.
     */
    public JSONTokener(String s, int threshold) {
        this.myIndex = 0;
        this.mySource = stripByteOrderMark(s).trim();
        this.threshold = threshold;
    }

    /**
     * Remove a leading Unicode byte order mark (U+FEFF), e.g. from a UTF-8 file
     * saved on Windows, which RFC 8259 allows a JSON parser to ignore.
     */
    private static String stripByteOrderMark(String s) {
        return !s.isEmpty() && s.charAt(0) == '\uFEFF' ? s.substring(1) : s;
    }

    public int getThreshold() {
    	return threshold;
    }

    /**
     * Set the limit for the number of keys of a JSONObject that is read by
     * this tokener. This is the same limit as the threshold of
     * {@link #JSONTokener(String, int)}.
     * @param newObjectKeyLimit the new object key limit, or 0 for no limit
     * @throws IllegalArgumentException If the limit is negative.
     */
    public void setObjectKeyLimit(int newObjectKeyLimit) {
        checkLimit("object key", newObjectKeyLimit);
        this.threshold = newObjectKeyLimit;
    }

    /**
     * Set how deeply the objects and arrays read by this tokener can be
     * nested, instead of the limit for the whole JVM that
     * {@link JSONObject#setGlobalRecursionDepthLimit(int)} sets. The limit
     * only applies to parsing: converting the result to text is still
     * covered by the global limit. Without a limit, text that is nested too
     * deeply causes a StackOverflowError.
     * @param newRecursionDepthLimit the new recursion depth limit, or 0 for no limit
     * @throws IllegalArgumentException If the limit is negative.
     */
    public void setRecursionDepthLimit(int newRecursionDepthLimit) {
        this.recursionDepthLimit = checkLimit("recursion depth", newRecursionDepthLimit);
    }

    /**
     * Get the recursion depth limit that applies to this tokener.
     * @return the limit set for this tokener (Integer.MAX_VALUE for no limit), or else the global limit
     */
    public int getRecursionDepthLimit() {
        return recursionDepthLimit == USE_GLOBAL_LIMIT ? JSONObject.RECURSION_DEPTH_LIMIT : recursionDepthLimit;
    }

    /**
     * Set the maximum length of a JSONArray that is read by this tokener,
     * instead of the limit for the whole JVM that
     * {@link JSONArray#setGlobalArrayLengthLimit(int)} sets. It also applies
     * to the JSONArray that holds the values of a key that is repeated in an
     * object.
     * @param newArrayLengthLimit the new array length limit, or 0 for no limit
     * @throws IllegalArgumentException If the limit is negative.
     */
    public void setArrayLengthLimit(int newArrayLengthLimit) {
        this.arrayLengthLimit = checkLimit("array length", newArrayLengthLimit);
    }

    /**
     * Get the array length limit that applies to this tokener.
     * @return the limit set for this tokener (Integer.MAX_VALUE for no limit), or else the global limit
     */
    public int getArrayLengthLimit() {
        return arrayLengthLimit == USE_GLOBAL_LIMIT ? JSONArray.ARRAY_LENGTH_LIMIT : arrayLengthLimit;
    }

    /**
     * Set the maximum length of a number that this tokener parses as a
     * BigDecimal, instead of the limit for the whole JVM that
     * {@link #setGlobalNumberLengthLimit(int)} sets.
     * @param newNumberLengthLimit the new number length limit, or 0 for no limit
     * @throws IllegalArgumentException If the limit is negative.
     */
    public void setNumberLengthLimit(int newNumberLengthLimit) {
        this.numberLengthLimit = checkLimit("number length", newNumberLengthLimit);
    }

    /**
     * Get the number length limit that applies to this tokener.
     * @return the limit set for this tokener (Integer.MAX_VALUE for no limit), or else the global limit
     */
    public int getNumberLengthLimit() {
        return numberLengthLimit == USE_GLOBAL_LIMIT ? NUMBER_LENGTH_LIMIT : numberLengthLimit;
    }

    // No limit is returned as Integer.MAX_VALUE, so that the code that applies
    // a limit only has to compare with it
    private static int checkLimit(String name, int limit) {
        if (limit < 0) {
            throw new IllegalArgumentException("The " + name + " limit can't be negative: " + limit);
        }
        return limit == 0 ? Integer.MAX_VALUE : limit;
    }

    /**
     * Back up one character. This provides a sort of lookahead capability,
     * so that you can test for a digit or letter before attempting to parse
     * the next number or identifier.
     */
    public void back() {
        if (this.myIndex > 0) {
            this.myIndex -= 1;
        }
    }



    /**
     * Get the hex value of a character (base16).
     * @param c A character between '0' and '9' or between 'A' and 'F' or
     * between 'a' and 'f'.
     * @return  An int between 0 and 15, or -1 if c was not a hex digit.
     */
    public static int dehexchar(char c) {
        if (c >= '0' && c <= '9') {
            return c - '0';
        }
        if (c >= 'A' && c <= 'F') {
            return c - ('A' - 10);
        }
        if (c >= 'a' && c <= 'f') {
            return c - ('a' - 10);
        }
        return -1;
    }


    /**
     * Determine if the source string still contains characters that next()
     * can consume.
     * @return true if not yet at the end of the source.
     */
    public boolean more() {
        return this.myIndex < this.mySource.length();
    }


    /**
     * Get the next character in the source string.
     *
     * @return The next character, or 0 if past the end of the source string.
     */
    public char next() {
        if (more()) {
            char c = this.mySource.charAt(this.myIndex);
            this.myIndex += 1;
            return c;
        }
        return 0;
    }


    /**
     * Consume the next character, and check that it matches a specified
     * character.
     * @param c The character to match.
     * @return The character.
     * @throws JSONException if the character does not match.
     */
    public char next(char c) throws JSONException {
        char n = next();
        if (n != c) {
            throw syntaxError("Expected '" + printable(c) + "' and instead saw '" +
                    printable(n) + "'.");
        }
        return n;
    }


    /**
     * Get the next n characters.
     *
     * @param n     The number of characters to take.
     * @return      A string of n characters.
     * @throws JSONException
     *   Substring bounds error if there are not
     *   n characters remaining in the source string.
     */
     public String next(int n) throws JSONException {
         int i = this.myIndex;
         int j = i + n;
         if (j > this.mySource.length()) {
            throw syntaxError("Substring bounds error");
         }
         this.myIndex += n;
         return this.mySource.substring(i, j);
     }


    /**
     * Get the next char in the string, skipping whitespace
     * and comments (slashslash, slashstar, and hash).
     * @throws JSONException JSONException
     * @return  A character, or 0 if there are no more characters.
     */
    public char nextClean() throws JSONException {
        for (;;) {
            char c = next();
            if (c == '/') {
                switch (next()) {
                case '/':
                    do {
                        c = next();
                    } while (c != '\n' && c != '\r' && c != 0);
                    break;
                case '*':
                    for (;;) {
                        c = next();
                        if (c == 0) {
                            throw syntaxError("Unclosed comment.");
                        }
                        if (c == '*') {
                            char n = next();
                            if (n == '/') {
                                break;
                            }
                            // n may be another '*' that ends the comment, e.g. "**/",
                            // so read it again (next() doesn't advance at the end)
                            if (n != 0) {
                                back();
                            }
                        }
                    }
                    break;
                default:
                    if (!more()) {
                        throw syntaxError("The JSON text is malformed");
                    }
                    back();
                    return '/';
                }
            } else if (c == '#') {
                do {
                    c = next();
                } while (c != '\n' && c != '\r' && c != 0);
            } else if (c == 0 || c > ' ') {
                return c;
            }
        }
    }


    /**
     * Check that the text holds no further content, as it must after the
     * single value of a complete JSON text. Whitespace and the comments the
     * tokener accepts are allowed.
     * <p>
     * nextClean() returns 0 both at the end of the text and for a NUL
     * character in it, so the end of the text is the case where nothing is
     * left to read. A NUL only survives the constructor's trim() when some
     * other character follows it, so there is always content left to find.
     * @throws JSONException If any other content follows the value.
     */
    public void checkEndOfText() throws JSONException {
        if (nextClean() != 0 || more()) {
            back();
            throw syntaxError("Unexpected content after the JSON value");
        }
    }


    /**
     * Return the characters up to the next close quote character.
     * Backslash processing is done. The formal JSON format does not
     * allow strings in single quotes, but an implementation is allowed to
     * accept them.
     * @param quote The quoting character, either
     *      <code>"</code>&nbsp;<small>(double quote)</small> or
     *      <code>'</code>&nbsp;<small>(single quote)</small>.
     * @return      A String.
     * @throws JSONException Unterminated string.
     */
    public String nextString(char quote) throws JSONException {
        char c;
        StringBuilder sb = new StringBuilder();
        for (;;) {
            c = next();
            switch (c) {
            case 0:
            case '\n':
            case '\r':
                throw syntaxError("Unterminated string");
            case '\\':
                c = next();
                switch (c) {
                case 'b':
                    sb.append('\b');
                    break;
                case 't':
                    sb.append('\t');
                    break;
                case 'n':
                    sb.append('\n');
                    break;
                case 'f':
                    sb.append('\f');
                    break;
                case 'r':
                    sb.append('\r');
                    break;
                case 'u':
                    sb.append(nextUnicodeEscape());
                    break;
                default:
                    sb.append(c);
                }
                break;
            default:
                if (c == quote) {
                    return sb.toString();
                }
                sb.append(c);
            }
        }
    }


    /**
     * Get the character denoted by the four hexadecimal digits of a unicode
     * escape, whose backslash and 'u' have already been read.
     * @return The escaped character.
     * @throws JSONException If fewer than four characters remain, or one of
     * the four is not a hexadecimal digit.
     */
    private char nextUnicodeEscape() throws JSONException {
        // read with dehexchar rather than Integer.parseInt, which also reads a
        // sign and any Unicode digits, not only the four hexadecimal digits
        String digits = next(4);
        int value = 0;
        for (int i = 0; i < 4; i++) {
            int digit = dehexchar(digits.charAt(i));
            if (digit < 0) {
                throw syntaxError("Illegal escape.");
            }
            value = (value << 4) + digit;
        }
        return (char) value;
    }


    /**
     * Get the text up but not including the specified character or the
     * end of line, whichever comes first.
     * @param  d A delimiter character.
     * @return   A string.
     */
    public String nextTo(char d) {
        StringBuilder sb = new StringBuilder();
        for (;;) {
            char c = next();
            if (c == d || c == 0 || c == '\n' || c == '\r') {
                if (c != 0) {
                    back();
                }
                return sb.toString().trim();
            }
            sb.append(c);
        }
    }


    /**
     * Get the text up but not including one of the specified delimeter
     * characters or the end of line, whichever comes first.
     * @param delimiters A set of delimiter characters.
     * @return A string, trimmed.
     */
    public String nextTo(String delimiters) {
        char c;
        StringBuilder sb = new StringBuilder();
        for (;;) {
            c = next();
            if (delimiters.indexOf(c) >= 0 || c == 0 ||
                    c == '\n' || c == '\r') {
                if (c != 0) {
                    back();
                }
                return sb.toString().trim();
            }
            sb.append(c);
        }
    }


    /**
     * Get the next value. The value can be a Boolean, Double/BigDecimal
     * (depending on -Djettison.json.jsontokener.use_bigdecimal), Integer,
     * JSONArray, JSONObject, Long, or String, or the JSONObject.NULL object.
     * @throws JSONException If syntax error.
     *
     * @return An object.
     */
    public Object nextValue() throws JSONException {
        char c = nextClean();
        String s;

        switch (c) {
            case '"':
            case '\'':
                return nextString(c);
            case '{':
                back();
                return newJSONObject();
            case '[':
                back();
                return newJSONArray();
        }

        /*
         * Handle unquoted text. This could be the values true, false, or
         * null, or it can be a number. An implementation (such as this one)
         * is allowed to also accept non-standard forms.
         *
         * Accumulate characters until we reach the end of the text or a
         * formatting character.
         */

        StringBuilder sb = new StringBuilder();
        char b = c;
        while (c >= ' ' && ",:]}/\\\"[{;=#".indexOf(c) < 0) {
            sb.append(c);
            c = next();
        }
        back();

        /*
         * If it is true, false, or null, return the proper value.
         */

        s = sb.toString().trim();
        if (s.equals("")) {
            throw syntaxError("Missing value.");
        }
        if (s.equalsIgnoreCase("true")) {
            return Boolean.TRUE;
        }
        if (s.equalsIgnoreCase("false")) {
            return Boolean.FALSE;
        }
        if (s.equalsIgnoreCase("null")) {
            return JSONObject.EXPLICIT_NULL;
        }

        /*
         * If it might be a number, try converting it as a decimal number. If a
         * number cannot be produced, then the value will just be a string. Note
         * that leading zeros, the plus sign and the implied string convention
         * are non-standard. A JSON parser is free to accept non-JSON forms as
         * long as it accepts all correct JSON forms. Numbers with a leading
         * zero are read as decimal, not octal, and hex (0x) values are not
         * converted, as JSON does not support either.
         */

        if ((b >= '0' && b <= '9') || b == '.' || b == '-' || b == '+') {
            return toNumber(s);
        }
        return s;
    }

    /*
     * Convert the text to an Integer, a Long, or a BigDecimal or Double, if
     * possible, or else return it as it is. This used to try each conversion
     * in turn, catching the exception if it failed, but the cost of creating
     * an exception is proportional to the depth of the stack, which made
     * reading numbers other than ints in deeply nested JSON slow. So the text
     * is checked first, to only convert it if the conversion succeeds, giving
     * the same result as before.
     */
    private Object toNumber(String s) throws JSONException {
        Object integer = toInteger(s);
        if (integer != null) {
            return integer;
        }
        if (useBigDecimal && s.length() > getNumberLengthLimit()) {
            throw syntaxError("Number length limit of " + getNumberLengthLimit() + " exceeded");
        }
        if (useBigDecimal ? isBigDecimal(s) : isDouble(s)) {
            try {
                if (useBigDecimal) {
                    return new BigDecimal(s);
                } else {
                    return new Double(s);
                }
            }  catch (Exception g) {
                // not expected, but the text is returned as it was before
            }
        }
        return s;
    }

    /*
     * The value of the text as Integer.valueOf(s) gives it, or else as
     * Long.valueOf(s) gives it, or null if neither does.
     */
    private static Object toInteger(String s) {
        int len = s.length();
        int i = 0;
        boolean negative = false;
        if (len > 0 && (s.charAt(0) == '-' || s.charAt(0) == '+')) {
            negative = s.charAt(0) == '-';
            i = 1;
        }
        if (i == len) {
            return null;
        }
        // the value of the first 18 significant digits, which fits in a long
        long value = 0;
        int significant = 0;
        int last = 0;
        for (; i < len; i++) {
            // as Integer.parseInt and Long.parseLong read digits
            int digit = Character.digit(s.charAt(i), 10);
            if (digit < 0) {
                return null;
            }
            if (significant > 0 || digit != 0) {
                significant++;
                if (significant <= 18) {
                    value = value * 10 + digit;
                } else {
                    last = digit;
                }
            }
        }
        if (significant <= 18) {
            if (negative) {
                value = -value;
            }
            if (value >= Integer.MIN_VALUE && value <= Integer.MAX_VALUE) {
                return Integer.valueOf((int) value);
            }
            return Long.valueOf(value);
        }
        // 19 digits fit in a long if they're no more than 9223372036854775807,
        // or 9223372036854775808 if negative
        if (significant == 19 && (value < 922337203685477580L
            || (value == 922337203685477580L && last <= (negative ? 8 : 7)))) {
            return Long.valueOf(negative ? -value * 10 - last : value * 10 + last);
        }
        return null;
    }

    /*
     * Whether new Double(s) converts the text, which is trimmed, as described
     * by Double.valueOf(String): a decimal or hexadecimal floating point
     * number, or NaN or Infinity, with an optional sign.
     */
    private static boolean isDouble(String s) {
        int len = s.length();
        int i = 0;
        if (i < len && (s.charAt(i) == '-' || s.charAt(i) == '+')) {
            i++;
        }
        if (s.startsWith("NaN", i)) {
            return i + 3 == len;
        }
        if (s.startsWith("Infinity", i)) {
            return i + 8 == len;
        }
        if (i + 1 < len && s.charAt(i) == '0' && (s.charAt(i + 1) == 'x' || s.charAt(i + 1) == 'X')) {
            return isHexDouble(s, i + 2);
        }
        int digits = 0;
        while (i < len && isAsciiDigit(s.charAt(i))) {
            i++;
            digits++;
        }
        if (i < len && s.charAt(i) == '.') {
            i++;
            while (i < len && isAsciiDigit(s.charAt(i))) {
                i++;
                digits++;
            }
        }
        if (digits == 0) {
            return false;
        }
        if (i < len && (s.charAt(i) == 'e' || s.charAt(i) == 'E')) {
            i = skipExponent(s, i + 1, false);
            if (i < 0) {
                return false;
            }
        }
        if (i < len && "fFdD".indexOf(s.charAt(i)) >= 0) {
            i++;
        }
        return i == len;
    }

    // a hexadecimal floating point number after "0x": hex digits with an
    // optional point, and a binary exponent
    private static boolean isHexDouble(String s, int i) {
        int len = s.length();
        int digits = 0;
        while (i < len && isHexDigit(s.charAt(i))) {
            i++;
            digits++;
        }
        if (i < len && s.charAt(i) == '.') {
            i++;
            while (i < len && isHexDigit(s.charAt(i))) {
                i++;
                digits++;
            }
        }
        if (digits == 0 || i == len || (s.charAt(i) != 'p' && s.charAt(i) != 'P')) {
            return false;
        }
        i = skipExponent(s, i + 1, false);
        if (i < 0) {
            return false;
        }
        if (i < len && "fFdD".indexOf(s.charAt(i)) >= 0) {
            i++;
        }
        return i == len;
    }

    /*
     * Whether new BigDecimal(s) converts the text: a decimal number with an
     * optional sign and exponent, whose digits may be any Unicode digits.
     */
    private static boolean isBigDecimal(String s) {
        int len = s.length();
        int i = 0;
        if (i < len && (s.charAt(i) == '-' || s.charAt(i) == '+')) {
            i++;
        }
        int digits = 0;
        boolean point = false;
        for (; i < len; i++) {
            char c = s.charAt(i);
            if (c == '.') {
                if (point) {
                    return false;
                }
                point = true;
            } else if (Character.isDigit(c)) {
                digits++;
            } else {
                break;
            }
        }
        if (digits == 0) {
            return false;
        }
        if (i == len) {
            return true;
        }
        if (s.charAt(i) != 'e' && s.charAt(i) != 'E') {
            return false;
        }
        int end = skipExponent(s, i + 1, true);
        if (end != len) {
            return false;
        }
        // An exponent of up to 9 significant digits can't make the scale of
        // the number overflow. A larger one is rare, and BigDecimal decides.
        int significant = 0;
        for (int j = i + 1; j < len; j++) {
            if (significant > 0 || Character.digit(s.charAt(j), 10) > 0) {
                significant++;
            }
        }
        return significant <= 9 || isBigDecimalWithLargeExponent(s);
    }

    private static boolean isBigDecimalWithLargeExponent(String s) {
        try {
            new BigDecimal(s);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    // the index after the optional sign and the digits of an exponent, or -1
    // if it has no digits
    private static int skipExponent(String s, int i, boolean unicodeDigits) {
        int len = s.length();
        if (i < len && (s.charAt(i) == '-' || s.charAt(i) == '+')) {
            i++;
        }
        int start = i;
        while (i < len && (unicodeDigits ? Character.isDigit(s.charAt(i)) : isAsciiDigit(s.charAt(i)))) {
            i++;
        }
        return i == start ? -1 : i;
    }

    private static boolean isAsciiDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private static boolean isHexDigit(char c) {
        return isAsciiDigit(c) || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
    }

    protected JSONObject newJSONObject() throws JSONException {
        checkRecursionDepth();
        JSONObject object = new JSONObject(this);
        recursionDepth--;
        return object;
    }

    protected JSONArray newJSONArray() throws JSONException {
        checkRecursionDepth();
        JSONArray array = new JSONArray(this);
        recursionDepth--;
        return array;
    }

    private void checkRecursionDepth() throws JSONException {
        recursionDepth++;
        if (recursionDepth > getRecursionDepthLimit()) {
            throw new JSONException("JSONTokener has reached recursion depth limit of " + getRecursionDepthLimit());
        }
    }
    
    /**
     * Skip characters until the next character is the requested character.
     * If the requested character is not found, no characters are skipped.
     * @param to A character to skip to.
     * @return The requested character, or zero if the requested character
     * is not found.
     */
    public char skipTo(char to) {
        char c;
        int index = this.myIndex;
        do {
            c = next();
            if (c == 0) {
                this.myIndex = index;
                return c;
            }
        } while (c != to);
        back();
        return c;
    }


    /**
     * Skip characters until past the requested string.
     * If it is not found, we are left at the end of the source.
     * @param to A string to skip past.
     */
    public void skipPast(String to) {
        this.myIndex = this.mySource.indexOf(to, this.myIndex);
        if (this.myIndex < 0) {
            this.myIndex = this.mySource.length();
        } else {
            this.myIndex += to.length();
        }
    }


    /**
     * Make a JSONException to signal a syntax error.
     *
     * @param message The error message.
     * @return  A JSONException object, suitable for throwing
     */
    public JSONException syntaxError(String message) {
        return new JSONException(message + toString(), 0, myIndex);
    }


    /**
     * Make a printable string of this JSONTokener, giving the current
     * position and a short excerpt of the source around it. The whole source
     * is deliberately not included, as it may be large or contain sensitive
     * data, and the result is often used in exception messages that end up
     * in logs. Control characters in the excerpt are escaped.
     *
     * @return " at character [this.myIndex] near '[excerpt]'"
     */
    public String toString() {
        return " at character " + this.myIndex + " near '" + excerpt() + "'";
    }


    /**
     * The number of characters either side of the current position to
     * include in error messages.
     */
    private static final int EXCERPT_RADIUS = 20;


    /**
     * Get an escaped excerpt of the source around the current position,
     * with "..." marking any text that was cut off.
     */
    private String excerpt() {
        int length = this.mySource.length();
        int start = Math.max(0, Math.min(this.myIndex, length) - EXCERPT_RADIUS);
        int end = Math.min(length, Math.max(this.myIndex, 0) + EXCERPT_RADIUS);
        // Don't split a surrogate pair at either end
        if (start > 0 && Character.isLowSurrogate(this.mySource.charAt(start))) {
            start--;
        }
        if (end < length && Character.isHighSurrogate(this.mySource.charAt(end - 1))) {
            end++;
        }

        StringBuilder sb = new StringBuilder();
        if (start > 0) {
            sb.append("...");
        }
        for (int i = start; i < end; i++) {
            appendEscaped(sb, this.mySource.charAt(i));
        }
        if (end < length) {
            sb.append("...");
        }
        return sb.toString();
    }


    /**
     * Append a character, escaping control and line separator characters so
     * that the result is a single printable line.
     */
    private static void appendEscaped(StringBuilder sb, char c) {
        switch (c) {
        case '\n':
            sb.append("\\n");
            break;
        case '\r':
            sb.append("\\r");
            break;
        case '\t':
            sb.append("\\t");
            break;
        default:
            if (Character.isISOControl(c) || c == '\u2028' || c == '\u2029') {
                String hex = Integer.toHexString(c);
                sb.append("\\u");
                for (int i = hex.length(); i < 4; i++) {
                    sb.append('0');
                }
                sb.append(hex);
            } else {
                sb.append(c);
            }
        }
    }


    /**
     * Get a printable form of a single character for an error message.
     */
    private static String printable(char c) {
        StringBuilder sb = new StringBuilder();
        appendEscaped(sb, c);
        return sb.toString();
    }
}