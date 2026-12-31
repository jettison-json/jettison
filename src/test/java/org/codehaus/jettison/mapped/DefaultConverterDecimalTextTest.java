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

import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamReader;
import javax.xml.stream.XMLStreamWriter;

import junit.framework.TestCase;

public class DefaultConverterDecimalTextTest extends TestCase {

    public void testPreserveDecimalText() throws Exception {
        for (boolean enforce : new boolean[] { false, true }) {
            DefaultConverter normal = new DefaultConverter();
            normal.setEnforce32BitInt(enforce);
            DefaultConverter preserving = new DefaultConverter();
            preserving.setEnforce32BitInt(enforce);
            preserving.setPreserveDecimalText(true);

            // Input, default JSON number, text read from that number
            for (String[] row : new String[][] {
                { "1.0", "1", "1" }, { "10.0", "10", "10" }, { "-2.0", "-2", "-2" },
                { "0.0", "0", "0" }, { "-0.0", "-0", "0" }
            }) {
                assertMapped(normal, row[0], row[1], row[2]);
                assertMapped(preserving, row[0], "\"" + row[0] + "\"", row[0]);
            }
            preserving.setPreserveDecimalText(false);
            assertMapped(preserving, "1.0", "1", "1");
        }
    }

    public void testOtherValuesAreUnchanged() throws Exception {
        DefaultConverter converter = new DefaultConverter();
        for (boolean enforce : new boolean[] { false, true }) {
            converter.setEnforce32BitInt(enforce);
            for (boolean preserve : new boolean[] { false, true }) {
                converter.setPreserveDecimalText(preserve);
                for (String number : new String[] { "1.5", "1.0E7", "0", "2147483647", "-2147483648" }) {
                    assertMapped(converter, number, number, number);
                }
                for (String text : new String[] { "1.50", "2.10", "12345678.0", "-0", "1.0e7",
                        "NaN", "Infinity", "-Infinity", "1.0E999" }) {
                    assertMapped(converter, text, "\"" + text + "\"", text);
                }
                for (String number : new String[] { "2147483648", "-2147483649" }) {
                    assertMapped(converter, number, enforce ? "\"" + number + "\"" : number, number);
                }
            }
        }
    }

    private void assertMapped(DefaultConverter converter, String text, String jsonValue, String readBack)
            throws Exception {
        Configuration config = new Configuration();
        config.setTypeConverter(converter);
        StringWriter output = new StringWriter();
        XMLStreamWriter writer = new MappedXMLOutputFactory(config).createXMLStreamWriter(output);
        writer.writeStartDocument();
        writer.writeStartElement("v");
        writer.writeCharacters(text);
        writer.writeEndElement();
        writer.writeEndDocument();
        writer.close();

        assertEquals(text, "{\"v\":" + jsonValue + "}", output.toString());
        XMLStreamReader reader = new MappedXMLInputFactory(config).createXMLStreamReader(
                new StringReader(output.toString()));
        try {
            assertEquals(XMLStreamConstants.START_ELEMENT, reader.next());
            assertEquals(XMLStreamConstants.CHARACTERS, reader.next());
            assertEquals(text, readBack, reader.getText());
            assertEquals(XMLStreamConstants.END_ELEMENT, reader.next());
        } finally {
            reader.close();
        }
    }
}
