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

import java.io.StringReader;

import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

import junit.framework.TestCase;

import org.codehaus.jettison.badgerfish.BadgerFishXMLInputFactory;
import org.codehaus.jettison.mapped.Configuration;
import org.codehaus.jettison.mapped.MappedXMLInputFactory;

/**
 * A key is reported as an element name, an attribute name or a namespace
 * prefix as it is, and a writer puts it into its output as it is, so a key
 * holding the markup of a tag has to fail with an XMLStreamException rather
 * than add an attribute or an element to the XML. A key that isn't a valid
 * XML name but can't become markup is still read as a name.
 */
public class InvalidXMLNameTest extends TestCase {

    public void testElementNameWithAnAttribute() throws Exception {
        assertMappedFails("Invalid XML name 'a x=\"1\"'", "{\"root\":{\"a x=\\\"1\\\"\":{}}}");
    }

    public void testElementNameWithAnElement() throws Exception {
        assertMappedFails("Invalid XML name 'a><b'", "{\"root\":{\"a><b\":{}}}");
    }

    public void testRootElementNameWithAnAttribute() throws Exception {
        assertMappedFails("Invalid XML name 'a x=\"1\"'", "{\"a x=\\\"1\\\"\":{}}");
    }

    public void testElementNameOfArrayItems() throws Exception {
        assertMappedFails("Invalid XML name 'a x=\"1\"'", "{\"root\":{\"a x=\\\"1\\\"\":[\"b\",\"c\"]}}");
    }

    public void testElementNameWithAComment() throws Exception {
        assertMappedFails("Invalid XML name '!--'", "{\"root\":{\"!--\":\"c\"}}");
    }

    public void testEmptyElementName() throws Exception {
        assertMappedFails("Invalid XML name ''", "{\"root\":{\"\":{}}}");
    }

    public void testAttributeNameWithAnAttribute() throws Exception {
        assertMappedFails("Invalid XML name 'x=\"1\" y'", "{\"root\":{\"@x=\\\"1\\\" y\":\"c\"}}");
    }

    public void testNamespacePrefixWithAnAttribute() throws Exception {
        assertMappedFails("Invalid XML namespace prefix 'p=\"urn:a\" q'",
            "{\"root\":{\"@xmlns\":{\"p=\\\"urn:a\\\" q\":\"urn:b\"},\"a\":\"b\"}}");
    }

    public void testBadgerFishElementName() throws Exception {
        assertBadgerFishFails("Invalid XML name 'a><b'", "{\"a><b\":{\"$\":\"c\"}}");
    }

    public void testBadgerFishAttributeName() throws Exception {
        assertBadgerFishFails("Invalid XML name 'x=\"1\" y'", "{\"root\":{\"@x=\\\"1\\\" y\":\"c\"}}");
    }

    public void testBadgerFishNamespacePrefix() throws Exception {
        assertBadgerFishFails("Invalid XML namespace prefix 'p=\"urn:a\" q'",
            "{\"root\":{\"@xmlns\":{\"p=\\\"urn:a\\\" q\":\"urn:b\"},\"a\":{\"$\":\"b\"}}}");
    }

    public void testNamesStillRead() throws Exception {
        assertEquals("<root id=\"1\"><a>b</a><a.b>c</a.b><_d-1>e</_d-1></root>",
            readMapped("{\"root\":{\"@id\":\"1\",\"a\":\"b\",\"a.b\":\"c\",\"_d-1\":\"e\"}}"));
        assertEquals("<root id=\"1\"><a>b</a></root>",
            readBadgerFish("{\"root\":{\"@id\":\"1\",\"a\":{\"$\":\"b\"}}}"));
    }

    /**
     * A key that isn't a valid XML name, but holds no character that can end a
     * name or start markup, names an element or an attribute as it did before.
     */
    public void testNamesThatArentXMLNamesStillRead() throws Exception {
        assertEquals("<root 1x=\"1\"><123>b</123><a:b>c</a:b></root>",
            readMapped("{\"root\":{\"@1x\":\"1\",\"123\":\"b\",\"a:b\":\"c\"}}"));
        assertEquals("<root 1x=\"1\"><123>b</123></root>",
            readBadgerFish("{\"root\":{\"@1x\":\"1\",\"123\":{\"$\":\"b\"}}}"));
    }

    private static void assertMappedFails(String message, String json) throws Exception {
        try {
            readMapped(json);
            fail("Failure expected on the name of " + json);
        } catch (XMLStreamException ex) {
            assertEquals(message, ex.getMessage());
        }
    }

    private static void assertBadgerFishFails(String message, String json) throws Exception {
        try {
            readBadgerFish(json);
            fail("Failure expected on the name of " + json);
        } catch (XMLStreamException ex) {
            assertEquals(message, ex.getMessage());
        }
    }

    private static String readMapped(String json) throws Exception {
        return readEvents(new MappedXMLInputFactory(new Configuration())
            .createXMLStreamReader(new StringReader(json)));
    }

    private static String readBadgerFish(String json) throws Exception {
        return readEvents(new BadgerFishXMLInputFactory()
            .createXMLStreamReader(new StringReader(json)));
    }

    private static String readEvents(XMLStreamReader reader) throws Exception {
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
