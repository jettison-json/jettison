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
package org.codehaus.jettison;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

import junit.framework.TestCase;

import org.codehaus.jettison.badgerfish.BadgerFishXMLStreamReader;
import org.codehaus.jettison.json.JSONArray;
import org.codehaus.jettison.json.JSONException;
import org.codehaus.jettison.json.JSONObject;
import org.codehaus.jettison.mapped.MappedXMLStreamReader;

/**
 * A Collection or a Map that is put in a JSONObject as an Object is read as
 * the text of its toString(). If it is nested too deeply or holds a cycle the
 * readers have to fail with an exception, not with a StackOverflowError.
 */
public class ContainerValueReaderTest extends TestCase {

    public void testMappedRootText() throws Exception {
        for (Object value : badValues()) {
            assertMappedFails(new JSONObject().put("root", value));
        }
    }

    public void testMappedElementText() throws Exception {
        for (Object value : badValues()) {
            assertMappedFails(root("a", value));
            assertMappedFails(root("a", new JSONObject().put("$", value)));
        }
    }

    public void testMappedArrayItem() throws Exception {
        for (Object value : badValues()) {
            assertMappedFails(root("a", new JSONArray().put("x").put(value)));
        }
    }

    public void testMappedTextParts() throws Exception {
        for (Object value : badValues()) {
            assertMappedFails(root("$", new JSONArray().put("x").put(value)));
        }
    }

    public void testMappedAttribute() throws Exception {
        for (Object value : badValues()) {
            assertMappedFails(root("@a", value));
            assertMappedFails(root("a", new JSONObject().put("@b", value)));
        }
    }

    public void testMappedNamespace() throws Exception {
        for (Object value : badValues()) {
            assertMappedFails(root("@xmlns", new JSONObject().put("p", value)));
        }
    }

    public void testBadgerFishText() throws Exception {
        for (Object value : badValues()) {
            assertBadgerFishFails(root("$", value));
            assertBadgerFishFails(root("$", new JSONArray().put("x").put(value)));
            assertBadgerFishFails(root("a", new JSONArray().put(new JSONObject())
                .put(new JSONObject().put("$", value))));
        }
    }

    public void testBadgerFishAttribute() throws Exception {
        for (Object value : badValues()) {
            assertBadgerFishFails(root("@a", value));
            assertBadgerFishFails(root("a", new JSONObject().put("@b", value)));
        }
    }

    public void testBadgerFishNamespace() throws Exception {
        for (Object value : badValues()) {
            assertBadgerFishFails(root("@xmlns", new JSONObject().put("p", value)));
        }
    }

    public void testMappedOtherValuesAreReadAsBefore() throws Exception {
        Object map = Collections.singletonMap("k", Arrays.asList(1, 2));
        assertEquals("<root>{k=[1, 2]}</root>",
            read(new MappedXMLStreamReader(new JSONObject().put("root", map))));
        assertEquals("<root b=\"{k=[1, 2]}\" c=\"3\" d=\"true\"><a>{k=[1, 2]}</a></root>",
            read(new MappedXMLStreamReader(new JSONObject().put("root", new JSONObject()
                .put("@b", map).put("@c", 3).put("@d", true).put("a", map)))));
        // the items of an array, each with its own value
        assertEquals("<root><a>1</a><a>{k=[1, 2]}</a><a></a><a>true</a><a>x</a><a>2.5</a></root>",
            read(new MappedXMLStreamReader(root("a", new JSONArray().put(1).put(map)
                .put(JSONObject.NULL).put(true).put("x").put(2.5)))));
        assertEquals("<root>1{k=[1, 2]}x</root>",
            read(new MappedXMLStreamReader(root("$", new JSONArray().put(1).put(map).put("x")))));
    }

    public void testBadgerFishOtherValuesAreReadAsBefore() throws Exception {
        Object map = Collections.singletonMap("k", Arrays.asList(1, 2));
        assertEquals("<root b=\"{k=[1, 2]}\" c=\"3\">{k=[1, 2]}</root>",
            read(new BadgerFishXMLStreamReader(new JSONObject().put("root", new JSONObject()
                .put("@b", map).put("@c", 3).put("$", map)))));
        assertEquals("<root>1{k=[1, 2]}truex</root>",
            read(new BadgerFishXMLStreamReader(root("$",
                new JSONArray().put(1).put(map).put(true).put("x")))));
    }

    private static JSONObject root(String key, Object value) throws Exception {
        return new JSONObject().put("root", new JSONObject().put(key, value));
    }

    private static List<Object> badValues() {
        Map<Object, Object> cycle = new HashMap<Object, Object>();
        List<Object> list = new ArrayList<Object>();
        cycle.put("a", list);
        list.add(cycle);

        Object deep = "x";
        for (int i = 0; i < 100000; i++) {
            deep = new ArrayList<Object>(Collections.singletonList(deep));
        }
        return Arrays.asList(cycle, list, deep);
    }

    private static void assertMappedFails(JSONObject object) throws Exception {
        try {
            read(new MappedXMLStreamReader(object));
            fail("Failure expected on the nesting depth");
        } catch (JSONException ex) {
            assertDepthMessage(ex);
        } catch (XMLStreamException ex) {
            assertDepthMessage(ex);
        }
    }

    private static void assertBadgerFishFails(JSONObject object) throws Exception {
        try {
            read(new BadgerFishXMLStreamReader(object));
            fail("Failure expected on the nesting depth");
        } catch (JSONException ex) {
            assertDepthMessage(ex);
        } catch (XMLStreamException ex) {
            assertDepthMessage(ex);
        }
    }

    private static void assertDepthMessage(Exception ex) {
        assertTrue(ex.getMessage(), ex.getMessage().contains("recursion depth limit"));
    }

    private static String read(XMLStreamReader reader) throws XMLStreamException {
        StringBuilder sb = new StringBuilder();
        while (reader.hasNext()) {
            int event = reader.next();
            if (event == XMLStreamConstants.START_ELEMENT) {
                sb.append('<').append(reader.getLocalName());
                for (int i = 0; i < reader.getAttributeCount(); i++) {
                    sb.append(' ').append(reader.getAttributeLocalName(i))
                        .append("=\"").append(reader.getAttributeValue(i)).append('"');
                }
                sb.append('>');
            } else if (event == XMLStreamConstants.CHARACTERS) {
                sb.append(reader.getText());
            } else if (event == XMLStreamConstants.END_ELEMENT) {
                sb.append("</").append(reader.getLocalName()).append('>');
            }
        }
        return sb.toString();
    }
}
