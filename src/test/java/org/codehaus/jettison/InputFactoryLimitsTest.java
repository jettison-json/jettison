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

import java.io.ByteArrayInputStream;
import java.io.StringReader;

import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import javax.xml.transform.stream.StreamSource;

import org.codehaus.jettison.badgerfish.BadgerFishXMLInputFactory;
import org.codehaus.jettison.json.JSONObject;
import org.codehaus.jettison.json.JSONTokener;
import org.codehaus.jettison.mapped.Configuration;
import org.codehaus.jettison.mapped.MappedXMLInputFactory;

import junit.framework.TestCase;

/**
 * The parser limits that are set on an input factory.
 */
public class InputFactoryLimitsTest extends TestCase {

    private static final String DEEP = "{\"root\":{\"a\":{\"b\":{\"c\":1}}}}";
    private static final String LONG_ARRAY = "{\"root\":{\"a\":[1,2,3]}}";
    private static final String REPEATED_KEY = "{\"root\":{\"a\":1,\"a\":2,\"a\":3}}";
    private static final String MANY_KEYS = "{\"root\":{\"a\":1,\"b\":2,\"c\":3}}";

    public void testRecursionDepthLimit() throws Exception {
        for (AbstractXMLInputFactory factory : factories()) {
            assertAccepted(factory, DEEP);
            factory.setRecursionDepthLimit(3);
            assertAccepted(factory, DEEP);
            factory.setRecursionDepthLimit(2);
            assertRejected(factory, DEEP);
        }
        assertEquals(500, JSONObject.getGlobalRecursionDepthLimit());
    }

    public void testArrayLengthLimit() throws Exception {
        for (AbstractXMLInputFactory factory : factories()) {
            factory.setArrayLengthLimit(3);
            assertAccepted(factory, LONG_ARRAY);
            assertAccepted(factory, REPEATED_KEY);
            factory.setArrayLengthLimit(2);
            assertRejected(factory, LONG_ARRAY);
            assertRejected(factory, REPEATED_KEY);
        }
    }

    public void testObjectKeyLimit() throws Exception {
        for (AbstractXMLInputFactory factory : factories()) {
            factory.setObjectKeyLimit(2);
            assertRejected(factory, MANY_KEYS);
            factory.setObjectKeyLimit(0);
            assertAccepted(factory, MANY_KEYS);
        }
    }

    public void testNumberLengthLimit() throws Exception {
        MappedXMLInputFactory factory = new MappedXMLInputFactory(new Configuration()) {
            @Override
            protected JSONTokener createNewJSONTokener(String doc) {
                return new JSONTokener(doc) {
                    {
                        useBigDecimal = true;
                    }
                };
            }
        };
        assertAccepted(factory, "{\"root\":1.2345}");
        factory.setNumberLengthLimit(5);
        assertAccepted(factory, "{\"root\":1.234}");
        assertRejected(factory, "{\"root\":1.2345}");
    }

    public void testReadDocumentDeeperThanTheGlobalLimit() throws Exception {
        int depth = JSONObject.getGlobalRecursionDepthLimit() + 50;
        StringBuilder json = new StringBuilder();
        for (int i = 0; i < depth; i++) {
            json.append("{\"a\":");
        }
        json.append("{\"$\":\"text\"}");
        for (int i = 0; i < depth; i++) {
            json.append('}');
        }
        for (AbstractXMLInputFactory factory : factories()) {
            assertRejected(factory, json.toString());
            factory.setRecursionDepthLimit(depth);
            XMLStreamReader reader = factory.createXMLStreamReader(new StringReader(json.toString()));
            int elements = 0;
            while (reader.hasNext()) {
                if (reader.next() == XMLStreamReader.START_ELEMENT) {
                    elements++;
                }
            }
            assertEquals(depth, elements);
        }
    }

    public void testFactoryLimitsTakePrecedenceOverACustomTokener() throws Exception {
        MappedXMLInputFactory factory = new MappedXMLInputFactory(new Configuration()) {
            @Override
            protected JSONTokener createNewJSONTokener(String doc) {
                return new JSONTokener(doc, 2);
            }
        };
        // the limits that aren't set are those of the tokener
        factory.setRecursionDepthLimit(10);
        assertRejected(factory, MANY_KEYS);
        factory.setObjectKeyLimit(10);
        assertAccepted(factory, MANY_KEYS);
    }

    public void testNegativeLimitsAreRejected() {
        MappedXMLInputFactory factory = new MappedXMLInputFactory(new Configuration());
        assertNegativeRejected(() -> factory.setRecursionDepthLimit(-1));
        assertNegativeRejected(() -> factory.setArrayLengthLimit(-1));
        assertNegativeRejected(() -> factory.setObjectKeyLimit(-1));
        assertNegativeRejected(() -> factory.setNumberLengthLimit(-1));
    }

    private static AbstractXMLInputFactory[] factories() {
        return new AbstractXMLInputFactory[] {
            new MappedXMLInputFactory(new Configuration()), new BadgerFishXMLInputFactory()
        };
    }

    private static void assertNegativeRejected(Runnable setter) {
        try {
            setter.run();
        } catch (IllegalArgumentException ex) {
            return;
        }
        fail("A negative limit should be rejected");
    }

    private interface Creation {
        XMLStreamReader create() throws XMLStreamException;
    }

    // every way to read a document, as each has to apply the limits
    private static Creation[] creations(AbstractXMLInputFactory factory, String json) throws Exception {
        byte[] bytes = json.getBytes("UTF-8");
        return new Creation[] {
            () -> factory.createXMLStreamReader(new ByteArrayInputStream(bytes)),
            () -> factory.createXMLStreamReader(new ByteArrayInputStream(bytes), "UTF-8"),
            () -> factory.createXMLStreamReader("urn:test", new ByteArrayInputStream(bytes)),
            () -> factory.createXMLStreamReader(new StringReader(json)),
            () -> factory.createXMLStreamReader("urn:test", new StringReader(json)),
            () -> factory.createXMLStreamReader(new StreamSource(new ByteArrayInputStream(bytes))),
            () -> factory.createXMLStreamReader(new StreamSource(new StringReader(json)))
        };
    }

    private static void assertAccepted(AbstractXMLInputFactory factory, String json) throws Exception {
        for (Creation creation : creations(factory, json)) {
            assertNotNull(creation.create());
        }
    }

    private static void assertRejected(AbstractXMLInputFactory factory, String json) throws Exception {
        for (Creation creation : creations(factory, json)) {
            XMLStreamReader reader;
            try {
                reader = creation.create();
            } catch (XMLStreamException ex) {
                assertTrue(ex.getMessage(), ex.getMessage().contains("limit")
                    || ex.getMessage().contains("Threshold"));
                continue;
            }
            fail("A limit should apply, but the document was read: " + reader);
        }
    }
}
