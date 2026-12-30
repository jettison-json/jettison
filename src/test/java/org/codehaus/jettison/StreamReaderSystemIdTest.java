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
import java.nio.charset.StandardCharsets;
import java.util.Collections;

import javax.xml.stream.Location;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import javax.xml.transform.stream.StreamSource;

import junit.framework.TestCase;

import org.codehaus.jettison.badgerfish.BadgerFishXMLInputFactory;
import org.codehaus.jettison.json.JSONException;
import org.codehaus.jettison.json.JSONObject;
import org.codehaus.jettison.mapped.MappedXMLInputFactory;

public class StreamReaderSystemIdTest extends TestCase {
    private static final String JSON = "{\"root\":{}}";
    private static final String INVALID = "{\"junk";
    private static final String ID = "urn:test:orders";

    private final XMLInputFactory mapped = new MappedXMLInputFactory(Collections.emptyMap());
    private final XMLInputFactory badgerFish = new BadgerFishXMLInputFactory();

    public void testMappedLocations() throws Exception {
        checkLocations(mapped);
    }

    public void testBadgerFishLocations() throws Exception {
        checkLocations(badgerFish);
    }

    private void checkLocations(XMLInputFactory factory) throws Exception {
        // Creating a second reader must not change the first reader's system ID.
        XMLStreamReader first = factory.createXMLStreamReader(ID, stream(JSON));
        XMLStreamReader second = factory.createXMLStreamReader("urn:test:other", new StringReader(JSON));
        checkReader(first, ID);
        checkReader(second, "urn:test:other");
        checkReader(factory.createXMLStreamReader(new StreamSource(stream(JSON), ID)), ID);
        checkReader(factory.createXMLStreamReader(new StreamSource(new StringReader(JSON), ID)), ID);
    }

    private void checkReader(XMLStreamReader reader, String expected) throws XMLStreamException {
        try {
            assertEquals(expected, reader.getLocation().getSystemId());
            assertEquals(XMLStreamReader.START_ELEMENT, reader.next());
            assertEquals(expected, reader.getLocation().getSystemId());
        } finally {
            reader.close();
        }
    }

    public void testMappedParseErrors() throws Exception {
        checkParseErrors(mapped);
    }

    public void testBadgerFishParseErrors() throws Exception {
        checkParseErrors(badgerFish);
    }

    private void checkParseErrors(XMLInputFactory factory) throws Exception {
        checkParseError(() -> factory.createXMLStreamReader(ID, stream(INVALID)));
        checkParseError(() -> factory.createXMLStreamReader(ID, new StringReader(INVALID)));
        checkParseError(() -> factory.createXMLStreamReader(new StreamSource(stream(INVALID), ID)));
        checkParseError(() -> factory.createXMLStreamReader(new StreamSource(new StringReader(INVALID), ID)));
    }

    private interface ReaderCreation {
        void create() throws XMLStreamException;
    }

    private void checkParseError(ReaderCreation creation) throws Exception {
        try {
            creation.create();
            fail("Expected a parse error during reader creation");
        } catch (XMLStreamException ex) {
            Location location = ex.getLocation();
            assertNotNull(location);
            assertEquals(ID, location.getSystemId());
            assertEquals(0, location.getLineNumber());
            assertEquals(6, location.getColumnNumber());
            assertTrue(ex.getNestedException() instanceof JSONException);
            assertSame(ex.getNestedException(), ex.getCause());
        }
    }

    public void testMappedErrorWithoutPosition() throws Exception {
        checkErrorWithoutPosition(mapped, nestedTooDeeply());
    }

    public void testBadgerFishErrorWithoutPosition() throws Exception {
        checkErrorWithoutPosition(badgerFish, nestedTooDeeply());
        // the root element isn't an object
        checkErrorWithoutPosition(badgerFish, "{\"root\":1}");
    }

    // The system ID must not add a position of -1 to the message.
    private void checkErrorWithoutPosition(XMLInputFactory factory, String json) {
        XMLStreamException expected = createError(factory, null, json);
        XMLStreamException actual = createError(factory, ID, json);
        assertEquals(expected.getMessage(), actual.getMessage());
        assertNull(actual.getLocation());
        assertTrue(actual.getNestedException() instanceof JSONException);
    }

    private XMLStreamException createError(XMLInputFactory factory, String systemId, String json) {
        try {
            factory.createXMLStreamReader(systemId, new StringReader(json));
        } catch (XMLStreamException ex) {
            return ex;
        }
        throw new AssertionError("Expected an error during reader creation");
    }

    private static String nestedTooDeeply() {
        StringBuilder json = new StringBuilder("{\"root\":");
        for (int i = 0; i <= JSONObject.getGlobalRecursionDepthLimit(); i++) {
            json.append('[');
        }
        return json.toString();
    }

    public void testNoSystemId() throws Exception {
        for (XMLInputFactory factory : new XMLInputFactory[] {mapped, badgerFish}) {
            factory.createXMLStreamReader(ID, stream(JSON)).close();
            checkReader(factory.createXMLStreamReader(null, stream(JSON)), null);
            checkReader(factory.createXMLStreamReader(null, new StringReader(JSON)), null);
            checkReader(factory.createXMLStreamReader(stream(JSON)), null);
            checkReader(factory.createXMLStreamReader(new StringReader(JSON)), null);
            checkReader(factory.createXMLStreamReader(new StreamSource(stream(JSON))), null);
            checkReader(factory.createXMLStreamReader(new StreamSource(new StringReader(JSON))), null);
        }
    }

    public void testSystemIdAloneIsNotAnInput() throws Exception {
        for (XMLInputFactory factory : new XMLInputFactory[] {mapped, badgerFish}) {
            try {
                factory.createXMLStreamReader(new StreamSource(ID));
                fail("Expected a StreamSource with no stream or reader to be rejected");
            } catch (UnsupportedOperationException expected) {
                // A system ID is metadata and must not be opened as a resource.
            }
        }
    }

    private static ByteArrayInputStream stream(String json) {
        return new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));
    }
}
