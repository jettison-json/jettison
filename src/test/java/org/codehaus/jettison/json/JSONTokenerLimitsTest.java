/**
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.codehaus.jettison.json;

import org.codehaus.jettison.JSONSequenceTooLargeException;

import junit.framework.TestCase;

/**
 * The limits that are set on a single JSONTokener, without changing the
 * global limits.
 */
public class JSONTokenerLimitsTest extends TestCase {

    public void testRecursionDepthLimit() throws Exception {
        JSONTokener tokener = new JSONTokener("{\"a\":{\"b\":[1]}}");
        tokener.setRecursionDepthLimit(2);
        assertEquals("{\"a\":{\"b\":[1]}}", new JSONObject(tokener).toString());

        tokener = new JSONTokener("{\"a\":{\"b\":[[1]]}}");
        tokener.setRecursionDepthLimit(2);
        try {
            new JSONObject(tokener);
            fail("The recursion depth limit should apply");
        } catch (JSONException ex) {
            assertEquals("JSONTokener has reached recursion depth limit of 2", ex.getMessage());
        }
    }

    public void testRecursionDepthLimitCanBeHigherThanTheGlobalLimit() throws Exception {
        int depth = JSONObject.getGlobalRecursionDepthLimit() + 50;
        try {
            new JSONArray(nestedArrays(depth));
            fail("The global recursion depth limit should apply");
        } catch (JSONException ex) {
            // expected
        }
        for (int limit : new int[] { depth, 0 }) {
            JSONTokener tokener = new JSONTokener(nestedArrays(depth));
            tokener.setRecursionDepthLimit(limit);
            assertEquals(1, new JSONArray(tokener).length());
        }
    }

    public void testArrayLengthLimit() throws Exception {
        assertEquals(3, parseArray("[1,2,3]", 3).length());
        assertArrayTooLong("[1,2,3,4]", 3);
        // elided elements count too
        assertArrayTooLong("[1,,,4]", 3);
        // as do those of a nested array
        assertArrayTooLong("[[1,2,3,4]]", 3);
    }

    public void testArrayLengthLimitAppliesToRepeatedKeys() throws Exception {
        assertEquals("{\"a\":[1,2,3]}", parseObject("{\"a\":1,\"a\":2,\"a\":3}", 3).toString());
        assertObjectArrayTooLong("{\"a\":1,\"a\":2,\"a\":3,\"a\":4}", 3);
        assertObjectArrayTooLong("{\"a\":1,\"a\":2}", 1);
        assertObjectArrayTooLong("{\"a\":[1,2,3],\"a\":4}", 3);
    }

    public void testArrayLengthLimitCanBeHigherThanTheGlobalLimit() throws Exception {
        int originalLimit = JSONArray.getGlobalArrayLengthLimit();
        JSONArray.setGlobalArrayLengthLimit(2);
        try {
            for (int limit : new int[] { 4, 0 }) {
                assertEquals(4, parseArray("[1,2,3,4]", limit).length());
                assertEquals("{\"a\":[1,2,3,4]}",
                    parseObject("{\"a\":1,\"a\":2,\"a\":3,\"a\":4}", limit).toString());
            }
        } finally {
            JSONArray.setGlobalArrayLengthLimit(originalLimit);
        }
    }

    public void testRepeatedKeyWithNonFiniteValueIsRejected() {
        try {
            new JSONObject("{\"a\":1,\"a\":1e999}");
            fail("A non-finite number should be rejected");
        } catch (JSONException ex) {
            assertTrue(ex.getMessage(), ex.getMessage().contains("non-finite"));
        }
    }

    public void testObjectKeyLimitIsTheThreshold() throws Exception {
        String json = "{\"a\":1,\"b\":2,\"c\":3}";
        JSONTokener tokener = new JSONTokener(json);
        tokener.setObjectKeyLimit(2);
        assertEquals(2, tokener.getThreshold());
        try {
            new JSONObject(tokener);
            fail("The object key limit should apply");
        } catch (JSONSequenceTooLargeException ex) {
            // expected
        }

        tokener = new JSONTokener(json, 2);
        tokener.setObjectKeyLimit(0);
        assertEquals(3, new JSONObject(tokener).length());
    }

