package org.codehaus.jettison.json;

import java.math.BigDecimal;

import junit.framework.TestCase;

public class JSONTokenerTest extends TestCase {
    
    public void testDoublePrecision() throws Exception {
        JSONTokener doubleTokener = new JSONTokener("9999999999999.9999");
        Object nextValue = doubleTokener.nextValue();
        assertEquals(Double.class, nextValue.getClass());
        assertEquals(Double.valueOf("1.0E13"), nextValue);
    }

    public void testBigDecimalPrecision() throws Exception {
        JSONTokener bigDecimalTokener = new JSONTokener("9999999999999.9999") {
            {
                this.useBigDecimal = true;
            }
        };
        Object nextValue = bigDecimalTokener.nextValue();
        assertEquals(BigDecimal.class, nextValue.getClass());
        assertEquals(new BigDecimal("9999999999999.9999"), nextValue);
    }

    public void testSyntaxErrorDoesNotIncludeWholeInput() {
        StringBuilder padding = new StringBuilder();
        for (int i = 0; i < 1000; i++) {
            padding.append('x');
        }
        String json = "{\"secret\":\"S3CR3T\",\"pad\":\"" + padding + "\" \"oops\":1}";
        try {
            new JSONObject(json);
            fail("Failure expected on malformed JSON");
        } catch (JSONException ex) {
            String message = ex.getMessage();
            assertTrue(message, message.startsWith("Expected a ',' or '}' at character "));
            assertFalse(message, message.contains("S3CR3T"));
            assertTrue(message, message.contains("...xxx"));
            assertTrue(message, message.length() < 150);
        }
    }

    public void testSyntaxErrorShowsShortInputInFull() {
        try {
            new JSONObject("{\"a\":1 \"b\":2}");
            fail("Failure expected on malformed JSON");
        } catch (JSONException ex) {
            assertTrue(ex.getMessage(), ex.getMessage().endsWith(" near '{\"a\":1 \"b\":2}'"));
        }
    }

    public void testSyntaxErrorEscapesControlCharacters() {
        try {
            new JSONObject("{\"a\":1,\r\n\"b\"\u2028\u0007 2}");
            fail("Failure expected on malformed JSON");
        } catch (JSONException ex) {
            String message = ex.getMessage();
            assertEquals(-1, message.indexOf('\n'));
            assertEquals(-1, message.indexOf('\r'));
            assertEquals(-1, message.indexOf('\u2028'));
            assertEquals(-1, message.indexOf('\u0007'));
            assertTrue(message, message.contains("\\r\\n\"b\"\\u2028\\u0007"));
        }
    }

    public void testSyntaxErrorEscapesUnexpectedCharacter() {
        JSONTokener tokener = new JSONTokener("a\nb");
        tokener.next();
        try {
            tokener.next('b');
            fail("Failure expected on unexpected character");
        } catch (JSONException ex) {
            assertTrue(ex.getMessage(), ex.getMessage().startsWith("Expected 'b' and instead saw '\\n'."));
            assertEquals(-1, ex.getMessage().indexOf('\n'));
        }
    }

    public void testSyntaxErrorColumnIsUnchanged() {
        try {
            new JSONObject("{\"a\":1 \"b\":2}");
            fail("Failure expected on malformed JSON");
        } catch (JSONException ex) {
            assertTrue(ex.getMessage(), ex.getMessage().contains("at character " + ex.getColumn() + " "));
        }
    }

    public void testBigDecimalAtNumberLengthLimit() throws Exception {
        String number = digits(JSONTokener.getGlobalNumberLengthLimit());
        Object value = bigDecimalTokener(number).nextValue();
        assertEquals(new BigDecimal(number), value);
    }

    public void testBigDecimalNumberLengthLimitExceeded() throws Exception {
        String number = digits(JSONTokener.getGlobalNumberLengthLimit() + 1);
        try {
            bigDecimalTokener(number).nextValue();
            fail("Failure expected when the number length limit is exceeded");
        } catch (JSONException ex) {
            String message = ex.getMessage();
            assertTrue(message, message.startsWith("Number length limit of 1000 exceeded at character "));
            assertTrue(message, message.length() < 150);
        }
    }

