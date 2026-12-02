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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.ObjectStreamClass;
import java.util.Base64;

import junit.framework.TestCase;

/**
 * Checks that JSONObject, JSONArray and JSONException stay serialization compatible
 * with the 1.5.7 release.
 */
public class SerializationCompatibilityTest extends TestCase {

    // Objects serialized with the 1.5.7 release (jettison-1.5.7.jar), Base64 encoded:
    // new JSONObject("{\"a\":1,\"b\":[1,\"x\",{\"c\":true}],\"s\":\"t\",\"d\":2.5}")
    private static final String JSON_OBJECT_1_5_7 =
        "rO0ABXNyACVvcmcuY29kZWhhdXMuamV0dGlzb24uanNvbi5KU09OT2JqZWN0l7PRfBiNwaUC" +
        "AAVaAA9kcm9wUm9vdEVsZW1lbnRaABhlc2NhcGVGb3J3YXJkU2xhc2hBbHdheXNaABF3cml0" +
        "ZU51bGxBc1N0cmluZ0wAD2lnbm9yZWRFbGVtZW50c3QAEExqYXZhL3V0aWwvTGlzdDtMAAlt" +
        "eUhhc2hNYXB0ABlMamF2YS91dGlsL0xpbmtlZEhhc2hNYXA7eHAAAQFwc3IAF2phdmEudXRp" +
        "bC5MaW5rZWRIYXNoTWFwNMBOXBBswPsCAAFaAAthY2Nlc3NPcmRlcnhyABFqYXZhLnV0aWwu" +
        "SGFzaE1hcAUH2sHDFmDRAwACRgAKbG9hZEZhY3RvckkACXRocmVzaG9sZHhwP0AAAAAAAAx3" +
        "CAAAABAAAAAEdAABYXNyABFqYXZhLmxhbmcuSW50ZWdlchLioKT3gYc4AgABSQAFdmFsdWV4" +
        "cgAQamF2YS5sYW5nLk51bWJlcoaslR0LlOCLAgAAeHAAAAABdAABYnNyACRvcmcuY29kZWhh" +
        "dXMuamV0dGlzb24uanNvbi5KU09OQXJyYXlNz8wO4uwQwQIAAloAGGVzY2FwZUZvcndhcmRT" +
        "bGFzaEFsd2F5c0wAC215QXJyYXlMaXN0dAAVTGphdmEvdXRpbC9BcnJheUxpc3Q7eHABc3IA" +
        "E2phdmEudXRpbC5BcnJheUxpc3R4gdIdmcdhnQMAAUkABHNpemV4cAAAAAN3BAAAAANxAH4A" +
        "CnQAAXhzcQB+AAAAAQFwc3EAfgAEP0AAAAAAAAx3CAAAABAAAAABdAABY3NyABFqYXZhLmxh" +
        "bmcuQm9vbGVhbs0gcoDVnPruAgABWgAFdmFsdWV4cAF4AHh0AAFzdAABdHQAAWRzcgAQamF2" +
        "YS5sYW5nLkRvdWJsZYCzwkopa/sEAgABRAAFdmFsdWV4cQB+AAlABAAAAAAAAHgA";

    // new JSONArray("[\"x\",{\"y\":[1,2]}]")
    private static final String JSON_ARRAY_1_5_7 =
        "rO0ABXNyACRvcmcuY29kZWhhdXMuamV0dGlzb24uanNvbi5KU09OQXJyYXlNz8wO4uwQwQIA" +
        "AloAGGVzY2FwZUZvcndhcmRTbGFzaEFsd2F5c0wAC215QXJyYXlMaXN0dAAVTGphdmEvdXRp" +
        "bC9BcnJheUxpc3Q7eHABc3IAE2phdmEudXRpbC5BcnJheUxpc3R4gdIdmcdhnQMAAUkABHNp" +
        "emV4cAAAAAJ3BAAAAAJ0AAF4c3IAJW9yZy5jb2RlaGF1cy5qZXR0aXNvbi5qc29uLkpTT05P" +
        "YmplY3SXs9F8GI3BpQIABVoAD2Ryb3BSb290RWxlbWVudFoAGGVzY2FwZUZvcndhcmRTbGFz" +
        "aEFsd2F5c1oAEXdyaXRlTnVsbEFzU3RyaW5nTAAPaWdub3JlZEVsZW1lbnRzdAAQTGphdmEv" +
        "dXRpbC9MaXN0O0wACW15SGFzaE1hcHQAGUxqYXZhL3V0aWwvTGlua2VkSGFzaE1hcDt4cAAB" +
        "AXBzcgAXamF2YS51dGlsLkxpbmtlZEhhc2hNYXA0wE5cEGzA+wIAAVoAC2FjY2Vzc09yZGVy" +
        "eHIAEWphdmEudXRpbC5IYXNoTWFwBQfawcMWYNEDAAJGAApsb2FkRmFjdG9ySQAJdGhyZXNo" +
        "b2xkeHA/QAAAAAAADHcIAAAAEAAAAAF0AAF5c3EAfgAAAXNxAH4AAwAAAAJ3BAAAAAJzcgAR" +
        "amF2YS5sYW5nLkludGVnZXIS4qCk94GHOAIAAUkABXZhbHVleHIAEGphdmEubGFuZy5OdW1i" +
        "ZXKGrJUdC5TgiwIAAHhwAAAAAXNxAH4AEAAAAAJ4eAB4";

