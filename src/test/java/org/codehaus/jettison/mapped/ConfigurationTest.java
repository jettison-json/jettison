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
import java.lang.reflect.InvocationTargetException;
import java.util.Map;

import javax.xml.stream.XMLStreamReader;
import javax.xml.stream.XMLStreamWriter;

import junit.framework.TestCase;

public class ConfigurationTest extends TestCase {

    private static final String CONVERTER_PROPERTY = "jettison.mapped.typeconverter.class";

    private String savedConverter;

    protected void setUp() {
        savedConverter = System.getProperty(CONVERTER_PROPERTY);
    }

    protected void tearDown() {
        if (savedConverter == null) {
            System.clearProperty(CONVERTER_PROPERTY);
        } else {
            System.setProperty(CONVERTER_PROPERTY, savedConverter);
        }
    }

    public void testDefaultConverter() {
        System.clearProperty(CONVERTER_PROPERTY);
        assertEquals(DefaultConverter.class, new Configuration().getTypeConverter().getClass());

        System.setProperty(CONVERTER_PROPERTY, "");
        assertEquals(DefaultConverter.class, new Configuration().getTypeConverter().getClass());
    }

    public void testConverterFromSystemProperty() {
        System.setProperty(CONVERTER_PROPERTY, SimpleConverter.class.getName());
        assertEquals(SimpleConverter.class, new Configuration().getTypeConverter().getClass());
    }

    public void testMissingConverterClass() {
        assertInvalidConverter("no.such.Converter", ClassNotFoundException.class);
    }

    public void testConverterClassOfAnotherType() {
        assertInvalidConverter(String.class.getName(), ClassCastException.class);
    }

    public void testConverterClassWithFailingConstructor() {
        assertInvalidConverter(FailingConverter.class.getName(), InvocationTargetException.class);
    }

    private static void assertInvalidConverter(String className, Class<?> cause) {
        System.setProperty(CONVERTER_PROPERTY, className);
        // Every attempt has to report the property, not only the first one
        for (int i = 0; i < 2; i++) {
            try {
                new Configuration();
                fail("Expected an IllegalStateException");
            } catch (IllegalStateException e) {
                assertTrue(e.getMessage(), e.getMessage().contains(CONVERTER_PROPERTY));
                assertTrue(e.getMessage(), e.getMessage().contains(className));
                assertEquals(cause, e.getCause().getClass());
            }
        }

        // A corrected property is used without restarting the JVM
        System.setProperty(CONVERTER_PROPERTY, SimpleConverter.class.getName());
        assertEquals(SimpleConverter.class, new Configuration().getTypeConverter().getClass());
    }

    public static class FailingConverter implements TypeConverter {
        public FailingConverter() {
            throw new UnsupportedOperationException();
        }

        public Object convertToJSONPrimitive(String text) {
            return text;
        }
    }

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
