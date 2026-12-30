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
import java.util.Collections;

import javax.xml.stream.StreamFilter;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

import junit.framework.TestCase;

import org.codehaus.jettison.badgerfish.BadgerFishXMLInputFactory;
import org.codehaus.jettison.mapped.Configuration;
import org.codehaus.jettison.mapped.MappedXMLInputFactory;

public class FilteredStreamReaderTest extends TestCase {

    private static final String JSON = "{\"root\":{\"first\":{\"$\":\"x\"},\"last\":{\"$\":\"y\"}}}";

    public void testMappedStreamFilter() throws Exception {
        checkStreamFilter(new MappedXMLInputFactory(Collections.emptyMap()));
    }

    public void testBadgerFishStreamFilter() throws Exception {
        checkStreamFilter(new BadgerFishXMLInputFactory());
    }

    public void testMappedElementText() throws Exception {
        String json = "{\"root\":{\"first\":\"x\",\"last\":\"y\"}}";
        Configuration config = new Configuration();
        checkElementText(new MappedXMLInputFactory(config), json, XMLStreamConstants.CHARACTERS);
        config.setStandardGetElementText(true);
        checkElementText(new MappedXMLInputFactory(config), json, XMLStreamConstants.END_ELEMENT);
    }

    public void testBadgerFishElementText() throws Exception {
        checkElementText(new BadgerFishXMLInputFactory(), JSON, XMLStreamConstants.END_ELEMENT);
    }

    private void checkElementText(XMLInputFactory factory, String json, int position) throws Exception {
        XMLStreamReader input = factory.createXMLStreamReader(new StringReader(json));
        XMLStreamReader filtered = factory.createFilteredReader(input, XMLStreamReader::isStartElement);
        assertNotNull(filtered);
        try {
            assertEquals(XMLStreamConstants.START_ELEMENT, filtered.next());
            assertEquals("first", filtered.getLocalName());
            // An explicit text read retains the underlying reader's cursor semantics.
            assertEquals("x", filtered.getElementText());
            assertEquals(position, filtered.getEventType());
            assertEquals(XMLStreamConstants.START_ELEMENT, filtered.next());
            assertEquals("last", filtered.getLocalName());
        } finally {
            filtered.close();
        }
    }

    public void testRejectAllEvents() throws Exception {
        XMLStreamReader input = XMLInputFactory.newFactory().createXMLStreamReader(new StringReader("<root/>"));
        XMLInputFactory factory = new MappedXMLInputFactory(Collections.emptyMap());
        XMLStreamReader filtered = factory.createFilteredReader(input, reader -> false);
        assertNotNull(filtered);
        try {
            assertEquals(XMLStreamConstants.END_DOCUMENT, filtered.getEventType());
            assertFalse(filtered.hasNext());
        } finally {
            filtered.close();
        }
    }

    public void testAcceptedStartAndNoMoreMatchingTags() throws Exception {
        checkTagBoundary(new MappedXMLInputFactory(Collections.emptyMap()));
        checkTagBoundary(new BadgerFishXMLInputFactory());
    }

    private void checkTagBoundary(XMLInputFactory factory) throws Exception {
        XMLStreamReader input = factory.createXMLStreamReader(new StringReader("{\"root\":{}}"));
        XMLStreamReader filtered = factory.createFilteredReader(input,
                reader -> reader.getEventType() == XMLStreamConstants.START_DOCUMENT || reader.isStartElement());
        assertNotNull(filtered);
        try {
            assertEquals(XMLStreamConstants.START_DOCUMENT, filtered.getEventType());
            assertEquals(XMLStreamConstants.START_ELEMENT, filtered.nextTag());
            assertEquals("root", filtered.getLocalName());

            // The filter rejects the closing tag, so nextTag() must reach the end of the document.
            try {
                filtered.nextTag();
                fail("Expected an XMLStreamException when no accepted tags remain");
            } catch (XMLStreamException expected) {
                assertEquals(XMLStreamConstants.END_DOCUMENT, filtered.getEventType());
                assertFalse(filtered.hasNext());
            }
        } finally {
            filtered.close();
        }
    }

    private void checkStreamFilter(XMLInputFactory factory) throws Exception {
        XMLStreamReader input = factory.createXMLStreamReader(new StringReader(JSON));
        StreamFilter starts = new StreamFilter() {
            private boolean reachedEnd;

            @Override
            public boolean accept(XMLStreamReader reader) {
                // Fail promptly if next() loops on a rejected END_DOCUMENT.
                assertFalse("Filter called after END_DOCUMENT", reachedEnd);
                reachedEnd = reader.getEventType() == XMLStreamConstants.END_DOCUMENT;
                return reader.isStartElement();
            }
        };
        XMLStreamReader filtered = factory.createFilteredReader(input, starts);
        assertNotNull(filtered);
        try {
            // START_DOCUMENT is rejected, so the root should already be visible.
            assertTrue(filtered.isStartElement());
            assertEquals("root", filtered.getLocalName());
            assertEquals(XMLStreamConstants.START_ELEMENT, filtered.next());
            assertEquals("first", filtered.getLocalName());

            // Skip both the text and the end tag without consuming the next match twice.
            assertTrue(filtered.hasNext());
            assertTrue(filtered.hasNext());
            assertEquals(XMLStreamConstants.START_ELEMENT, filtered.next());
            assertEquals("last", filtered.getLocalName());
            // END_DOCUMENT terminates the stream even when the filter rejects it.
            assertEquals(XMLStreamConstants.END_DOCUMENT, filtered.next());
            assertFalse(filtered.hasNext());
        } finally {
            filtered.close();
        }

        input = factory.createXMLStreamReader(new StringReader(JSON));
        input.next();
        filtered = factory.createFilteredReader(input,
                reader -> reader.isStartElement() && !"first".equals(reader.getLocalName()));
        try {
            // An already accepted event must not be skipped during construction.
            assertEquals("root", filtered.getLocalName());
            // Skip both tags of the rejected first child.
            assertEquals(XMLStreamConstants.START_ELEMENT, filtered.nextTag());
            assertEquals("last", filtered.getLocalName());
        } finally {
            filtered.close();
        }
    }
}
