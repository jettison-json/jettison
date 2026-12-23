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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import junit.framework.TestCase;

/**
 * The recursion depth limit is checked for the values of a Map converted to a
 * JSONObject, but a key is turned into a string with String.valueOf(). A key
 * that is a Collection or a Map holding a cycle or deep nesting would run that
 * into a StackOverflowError, which isn't a JSONException, so such a key is
 * rejected rather than stringified. Keys that aren't containers are unchanged.
 */
public class ContainerKeyRecursionTest extends TestCase {

    public void testCyclicCollectionKeyRejected() {
        Map<Object, String> map = new HashMap<Object, String>();
        List<Object> key = new ArrayList<Object>();
        map.put(key, "x");
        key.add(map); // key -> map -> key
        try {
            new JSONObject(map);
            fail("A cyclic Collection key should be rejected");
        } catch (JSONException ex) {
            assertTrue(ex.getMessage(), ex.getMessage().contains("can't be a key"));
        }
    }

    public void testDeeplyNestedCollectionKeyRejected() {
        List<Object> deep = new ArrayList<Object>();
        List<Object> cur = deep;
        for (int i = 0; i < 100000; i++) {
            List<Object> next = new ArrayList<Object>();
            cur.add(next);
            cur = next;
        }
        Map<Object, String> map = new IdentityHashMap<Object, String>();
        map.put(deep, "x");
        try {
            new JSONObject(map);
            fail("A deeply nested Collection key should be rejected");
        } catch (JSONException ex) {
            assertTrue(ex.getMessage(), ex.getMessage().contains("can't be a key"));
        }
    }

    public void testMapKeyRejected() throws JSONException {
        Map<Object, String> map = new HashMap<Object, String>();
        map.put(new HashMap<Object, Object>(), "x");
        try {
            new JSONObject(map);
            fail("A Map key should be rejected");
        } catch (JSONException ex) {
            assertTrue(ex.getMessage(), ex.getMessage().contains("can't be a key"));
        }
    }

    public void testSimpleKeysStillConverted() throws JSONException {
        Map<Object, Object> map = new HashMap<Object, Object>();
        map.put("s", "v");
        map.put(Integer.valueOf(123), "n");
        JSONObject json = new JSONObject(map);
        assertEquals("v", json.getString("s"));
        assertEquals("n", json.getString("123"));
    }
}