    public void testBigDecimalNumberLengthLimitInDocument() throws Exception {
        String json = "{\"a\":" + digits(5000) + "}";
        try {
            new JSONObject(bigDecimalTokener(json));
            fail("Failure expected when the number length limit is exceeded");
        } catch (JSONException ex) {
            assertTrue(ex.getMessage(), ex.getMessage().startsWith("Number length limit of 1000 exceeded"));
        }
    }

    public void testNumberLengthLimitDoesNotApplyWithoutBigDecimal() throws Exception {
        String number = digits(5000);
        Object value = new JSONTokener(number) {
            {
                this.useBigDecimal = false;
            }
        }.nextValue();
        assertEquals(Double.class, value.getClass());
    }

    public void testNumberLengthLimitIsConfigurable() throws Exception {
        int originalLimit = JSONTokener.getGlobalNumberLengthLimit();
        JSONTokener.setGlobalNumberLengthLimit(25);
        try {
            assertEquals(new BigDecimal("12345678901234567890.1234"),
                bigDecimalTokener("12345678901234567890.1234").nextValue());
            try {
                bigDecimalTokener("12345678901234567890.12345").nextValue();
                fail("Failure expected when the number length limit is exceeded");
            } catch (JSONException ex) {
                assertTrue(ex.getMessage(), ex.getMessage().startsWith("Number length limit of 25 exceeded"));
            }
        } finally {
            JSONTokener.setGlobalNumberLengthLimit(originalLimit);
        }
    }

    // https://github.com/jettison-json/jettison/issues/261
    public void testNegativeNumberLengthLimitIsRejected() {
        int originalLimit = JSONTokener.getGlobalNumberLengthLimit();
        try {
            JSONTokener.setGlobalNumberLengthLimit(-1);
            fail("Failure expected on a negative number length limit");
        } catch (IllegalArgumentException ex) {
            assertEquals("The number length limit can't be negative: -1", ex.getMessage());
            // the limit in use is kept
            assertEquals(originalLimit, JSONTokener.getGlobalNumberLengthLimit());
        } finally {
            JSONTokener.setGlobalNumberLengthLimit(originalLimit);
        }
    }

    // https://github.com/jettison-json/jettison/issues/261
    public void testZeroNumberLengthLimitMeansNoLimit() throws Exception {
        int originalLimit = JSONTokener.getGlobalNumberLengthLimit();
        JSONTokener.setGlobalNumberLengthLimit(0);
        try {
            assertEquals(Integer.MAX_VALUE, JSONTokener.getGlobalNumberLengthLimit());
            String number = digits(JSONTokener.DEFAULT_NUMBER_LENGTH_LIMIT + 1);
            assertEquals(new BigDecimal(number), bigDecimalTokener(number).nextValue());
        } finally {
            JSONTokener.setGlobalNumberLengthLimit(originalLimit);
        }
    }

    // https://github.com/jettison-json/jettison/issues/261
    public void testZeroOrNegativeObjectKeyLimitMeansNoLimit() throws Exception {
        int originalLimit = JSONTokener.OBJECT_KEY_LIMIT;
        // it is no limit, not the default one
        JSONTokener.OBJECT_KEY_LIMIT = 2;
        try {
            String json = "{\"a\":1,\"b\":2,\"c\":3}";
            assertEquals(json, new JSONObject(new JSONTokener(json, 0)).toString());
            // Apache CXF passes -1 if it has no limit for the keys
            assertEquals(json, new JSONObject(new JSONTokener(json, -1)).toString());
        } finally {
            JSONTokener.OBJECT_KEY_LIMIT = originalLimit;
        }
    }

    private static JSONTokener bigDecimalTokener(String json) {
        return new JSONTokener(json) {
            {
                this.useBigDecimal = true;
            }
        };
    }

