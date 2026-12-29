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
import java.util.Map;

import javax.xml.stream.XMLStreamReader;
import javax.xml.stream.XMLStreamWriter;

import junit.framework.TestCase;

public class ConfigurationTest extends TestCase {

    public void testNullNamespacesInConstructor() {
        assertNoNamespaces(new Configuration((Map) null));
    }

    public void testNullNamespacesInConstructorWithLists() {
        assertNoNamespaces(new Configuration(null, null, null));
    }

    public void testNullNamespacesInSetter() {
        Configuration c = new Configuration();
        c.setXmlToJsonNamespaces(null);
        assertNoNamespaces(c);
    }

    public void testNullNamespacesInInputFactory() throws Exception {
        XMLStreamReader reader = new MappedXMLInputFactory((Map) null)
            .createXMLStreamReader(new StringReader("{\"root\":\"text\"}"));
        reader.next();
        assertEquals("root", reader.getLocalName());
    }

    public void testNullNamespacesInOutputFactory() throws Exception {
        StringWriter out = new StringWriter();
        XMLStreamWriter writer = new MappedXMLOutputFactory((Map) null).createXMLStreamWriter(out);
        writer.writeStartDocument();
        writer.writeStartElement("root");
        writer.writeCharacters("text");
        writer.writeEndElement();
        writer.writeEndDocument();
        writer.close();
        assertEquals("{\"root\":\"text\"}", out.toString());
    }

    private static void assertNoNamespaces(Configuration c) {
        assertTrue(c.getXmlToJsonNamespaces().isEmpty());
        new MappedNamespaceConvention(c);
    }
}
