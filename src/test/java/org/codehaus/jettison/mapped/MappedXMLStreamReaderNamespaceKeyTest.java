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
package org.codehaus.jettison.mapped;

import java.io.StringReader;
import java.util.Collections;

import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamReader;

import junit.framework.TestCase;

/**
 * A colon in an attribute key stands for a namespace prefix, as it does in the
 * XML the key is read as, so the reader has to report the declaration or the
 * namespace rather than a name holding the colon, which a consumer would write
 * out as a declaration or an attribute it was never given.
 */
public class MappedXMLStreamReaderNamespaceKeyTest extends TestCase {

    public void testXmlnsPrefixKeyIsANamespaceDeclaration() throws Exception {
        assertEquals("<root xmlns:p=\"urn:a\"></root>",
            read("{\"root\":{\"@xmlns:p\":\"urn:a\"}}"));
    }

    public void testPrefixedAttributeKeyIsInTheNamespace() throws Exception {
        assertEquals("<root xmlns:p=\"urn:a\" @{urn:a}x=\"1\"></root>",
            read("{\"root\":{\"@xmlns\":{\"p\":\"urn:a\"},\"@p:x\":\"1\"}}"));
        assertEquals("<root xmlns:p=\"urn:a\" @{urn:a}x=\"1\"></root>",
            read("{\"root\":{\"@xmlns:p\":\"urn:a\",\"@p:x\":\"1\"}}"));
    }

    /**
     * The declarations of an element are read before its attributes, so a
     * prefix resolves whichever order the keys are in.
     */
    public void testTheDeclarationsAreReadBeforeTheAttributes() throws Exception {
        assertEquals("<root xmlns:p=\"urn:a\" @{urn:a}x=\"1\"></root>",
            read("{\"root\":{\"@p:x\":\"1\",\"@xmlns\":{\"p\":\"urn:a\"}}}"));
        assertEquals("<root xmlns:p=\"urn:a\" @{urn:a}x=\"1\"></root>",
            read("{\"root\":{\"@p:x\":\"1\",\"@xmlns:p\":\"urn:a\"}}"));
    }

    public void testAPrefixDeclaredOnAnAncestorResolves() throws Exception {
        assertEquals("<root xmlns:p=\"urn:a\"><child @{urn:a}x=\"1\"></child></root>",
            read("{\"root\":{\"@xmlns\":{\"p\":\"urn:a\"},\"child\":{\"@p:x\":\"1\"}}}"));
    }

    /**
     * A prefix with no declaration in scope has no namespace to use, so the
     * name is reported as it was before.
     */
    public void testAnUndeclaredPrefixIsReadAsItWas() throws Exception {
        assertEquals("<root @a:b=\"1\"></root>", read("{\"root\":{\"@a:b\":\"1\"}}"));
    }

    /**
     * An "@xmlns" key whose value is a string is the default namespace URI,
     * which 1.0 reported as an attribute named xmlns, as it still does.
     */
    public void testAnXmlnsStringKeyIsStillAnAttribute() throws Exception {
        assertEquals("<root @xmlns=\"urn:a\"></root>", read("{\"root\":{\"@xmlns\":\"urn:a\"}}"));
    }

    /**
     * A key holding the namespace separator is read through the namespace map,
     * as it was before.
     */
    public void testASeparatedKeyIsReadThroughTheNamespaceMap() throws Exception {
        assertEquals("<root @{urn:a}x=\"1\"></root>",
            read("{\"root\":{\"@p.x\":\"1\"}}",
                new Configuration(Collections.singletonMap("urn:a", "p"))));
    }

    private static String read(String json) throws Exception {
        return read(json, new Configuration());
    }

    private static String read(String json, Configuration config) throws Exception {
        XMLStreamReader reader = new MappedXMLInputFactory(config)
            .createXMLStreamReader(new StringReader(json));
        StringBuilder sb = new StringBuilder();
        while (reader.hasNext()) {
            int event = reader.next();
            if (event == XMLStreamConstants.START_ELEMENT) {
                sb.append('<').append(reader.getLocalName());
                for (int i = 0; i < reader.getNamespaceCount(); i++) {
                    sb.append(" xmlns");
                    if (reader.getNamespacePrefix(i).length() > 0) {
                        sb.append(':').append(reader.getNamespacePrefix(i));
                    }
                    sb.append("=\"").append(reader.getNamespaceURI(i)).append('"');
                }
                for (int i = 0; i < reader.getAttributeCount(); i++) {
                    // marked with the attribute key, so that an attribute whose
                    // name holds a declaration isn't rendered as a declaration
                    sb.append(" @");
                    if (reader.getAttributeNamespace(i) != null
                        && reader.getAttributeNamespace(i).length() > 0) {
                        sb.append('{').append(reader.getAttributeNamespace(i)).append('}');
                    }
                    sb.append(reader.getAttributeLocalName(i))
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