    /**
     * A decimal number of the given length (including the decimal point),
     * too large to be parsed as a long.
     */
    private static String digits(int length) {
        StringBuilder sb = new StringBuilder("1");
        for (int i = 1; i < length - 2; i++) {
            sb.append((char) ('0' + (i % 10)));
        }
        return sb.append(".5").toString();
    }

    public void testNextN() throws Exception {
        JSONTokener tokener = new JSONTokener("abcd");
        assertEquals("", tokener.next(0));
        assertEquals("ab", tokener.next(2));
        // reading exactly the remaining characters
        assertEquals("cd", tokener.next(2));
        assertFalse(tokener.more());

        assertEquals("abcd", new JSONTokener("abcd").next(4));
        try {
            new JSONTokener("abcd").next(5);
            fail("Failure expected when reading past the end of the input");
        } catch (JSONException ex) {
            assertTrue(ex.getMessage(), ex.getMessage().contains("Substring bounds error"));
        }
    }

    public void testUnicodeEscapes() throws Exception {
        assertEquals("A", new JSONObject("{\"a\":\"\\u0041\"}").getString("a"));
        assertEquals("\uabcd\uABCD", new JSONObject("{\"a\":\"\\uabcd\\uABCD\"}").getString("a"));
        // a surrogate pair, written as an escape for each half
        assertEquals("\ud83d\ude00", new JSONObject("{\"a\":\"\\ud83d\\ude00\"}").getString("a"));

        // Integer.parseInt also read a sign and any Unicode digits, so an escape
        // of "+03C" gave '<', one of "+041" gave 'A' and one of "-001" gave U+FFFF
        String[] illegal = {"\\u+041", "\\u-001", "\\u+03C", "\\u\u0660\u0660\u0664\u0661",
            "\\u00 1", "\\ug000", "\\u012"};
        for (int i = 0; i < illegal.length; i++) {
            try {
                new JSONObject("{\"a\":\"" + illegal[i] + "\"}");
                fail("Failure expected on an illegal escape: " + illegal[i]);
            } catch (JSONException ex) {
                assertTrue(ex.getMessage(), ex.getMessage().startsWith("Illegal escape."));
            }
        }
    }

    public void testBlockComments() throws Exception {
        assertEquals("[1]", new JSONArray("[1 /* x */ ]").toString());
        // comments ending with more than one '*'
        assertEquals("[1]", new JSONArray("[1 /* x **/ ]").toString());
        assertEquals("[1]", new JSONArray("[1 /*** x ***/ ]").toString());
        assertEquals("[1,2]", new JSONArray("[1, /* a * b **/ 2]").toString());
        assertEquals("{\"a\":1}", new JSONObject("{/**/\"a\":/***/1}").toString());

        // unclosed comments, including ones ending with '*', are still rejected
        String[] unclosed = {"[1 /* x", "[1 /* x *", "[1 /* x **", "[1 /*"};
        for (String input : unclosed) {
            try {
                new JSONArray(input);
                fail("Failure expected on an unclosed comment: " + input);
            } catch (JSONException ex) {
                assertTrue(ex.getMessage(), ex.getMessage().startsWith("Unclosed comment"));
            }
        }
    }

    public void testIntegerConversions() throws Exception {
        assertConverts(false, "0", Integer.valueOf(0));
        assertConverts(false, "-0", Integer.valueOf(0));
        assertConverts(false, "+12", Integer.valueOf(12));
        assertConverts(false, "007", Integer.valueOf(7));
        assertConverts(false, "2147483647", Integer.valueOf(Integer.MAX_VALUE));
        assertConverts(false, "-2147483648", Integer.valueOf(Integer.MIN_VALUE));
        assertConverts(false, "2147483648", Long.valueOf(2147483648L));
        assertConverts(false, "-2147483649", Long.valueOf(-2147483649L));
        assertConverts(false, "9223372036854775807", Long.valueOf(Long.MAX_VALUE));
        assertConverts(false, "-9223372036854775808", Long.valueOf(Long.MIN_VALUE));
        assertConverts(false, "0009223372036854775807", Long.valueOf(Long.MAX_VALUE));
        // too large for a long
        assertConverts(false, "9223372036854775808", Double.valueOf("9223372036854775808"));
        assertConverts(true, "-9223372036854775809", new BigDecimal("-9223372036854775809"));
        // Integer.parseInt reads any Unicode digits
        assertConverts(false, "1\u0663", Integer.valueOf(13));
    }

