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
import java.io.StringWriter;
import java.util.Collections;

import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import javax.xml.stream.XMLStreamWriter;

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
     * The node holding an array is the parent of the nodes of its items, so it
     * has to be nested in the node of the enclosing element for a prefix
     * declared there to resolve: an attribute of a repeated element had no
     * namespace while the same element on its own had one.
     */
    public void testAPrefixDeclaredOnAnAncestorResolvesInAnArray() throws Exception {
        assertEquals("<root xmlns:p=\"urn:a\"><child @{urn:a}x=\"1\"></child>"
            + "<child @{urn:a}x=\"2\"></child></root>",
            read("{\"root\":{\"@xmlns\":{\"p\":\"urn:a\"},"
                + "\"child\":[{\"@p:x\":\"1\"},{\"@p:x\":\"2\"}]}}"));
    }

    /**
     * The same for an array read with primitiveArrayKeys, whose items hang off
     * a node of their own.
     */
    public void testAPrefixDeclaredOnAnAncestorResolvesInAPrimitiveArray() throws Exception {
        Configuration config = new Configuration();
        config.setPrimitiveArrayKeys(Collections.singleton("child"));
        assertEquals("<root xmlns:p=\"urn:a\"><child><a @{urn:a}x=\"1\"></a>"
            + "<a @{urn:a}x=\"2\"></a></child></root>",
            read("{\"root\":{\"@xmlns\":{\"p\":\"urn:a\"},"
                + "\"child\":[{\"a\":{\"@p:x\":\"1\"}},{\"a\":{\"@p:x\":\"2\"}}]}}", config));
    }

    /**
     * A key holding the namespace separator as well as a colon resolves against
     * the prefix too: the separator is part of the name on either side of the
     * colon, as a dot is legal in an XML name.
     */
    public void testADottedNameResolvesAgainstThePrefix() throws Exception {
        assertEquals("<root xmlns:p=\"urn:a\" @{urn:a}x.y=\"1\"></root>",
            read("{\"root\":{\"@xmlns:p\":\"urn:a\",\"@p:x.y\":\"1\"}}"));
        assertEquals("<root xmlns:p.q=\"urn:a\" @{urn:a}x=\"1\"></root>",
            read("{\"root\":{\"@xmlns:p.q\":\"urn:a\",\"@p.q:x\":\"1\"}}"));
    }

    /**
     * A colon configured as the namespace separator doesn't stop a prefix
     * declared in the JSON from resolving; a prefix that isn't declared still
     * goes through the namespace map.
     */
    public void testAColonSeparatorResolvesAgainstThePrefix() throws Exception {
        Configuration declared = new Configuration();
        declared.setJsonNamespaceSeparator(":");
        assertEquals("<root xmlns:p=\"urn:a\" @{urn:a}x=\"1\"></root>",
            read("{\"root\":{\"@xmlns:p\":\"urn:a\",\"@p:x\":\"1\"}}", declared));

        Configuration mapped = new Configuration(Collections.singletonMap("urn:b", "q"));
        mapped.setJsonNamespaceSeparator(":");
        assertEquals("<root @{urn:b}x=\"1\"></root>",
            read("{\"root\":{\"@q:x\":\"1\"}}", mapped));
    }

    /**
     * ignoreNamespaces drops the namespace map, not the declarations an element
     * carries, which the reader has always reported for an "@xmlns" key. The
     * prefix of an attribute key resolves against them, so the events and the
     * document a consumer writes from them still agree.
     */
    public void testIgnoringNamespacesStillResolvesThePrefix() throws Exception {
        Configuration config = new Configuration();
        config.setIgnoreNamespaces(true);
        assertEquals("<root xmlns:p=\"urn:a\" @{urn:a}x=\"1\"></root>",
            read("{\"root\":{\"@xmlns:p\":\"urn:a\",\"@p:x\":\"1\"}}", config));
        assertEquals("<root xmlns:p=\"urn:a\" @{urn:a}x=\"1\"></root>",
            read("{\"root\":{\"@xmlns\":{\"p\":\"urn:a\"},\"@p:x\":\"1\"}}", config));
    }

    /**
     * Two keys naming one attribute, such as the keys of two prefixes bound to
     * the same namespace, are rejected: no document carries both, and keeping
     * the last of them would drop the other without saying so.
     */
    public void testTwoKeysNamingOneAttributeAreRejected() throws Exception {
        try {
            read("{\"root\":{\"@xmlns\":{\"p\":\"urn:a\",\"q\":\"urn:a\"},"
                + "\"@p:x\":\"1\",\"@q:x\":\"2\"}}");
            fail("Expected an XMLStreamException");
        } catch (XMLStreamException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains("{urn:a}x"));
        }
        // two prefixes bound to different namespaces name two attributes
        assertEquals("<root xmlns:p=\"urn:a\" xmlns:q=\"urn:b\" @{urn:a}x=\"1\" @{urn:b}x=\"2\"></root>",
            read("{\"root\":{\"@xmlns\":{\"p\":\"urn:a\",\"q\":\"urn:b\"},"
                + "\"@p:x\":\"1\",\"@q:x\":\"2\"}}"));
    }

    /**
     * A key holding two colons names nothing XML can write, as a key holding an
     * unbound prefix doesn't, so it is read as it was.
     */
    public void testAKeyWithTwoColonsIsReadAsItWas() throws Exception {
        assertEquals("<root xmlns:p=\"urn:a\" @p:a:b=\"1\"></root>",
            read("{\"root\":{\"@xmlns:p\":\"urn:a\",\"@p:a:b\":\"1\"}}"));
        assertEquals("<root @xmlns:a:b=\"urn:a\"></root>",
            read("{\"root\":{\"@xmlns:a:b\":\"urn:a\"}}"));
    }

    /**
     * A prefix no document may declare is read as it was: "xmlns", and "xml"
     * bound to anything but the XML namespace.
     */
    public void testAPrefixNoDocumentMayDeclareIsNotDeclared() throws Exception {
        assertEquals("<root @xmlns:xmlns=\"urn:a\"></root>",
            read("{\"root\":{\"@xmlns:xmlns\":\"urn:a\"}}"));
        assertEquals("<root @xmlns:xml=\"urn:a\"></root>",
            read("{\"root\":{\"@xmlns:xml\":\"urn:a\"}}"));
        assertEquals("<root xmlns:xml=\"http://www.w3.org/XML/1998/namespace\"></root>",
            read("{\"root\":{\"@xmlns:xml\":\"http://www.w3.org/XML/1998/namespace\"}}"));
    }

    /**
     * The "xml" prefix is bound to the XML namespace wherever it isn't
     * declared, as a document always binds it.
     */
    public void testTheXmlPrefixIsAlwaysBound() throws Exception {
        assertEquals("<root @{http://www.w3.org/XML/1998/namespace}lang=\"en\"></root>",
            read("{\"root\":{\"@xml:lang\":\"en\"}}"));
    }

    /**
     * If both an "@xmlns" object and an "@xmlns:p" key bind the prefix p, the
     * last of the two keys read wins, as two keys binding it in one "@xmlns"
     * object do.
     */
    public void testTheLastKeyBindingAPrefixWins() throws Exception {
        assertEquals("<root xmlns:p=\"urn:b\" @{urn:b}x=\"1\"></root>",
            read("{\"root\":{\"@xmlns\":{\"p\":\"urn:a\"},\"@xmlns:p\":\"urn:b\",\"@p:x\":\"1\"}}"));
        assertEquals("<root xmlns:p=\"urn:a\" @{urn:a}x=\"1\"></root>",
            read("{\"root\":{\"@xmlns:p\":\"urn:b\",\"@xmlns\":{\"p\":\"urn:a\"},\"@p:x\":\"1\"}}"));
    }

    /**
     * The Mapped writer ignores writeNamespace, so copying the reader's events
     * into it drops the declaration and writes the attribute under the key the
     * namespace map gives it, rather than under the literal name of the key it
     * was read from. The namespace of the attribute is what survives the copy,
     * where before the copy kept the name and lost the namespace.
     */
    public void testCopyingToTheMappedWriterKeepsTheNamespace() throws Exception {
        assertEquals("{\"root\":{\"@p.x\":1}}",
            copyToJson("{\"root\":{\"@xmlns:p\":\"urn:a\",\"@p:x\":\"1\"}}"));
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

    /**
     * Copy the events of the Mapped reader into the Mapped writer, as a
     * consumer that reads JSON and writes it out again does.
     */
    private static String copyToJson(String json) throws Exception {
        Configuration config = new Configuration();
        XMLStreamReader reader = new MappedXMLInputFactory(config)
            .createXMLStreamReader(new StringReader(json));
        StringWriter out = new StringWriter();
        XMLStreamWriter writer = new MappedXMLOutputFactory(config).createXMLStreamWriter(out);
        writer.writeStartDocument();
        while (reader.hasNext()) {
            int event = reader.next();
            if (event == XMLStreamConstants.START_ELEMENT) {
                writer.writeStartElement(reader.getPrefix(), reader.getLocalName(),
                    reader.getNamespaceURI());
                for (int i = 0; i < reader.getNamespaceCount(); i++) {
                    writer.writeNamespace(reader.getNamespacePrefix(i), reader.getNamespaceURI(i));
                }
                for (int i = 0; i < reader.getAttributeCount(); i++) {
                    writer.writeAttribute(reader.getAttributePrefix(i),
                        reader.getAttributeNamespace(i), reader.getAttributeLocalName(i),
                        reader.getAttributeValue(i));
                }
            } else if (event == XMLStreamConstants.CHARACTERS) {
                writer.writeCharacters(reader.getText());
            } else if (event == XMLStreamConstants.END_ELEMENT) {
                writer.writeEndElement();
            }
        }
        writer.writeEndDocument();
        writer.close();
        return out.toString();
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
