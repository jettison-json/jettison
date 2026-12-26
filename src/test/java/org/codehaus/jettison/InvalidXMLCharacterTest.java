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
 * A JSON string can hold a character that the Char production of XML 1.0
 * leaves out, such as a C0 control character or a surrogate that isn't part
 * of a pair. The readers report names, values and text as they are, so such
 * a character has to fail with an XMLStreamException rather than reach the
 * XML a consumer writes, which no parser can read back. The characters XML
 * allows, including those above U+FFFF, are still read.
 */
public class InvalidXMLCharacterTest extends TestCase {

    public void testElementName() throws Exception {
        assertMappedFails("Invalid XML character U+FFFF in the name",
            "{\"root\":{\"a\\uffffb\":{}}}");
    }

    public void testRootElementName() throws Exception {
        assertMappedFails("Invalid XML character U+FFFF in the name",
            "{\"a\\uffffb\":{\"x\":\"1\"}}");
    }

    public void testElementNameWithAnUnpairedSurrogate() throws Exception {
        assertMappedFails("Invalid XML character U+D800 in the name",
            "{\"root\":{\"a\\ud800b\":{}}}");
    }

    public void testAttributeName() throws Exception {
        assertMappedFails("Invalid XML character U+FFFF in the name",
            "{\"root\":{\"@a\\uffffb\":\"v\"}}");
    }

    public void testAttributeValue() throws Exception {
        assertMappedFails("Invalid XML character U+0000 in the attribute value",
            "{\"root\":{\"@x\":\"a\\u0000b\"}}");
    }

    public void testNamespacePrefix() throws Exception {
        assertMappedFails("Invalid XML character U+FFFF in the namespace prefix",
            "{\"root\":{\"@xmlns\":{\"p\\uffffq\":\"urn:a\"},\"a\":\"b\"}}");
    }

    public void testNamespaceURI() throws Exception {
        assertMappedFails("Invalid XML character U+0000 in the namespace URI",
            "{\"root\":{\"@xmlns\":{\"p\":\"urn\\u0000a\"},\"a\":\"b\"}}");
    }

    public void testText() throws Exception {
        assertMappedFails("Invalid XML character U+0000 in the text",
            "{\"root\":\"a\\u0000b\"}");
        assertMappedFails("Invalid XML character U+000B in the text",
            "{\"root\":{\"a\":\"b\\u000bc\"}}");
        assertMappedFails("Invalid XML character U+FFFE in the text",
            "{\"root\":{\"a\":{\"$\":\"b\\ufffec\"}}}");
    }

    public void testTextWithAnUnpairedSurrogate() throws Exception {
        assertMappedFails("Invalid XML character U+DC00 in the text",
            "{\"root\":{\"a\":\"b\\udc00c\"}}");
    }

    /**
     * The reader returns the text of an element from getElementText() without
     * reporting a CHARACTERS event first, unless standardGetElementText is
     * configured, so the characters are checked there as well.
     */
    public void testTextFromGetElementText() throws Exception {
        XMLStreamReader reader = new MappedXMLInputFactory(new Configuration())
            .createXMLStreamReader(new StringReader("{\"root\":{\"a\":\"b\\u0000c\"}}"));
        assertEquals(XMLStreamConstants.START_ELEMENT, reader.next());
        assertEquals(XMLStreamConstants.START_ELEMENT, reader.next());
        try {
            reader.getElementText();
            fail("Failure expected on the text");
        } catch (XMLStreamException ex) {
            assertEquals("Invalid XML character U+0000 in the text", ex.getMessage());
        }
    }

    public void testBadgerFishElementName() throws Exception {
        assertBadgerFishFails("Invalid XML character U+FFFF in the name",
            "{\"root\":{\"a\\uffffb\":{\"$\":\"c\"}}}");
    }

    public void testBadgerFishAttributeValue() throws Exception {
        assertBadgerFishFails("Invalid XML character U+0000 in the attribute value",
            "{\"root\":{\"@x\":\"a\\u0000b\",\"$\":\"c\"}}");
    }

    public void testBadgerFishNamespaceURI() throws Exception {
        assertBadgerFishFails("Invalid XML character U+0000 in the namespace URI",
            "{\"root\":{\"@xmlns\":{\"p\":\"urn\\u0000a\"},\"$\":\"c\"}}");
    }

    public void testBadgerFishText() throws Exception {
        assertBadgerFishFails("Invalid XML character U+001F in the text",
            "{\"root\":{\"$\":\"a\\u001fb\"}}");
    }

    /**
     * Tab, newline and carriage return, and the characters above U+FFFF that
     * a surrogate pair stands for, are read as they were.
     */
    public void testCharactersXMLAllowsStillRead() throws Exception {
        assertEquals("<root a=\"x\ty\nz\r\">b\tcé😀</root>",
            readMapped("{\"root\":{\"@a\":\"x\\ty\\nz\\r\",\"$\":\"b\\tc\\u00e9\\ud83d\\ude00\"}}"));
        assertEquals("<root>a😀b</root>",
            readBadgerFish("{\"root\":{\"$\":\"a\\ud83d\\ude00b\"}}"));
    }

    private static void assertMappedFails(String message, String json) throws Exception {
        try {
            readMapped(json);
            fail("Failure expected on the characters of " + json);
        } catch (XMLStreamException ex) {
            assertEquals(message, ex.getMessage());
        }
    }

    private static void assertBadgerFishFails(String message, String json) throws Exception {
        try {
            readBadgerFish(json);
            fail("Failure expected on the characters of " + json);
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
                for (int i = 0; i < reader.getNamespaceCount(); i++) {
                    sb.append(" xmlns:").append(reader.getNamespacePrefix(i))
                        .append("=\"").append(reader.getNamespaceURI(i)).append('"');
                }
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