    public void testDecimalConversions() throws Exception {
        assertConverts(false, "1.5", Double.valueOf(1.5));
        assertConverts(false, ".5", Double.valueOf(0.5));
        assertConverts(false, "-5.", Double.valueOf(-5.0));
        assertConverts(false, "1e5", Double.valueOf(1e5));
        assertConverts(false, "+1.5E-3", Double.valueOf(1.5e-3));
        assertConverts(false, "1e999", Double.valueOf(Double.POSITIVE_INFINITY));
        // forms Double.valueOf accepts
        assertConverts(false, "1.5f", Double.valueOf(1.5));
        assertConverts(false, "2d", Double.valueOf(2));
        assertConverts(false, "0x1p3", Double.valueOf(8));
        assertConverts(false, "-0X.8P1", Double.valueOf(-1));
        assertConverts(false, "-Infinity", Double.valueOf(Double.NEGATIVE_INFINITY));
        assertConverts(false, "+NaN", Double.valueOf(Double.NaN));
        // forms BigDecimal accepts
        assertConverts(true, "1.5", new BigDecimal("1.5"));
        assertConverts(true, "-.5e+3", new BigDecimal("-.5e+3"));
        assertConverts(true, "1e2147483647", new BigDecimal("1e2147483647"));
        assertConverts(true, "1.\u06635", new BigDecimal("1.35"));
    }

    public void testTextNotConverted() throws Exception {
        String[] texts = {"1a", "2021-01-01", "1.2.3", "1e", "1e+", "--1", "+", ".", "1 2",
            "0x1", "0x1.8", "1.5ff", "-NaNx", "1\u0663.5"};
        for (int i = 0; i < texts.length; i++) {
            assertConverts(false, texts[i], texts[i]);
        }
        String[] bigTexts = {"1.5f", "0x1p3", "-Infinity", "+NaN", "1e9999999999", "1e-2147483649", "1a"};
        for (int i = 0; i < bigTexts.length; i++) {
            assertConverts(true, bigTexts[i], bigTexts[i]);
        }
    }

    public void testNumbersInDeeplyNestedArrays() throws Exception {
        // Each number other than an int used to be converted by catching an
        // exception, which takes time proportional to the depth of the stack
        int depth = 490;
        int count = 50000;
        StringBuilder json = new StringBuilder();
        for (int i = 0; i < depth; i++) {
            json.append('[');
        }
        for (int i = 0; i < count; i++) {
            json.append(i > 0 ? "," : "").append(i % 3 == 0 ? "1.5" : i % 3 == 1 ? "12345678901" : "1a");
        }
        for (int i = 0; i < depth; i++) {
            json.append(']');
        }
        JSONArray array = new JSONArray(json.toString());
        for (int i = 1; i < depth; i++) {
            array = array.getJSONArray(0);
        }
        assertEquals(count, array.length());
        assertEquals(Double.valueOf(1.5), array.get(0));
        assertEquals(Long.valueOf(12345678901L), array.get(1));
        assertEquals("1a", array.get(2));
    }

    private static void assertConverts(final boolean bigDecimal, String text, Object expected) throws Exception {
        Object value = new JSONTokener(text) {
            {
                this.useBigDecimal = bigDecimal;
            }
        }.nextValue();
        assertEquals(text, expected.getClass(), value.getClass());
        assertEquals(text, expected, value);
    }
}
