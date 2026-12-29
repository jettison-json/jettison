/**
 * Copyright 2006 Envoi Solutions LLC
 *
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

import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.xml.namespace.QName;

import org.codehaus.jettison.AbstractXMLStreamWriter;

import junit.framework.TestCase;

public class MappedNamespaceConventionAttributesTest extends TestCase {

    private String writeWithAttributes(List attributes) throws Exception {
        Configuration c = new Configuration();
        c.setAttributesAsElements(attributes);
        MappedNamespaceConvention con = new MappedNamespaceConvention(c);
        StringWriter strWriter = new StringWriter();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        w.writeStartDocument();
        w.writeStartElement("r");
        w.writeAttribute(null, "", "a", "1");
        w.writeEndElement();
        w.writeEndDocument();
        w.close();
        strWriter.close();
        return strWriter.toString();
    }

    public void testStringAttributeAsElement() throws Exception {
        assertEquals("{\"r\":{\"a\":1}}",
            writeWithAttributes(Arrays.asList("a")));
    }

    public void testQNameAttributeAsElement() throws Exception {
        assertEquals("{\"r\":{\"a\":1}}",
            writeWithAttributes(Arrays.asList(new QName("a"))));
    }

    public void testNamespacedEntriesInBothForms() throws Exception {
        Map ns = new HashMap();
        ns.put("urn:x", "x");
        List mixed = new ArrayList();
        mixed.add("{urn:x}a");
        mixed.add(new QName("urn:x", "b"));
        Configuration c = new Configuration(ns, mixed, null);
        MappedNamespaceConvention con = new MappedNamespaceConvention(c);
        assertTrue(con.isElement("x", "urn:x", "a"));
        assertTrue(con.isElement("x", "urn:x", "b"));
        assertFalse(con.isElement("x", "urn:x", "c"));
        StringWriter strWriter = new StringWriter();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        w.writeStartDocument();
        w.writeStartElement("r");
        w.writeAttribute("x", "urn:x", "a", "1");
        w.writeEndElement();
        w.writeEndDocument();
        w.close();
        strWriter.close();
        assertEquals("{\"r\":{\"x.a\":1}}", strWriter.toString());
    }

    public void testInvalidEntryTypeRejectedOnConventionCreation() {
        Configuration c = new Configuration();
        c.setAttributesAsElements(Arrays.asList(Integer.valueOf(5)));
        try {
            new MappedNamespaceConvention(c);
            fail("Expected IllegalArgumentException for an invalid attributesAsElements entry");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("5"));
        }
    }

    private String writeWithTwoArgAttribute(List attributes) throws Exception {
        Configuration c = new Configuration();
        c.setAttributesAsElements(attributes);
        MappedNamespaceConvention con = new MappedNamespaceConvention(c);
        StringWriter strWriter = new StringWriter();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        w.writeStartDocument();
        w.writeStartElement("r");
        w.writeAttribute("a", "1");
        w.writeEndElement();
        w.writeEndDocument();
        w.close();
        strWriter.close();
        return strWriter.toString();
    }

    public void testTwoArgStringAttributeAsElement() throws Exception {
        assertEquals("{\"r\":{\"a\":1}}",
            writeWithTwoArgAttribute(Arrays.asList("a")));
    }

    public void testTwoArgQNameAttributeAsElement() throws Exception {
        assertEquals("{\"r\":{\"a\":1}}",
            writeWithTwoArgAttribute(Arrays.asList(new QName("a"))));
    }
}
