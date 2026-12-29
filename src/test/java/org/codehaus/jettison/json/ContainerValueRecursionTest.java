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

import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import junit.framework.TestCase;

/**
 * A Collection or a Map that is put as an Object is stored as it is, and
 * converted to text with its toString(), which has no limit on the depth. Deep
 * nesting or a cycle has to fail with a JSONException, as it does for a
 * JSONObject or a JSONArray, rather than with a StackOverflowError.
 */
public class ContainerValueRecursionTest extends TestCase {

    private static final int DEEP = 100000;

    public void testPut() throws Exception {
        for (Object value : badValues()) {
            assertRejected(new JSONObject().put("k", value));
        }
    }

    public void testPutOpt() throws Exception {
        for (Object value : badValues()) {
            assertRejected(new JSONObject().putOpt("k", value));
        }
    }

    public void testAccumulate() throws Exception {
        for (Object value : badValues()) {
            assertRejected(new JSONObject().accumulate("k", value));
            assertRejected(new JSONObject().accumulate("k", "x").accumulate("k", value));
        }
    }

    public void testAppend() throws Exception {
        for (Object value : badValues()) {
            assertRejected(new JSONObject().append("k", value));
        }
    }

    public void testArrayPut() throws Exception {
        for (Object value : badValues()) {
            assertRejected(new JSONArray().put(value));
            assertRejected(new JSONArray().put(0, value));
        }
    }

    public void testObjectWithFields() throws Exception {
        for (Object value : badValues()) {
            Holder holder = new Holder();
            holder.field = value;
            assertRejected(new JSONObject(holder, new String[] {"field"}));
        }
    }

    public void testWriterValue() throws Exception {
        for (Object value : badValues()) {
            try {
                new JSONStringer().array().value(value);
                fail("Failure expected on the nesting depth");
            } catch (JSONException ex) {
                assertDepthMessage(ex);
            }
        }
    }

    public void testGetStringAndOptString() throws Exception {
        for (Object value : badValues()) {
            JSONObject object = new JSONObject().put("k", value);
            JSONArray array = new JSONArray().put(value);
            try {
                object.getString("k");
                fail("Failure expected on the nesting depth");
            } catch (JSONException ex) {
                assertDepthMessage(ex);
            }
            try {
                array.getString(0);
                fail("Failure expected on the nesting depth");
            } catch (JSONException ex) {
                assertDepthMessage(ex);
            }
            assertEquals("default", object.optString("k", "default"));
            assertEquals("default", array.optString(0, "default"));
        }
    }

    /**
     * The toString() of a JSONObject or a JSONArray starts again at depth 0 when
     * a Collection or a Map calls it, so a cycle can go through them as well.
     */
    public void testCycleThroughJSONObjectAndJSONArray() throws Exception {
        List<Object> list = new ArrayList<Object>();
        JSONObject object = new JSONObject().put("k", (Object) list);
        list.add(object);
        assertRejected(object);

        Map<Object, Object> map = new HashMap<Object, Object>();
        JSONArray array = new JSONArray().put((Object) map);
        map.put("k", array);
        assertRejected(array);
    }

    public void testCycleThroughAMapKey() throws Exception {
        Map<Object, Object> map = new HashMap<Object, Object>();
        List<Object> key = new ArrayList<Object>();
        map.put(key, "x");
        key.add(map);
        assertRejected(new JSONObject().put("k", (Object) map));
    }

    /** The depth of the object holding the value counts towards the limit. */
    public void testTheLimitIsTheSameForEveryMethod() throws Exception {
        int limit = JSONObject.getGlobalRecursionDepthLimit();
        // the object is at depth 0, so the innermost list is at the limit
        JSONObject object = new JSONObject().put("k", nestedLists(limit));
        String expected = object.toString();
        assertNotNull(expected);
        assertEquals(expected, object.write(new StringWriter()).toString());
        assertEquals("{\"k\": " + expected.substring("{\"k\":".length(), expected.length() - 1) + "}",
            object.toString(0).replace("\n", ""));

        assertRejected(new JSONObject().put("k", nestedLists(limit + 1)));
        assertRejected(new JSONObject().put("a", new JSONObject().put("k", nestedLists(limit))));
    }

    /**
     * A value that occurs many times is only checked once, as otherwise the
     * time taken would double with each of these levels.
     */
    public void testSharedValuesAreCheckedOnce() throws Exception {
        List<Object> shared = new ArrayList<Object>();
        for (int i = 0; i < 100; i++) {
            shared = new ArrayList<Object>(Arrays.<Object>asList(shared, shared));
        }
        assertRejected(new JSONObject().put("k", (Object) Arrays.asList(shared, nestedLists(DEEP))));
    }

    public void testOtherValuesAreWrittenAsBefore() throws Exception {
        Map<String, Object> map = Collections.<String, Object>singletonMap("a", Arrays.asList(1, 2));
        JSONObject object = new JSONObject().put("k", (Object) map);
        assertEquals("{\"k\":\"{a=[1, 2]}\"}", object.toString());
        assertEquals("{\"k\":\"{a=[1, 2]}\"}", object.write(new StringWriter()).toString());
        assertEquals("{\"k\": \"{a=[1, 2]}\"}", object.toString(0).replace("\n", ""));
        assertEquals("{a=[1, 2]}", object.getString("k"));
        assertEquals("{a=[1, 2]}", object.optString("k"));
    }

    /** toString() doesn't recurse for a Collection or a Map that directly contains itself. */
    public void testValueDirectlyContainingItselfIsWrittenAsBefore() throws Exception {
        List<Object> list = new ArrayList<Object>();
        list.add(list);
        assertEquals("[\"[(this Collection)]\"]", new JSONArray().put((Object) list).toString());
        Map<Object, Object> map = new HashMap<Object, Object>();
        map.put("a", map);
        assertEquals("[\"{a=(this Map)}\"]", new JSONArray().put((Object) map).toString());
    }

    public static class Holder {
        public Object field;
    }

    private static List<Object> badValues() {
        Map<Object, Object> cycle = new HashMap<Object, Object>();
        List<Object> list = new ArrayList<Object>();
        cycle.put("a", list);
        list.add(cycle);

        Object deepMaps = "x";
        for (int i = 0; i < DEEP; i++) {
            Map<Object, Object> map = new HashMap<Object, Object>();
            map.put("a", deepMaps);
            deepMaps = map;
        }
        return Arrays.asList(cycle, list, nestedLists(DEEP), deepMaps);
    }

    private static Object nestedLists(int depth) {
        Object value = "x";
        for (int i = 0; i < depth; i++) {
            List<Object> list = new ArrayList<Object>();
            list.add(value);
            value = list;
        }
        return value;
    }

    private static void assertRejected(JSONObject object) {
        assertNull(object.toString());
        try {
            object.toString(2);
            fail("Failure expected on the nesting depth");
        } catch (JSONException ex) {
            assertDepthMessage(ex);
        }
        try {
            object.write(new StringWriter());
            fail("Failure expected on the nesting depth");
        } catch (JSONException ex) {
            assertDepthMessage(ex);
        }
    }

    private static void assertRejected(JSONArray array) {
        assertNull(array.toString());
        try {
            array.toString(2);
            fail("Failure expected on the nesting depth");
        } catch (JSONException ex) {
            assertDepthMessage(ex);
        }
        try {
            array.write(new StringWriter());
            fail("Failure expected on the nesting depth");
        } catch (JSONException ex) {
            assertDepthMessage(ex);
        }
    }

    private static void assertDepthMessage(JSONException ex) {
        assertTrue(ex.getMessage(), ex.getMessage().contains("recursion depth limit"));
    }
}