    // new JSONException("boom", 2, 3)
    private static final String JSON_EXCEPTION_1_5_7 =
        "rO0ABXNyAChvcmcuY29kZWhhdXMuamV0dGlzb24uanNvbi5KU09ORXhjZXB0aW9uA8RdCuYR" +
        "cbECAAJJAAZjb2x1bW5JAARsaW5leHIAE2phdmEubGFuZy5FeGNlcHRpb27Q/R8+GjscxAIA" +
        "AHhyABNqYXZhLmxhbmcuVGhyb3dhYmxl1cY1Jzl3uMsDAARMAAVjYXVzZXQAFUxqYXZhL2xh" +
        "bmcvVGhyb3dhYmxlO0wADWRldGFpbE1lc3NhZ2V0ABJMamF2YS9sYW5nL1N0cmluZztbAApz" +
        "dGFja1RyYWNldAAeW0xqYXZhL2xhbmcvU3RhY2tUcmFjZUVsZW1lbnQ7TAAUc3VwcHJlc3Nl" +
        "ZEV4Y2VwdGlvbnN0ABBMamF2YS91dGlsL0xpc3Q7eHBxAH4AB3QABGJvb211cgAeW0xqYXZh" +
        "LmxhbmcuU3RhY2tUcmFjZUVsZW1lbnQ7AkYqPDz9IjkCAAB4cAAAAAFzcgAbamF2YS5sYW5n" +
        "LlN0YWNrVHJhY2VFbGVtZW50YQnFmiY23YUCAAhCAAZmb3JtYXRJAApsaW5lTnVtYmVyTAAP" +
        "Y2xhc3NMb2FkZXJOYW1lcQB+AARMAA5kZWNsYXJpbmdDbGFzc3EAfgAETAAIZmlsZU5hbWVx" +
        "AH4ABEwACm1ldGhvZE5hbWVxAH4ABEwACm1vZHVsZU5hbWVxAH4ABEwADW1vZHVsZVZlcnNp" +
        "b25xAH4ABHhwAQAAABF0AANhcHB0AANHZW50AAhHZW4uamF2YXQABG1haW5wcHNyAB9qYXZh" +
        "LnV0aWwuQ29sbGVjdGlvbnMkRW1wdHlMaXN0ergXtDynnt4CAAB4cHgAAAADAAAAAg==";

    public void testSerialVersionUIDs() {
        // the values computed for the 1.5.7 release: changing them breaks deserializing
        // objects serialized by other versions
        assertEquals(-7515433022233132635L, ObjectStreamClass.lookup(JSONObject.class).getSerialVersionUID());
        assertEquals(5606924425408286913L, ObjectStreamClass.lookup(JSONArray.class).getSerialVersionUID());
        assertEquals(271444178940031409L, ObjectStreamClass.lookup(JSONException.class).getSerialVersionUID());
    }

    public void testDeserializeJSONObjectFrom157() throws Exception {
        JSONObject obj = (JSONObject) deserialize(JSON_OBJECT_1_5_7);
        assertEquals("{\"a\":1,\"b\":[1,\"x\",{\"c\":true}],\"s\":\"t\",\"d\":2.5}", obj.toString());
        assertTrue(obj.getJSONArray("b").getJSONObject(2).getBoolean("c"));
    }

    public void testDeserializeJSONArrayFrom157() throws Exception {
        JSONArray array = (JSONArray) deserialize(JSON_ARRAY_1_5_7);
        assertEquals("[\"x\",{\"y\":[1,2]}]", array.toString());
        assertEquals(2, array.getJSONObject(1).getJSONArray("y").getInt(1));
    }

    public void testDeserializeJSONExceptionFrom157() throws Exception {
        JSONException ex = (JSONException) deserialize(JSON_EXCEPTION_1_5_7);
        assertEquals("boom", ex.getMessage());
        assertEquals(2, ex.getLine());
        assertEquals(3, ex.getColumn());
    }

    public void testRoundTrip() throws Exception {
        JSONObject obj = new JSONObject("{\"a\":1,\"b\":[1,\"x\",{\"c\":true}],\"s\":\"t\",\"d\":2.5}");
        JSONObject copy = (JSONObject) deserialize(serialize(obj));
        assertEquals(obj.toString(), copy.toString());
    }

    private static String serialize(Object object) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ObjectOutputStream out = new ObjectOutputStream(bytes);
        try {
            out.writeObject(object);
        } finally {
            out.close();
        }
        return Base64.getEncoder().encodeToString(bytes.toByteArray());
    }

    private static Object deserialize(String base64) throws Exception {
        ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(base64)));
        try {
            return in.readObject();
        } finally {
            in.close();
        }
    }
}