    public void testNumberLengthLimit() throws Exception {
        assertEquals("1.234", bigDecimalTokener("1.234", 5).nextValue().toString());
        try {
            bigDecimalTokener("1.2345", 5).nextValue();
            fail("The number length limit should apply");
        } catch (JSONException ex) {
            assertTrue(ex.getMessage(), ex.getMessage().startsWith("Number length limit of 5 exceeded"));
        }
        StringBuilder number = new StringBuilder("1.");
        for (int i = 0; i < JSONTokener.getGlobalNumberLengthLimit(); i++) {
            number.append('1');
        }
        assertEquals(number.toString(), bigDecimalTokener(number.toString(), 0).nextValue().toString());
    }

    public void testGlobalLimitsApplyByDefault() {
        JSONTokener tokener = new JSONTokener("{}");
        int originalLimit = JSONObject.getGlobalRecursionDepthLimit();
        JSONObject.setGlobalRecursionDepthLimit(7);
        try {
            assertEquals(7, tokener.getRecursionDepthLimit());
        } finally {
            JSONObject.setGlobalRecursionDepthLimit(originalLimit);
        }
        assertEquals(JSONArray.getGlobalArrayLengthLimit(), tokener.getArrayLengthLimit());
        assertEquals(JSONTokener.getGlobalNumberLengthLimit(), tokener.getNumberLengthLimit());
    }

    public void testLimitsDoNotAffectOtherTokeners() throws Exception {
        int depth = JSONObject.getGlobalRecursionDepthLimit();
        int length = JSONArray.getGlobalArrayLengthLimit();
        int number = JSONTokener.getGlobalNumberLengthLimit();
        int keys = new JSONTokener("{}").getThreshold();
        JSONTokener tokener = new JSONTokener("{}");
        tokener.setRecursionDepthLimit(1);
        tokener.setArrayLengthLimit(1);
        tokener.setNumberLengthLimit(1);
        tokener.setObjectKeyLimit(1);

        JSONTokener other = new JSONTokener("{}");
        assertEquals(depth, other.getRecursionDepthLimit());
        assertEquals(length, other.getArrayLengthLimit());
        assertEquals(number, other.getNumberLengthLimit());
        assertEquals(keys, other.getThreshold());
        assertEquals(depth, JSONObject.getGlobalRecursionDepthLimit());
        assertEquals(length, JSONArray.getGlobalArrayLengthLimit());
        assertEquals(number, JSONTokener.getGlobalNumberLengthLimit());
    }

    public void testNegativeLimitsAreRejected() {
        JSONTokener tokener = new JSONTokener("{}");
        assertRejected(() -> tokener.setRecursionDepthLimit(-1));
        assertRejected(() -> tokener.setArrayLengthLimit(-1));
        assertRejected(() -> tokener.setNumberLengthLimit(-1));
        int threshold = tokener.getThreshold();
        assertRejected(() -> tokener.setObjectKeyLimit(-1));
        assertEquals(threshold, tokener.getThreshold());
    }

    private static void assertRejected(Runnable setter) {
        try {
            setter.run();
        } catch (IllegalArgumentException ex) {
            return;
        }
        fail("A negative limit should be rejected");
    }

    private static JSONArray parseArray(String json, int limit) throws JSONException {
        JSONTokener tokener = new JSONTokener(json);
        tokener.setArrayLengthLimit(limit);
        return new JSONArray(tokener);
    }

    private static JSONObject parseObject(String json, int limit) throws JSONException {
        JSONTokener tokener = new JSONTokener(json);
        tokener.setArrayLengthLimit(limit);
        return new JSONObject(tokener);
    }

    private static void assertArrayTooLong(String json, int limit) throws JSONException {
        try {
            parseArray(json, limit);
        } catch (JSONSequenceTooLargeException ex) {
            assertEquals("JSONArray length limit of " + limit + " exceeded", ex.getMessage());
            return;
        }
        fail("The array length limit should apply to " + json);
    }

    private static void assertObjectArrayTooLong(String json, int limit) throws JSONException {
        try {
            parseObject(json, limit);
        } catch (JSONSequenceTooLargeException ex) {
            assertEquals("JSONArray length limit of " + limit + " exceeded", ex.getMessage());
            return;
        }
        fail("The array length limit should apply to " + json);
    }

    private static JSONTokener bigDecimalTokener(String json, int limit) {
        JSONTokener tokener = new JSONTokener(json);
        tokener.useBigDecimal = true;
        tokener.setNumberLengthLimit(limit);
        return tokener;
    }

    private static String nestedArrays(int depth) {
        StringBuilder json = new StringBuilder();
        for (int i = 0; i <= depth; i++) {
            json.append('[');
        }
        for (int i = 0; i <= depth; i++) {
            json.append(']');
        }
        return json.toString();
    }
}
