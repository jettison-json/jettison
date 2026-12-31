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
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import javax.xml.namespace.QName;
import javax.xml.stream.XMLStreamException;

import org.codehaus.jettison.AbstractXMLStreamWriter;

import junit.framework.TestCase;

public class MappedXMLStreamWriterTest extends TestCase {
    
    public void testRoot() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedNamespaceConvention con = new MappedNamespaceConvention();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
       
        assertEquals("{\"root\":\"\"}", strWriter.toString());
    }
    
    public void testChild() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedNamespaceConvention con = new MappedNamespaceConvention();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        w.writeStartElement("child");
        w.writeEndElement();
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"root\":{\"child\":\"\"}}", strWriter.toString());
    }
    
    public void testChildDropElement() throws Exception {
        StringWriter strWriter = new StringWriter();
        Configuration c = new Configuration();
        c.setDropRootElement(true);
        MappedNamespaceConvention con = new MappedNamespaceConvention(c);
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        w.writeStartElement("child");
        w.writeEndElement();
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"child\":\"\"}", strWriter.toString());
    }
    
    public void testChildDropElement2() throws Exception {
        StringWriter strWriter = new StringWriter();
        Configuration c = new Configuration();
        c.setDropRootElement(true);
        MappedNamespaceConvention con = new MappedNamespaceConvention(c);
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        w.writeStartElement("root2");
        w.writeStartElement("child");
        w.writeEndElement();
        w.writeEndElement();
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"root2\":{\"child\":\"\"}}", strWriter.toString());
    }
    
    public void testChildDropElement3() throws Exception {
        StringWriter strWriter = new StringWriter();
        Configuration c = new Configuration();
        List<String> ignoredElements = new LinkedList<String>();
        ignoredElements.add("root");
        ignoredElements.add("root2");
        c.setIgnoredElements(ignoredElements);
        MappedNamespaceConvention con = new MappedNamespaceConvention(c);
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        w.writeStartElement("root2");
        w.writeStartElement("child");
        w.writeEndElement();
        w.writeEndElement();
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"child\":\"\"}", strWriter.toString());
    }
    
    public void testChildDropElement4() throws Exception {
        StringWriter strWriter = new StringWriter();
        Configuration c = new Configuration();
        List<String> ignoredElements = new LinkedList<String>();
        ignoredElements.add("child");
        c.setIgnoredElements(ignoredElements);
        MappedNamespaceConvention con = new MappedNamespaceConvention(c);
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        w.writeStartElement("child");
        w.writeEndElement();
        w.writeStartElement("child2");
        w.writeEndElement();
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"root\":{\"child2\":\"\"}}", strWriter.toString());
    }
    
    public void testChildDropElementLast() throws Exception {
        StringWriter strWriter = new StringWriter();
        Configuration c = new Configuration();
        List<String> ignoredElements = new LinkedList<String>();
        ignoredElements.add("child");
        c.setIgnoredElements(ignoredElements);
        MappedNamespaceConvention con = new MappedNamespaceConvention(c);
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);

        // as testChildDropElement4, but with the dropped element last
        w.writeStartDocument();
        w.writeStartElement("root");
        w.writeStartElement("child2");
        w.writeEndElement();
        w.writeStartElement("child");
        w.writeEndElement();
        w.writeEndElement();
        w.writeEndDocument();

        w.close();
        strWriter.close();

        assertEquals("{\"root\":{\"child2\":\"\"}}", strWriter.toString());
    }

    public void testText() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedNamespaceConvention con = new MappedNamespaceConvention();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        w.writeStartElement("child");
        
        w.writeCharacters("test");
        w.writeCharacters("test");
        w.writeCharacters("test".toCharArray(), 0, 4);
        w.writeEndElement();
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"root\":{\"child\":\"testtesttest\"}}", strWriter.toString());
    }
    
    public void testArraySlashEscaping() throws Exception {
        Configuration config = new Configuration();
        assertArraySlashEscaping(new MappedNamespaceConvention(config), "a/b", "a\\/b");
        config.setEscapeForwardSlashAlways(false);
        assertArraySlashEscaping(new MappedNamespaceConvention(config), "a/b", "a/b");
        config.setEscapeForwardSlashAlways(true);
        MappedNamespaceConvention convention = new MappedNamespaceConvention(config);
        assertArraySlashEscaping(convention, "a\\/b", "a\\/b");
        convention.setEscapeForwardSlashAlways(false);
        assertArraySlashEscaping(convention, "a/b", "a/b");
    }

    private void assertArraySlashEscaping(MappedNamespaceConvention convention,
                                          String scalar, String array) throws Exception {
        StringWriter output = new StringWriter();
        AbstractXMLStreamWriter writer = new MappedXMLStreamWriter(convention, output);
        writer.serializeAsArray("first");
        writer.serializeAsArray("last");
        writer.writeStartDocument();
        writer.writeStartElement("root");
        for (String key : new String[] {"first", "single", "repeat", "repeat", "last"}) {
            writer.writeStartElement(key);
            writer.writeCharacters("a/b</c");
            writer.writeEndElement();
        }
        writer.writeEndElement();
        writer.writeEndDocument();
        writer.close();

        String element = "\"" + array + "<\\/c\"";
        assertEquals("{\"root\":{\"first\":[" + element + "],\"single\":\"" + scalar
                + "<\\/c\",\"repeat\":[" + element + "," + element + "],\"last\":[" + element + "]}}",
                output.toString());
    }

    public void testTextEscapeForwardSlash() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedNamespaceConvention con = new MappedNamespaceConvention();
        con.setEscapeForwardSlashAlways(true);
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        w.writeStartElement("child");
        
        w.writeCharacters("http://localhost:8080/json");
        w.writeEndElement();
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"root\":{\"child\":\"http:\\/\\/localhost:8080\\/json\"}}", strWriter.toString());
    }
    public void testTextForwardSlash() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedNamespaceConvention con = new MappedNamespaceConvention();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        w.writeStartElement("child");
        
        w.writeCharacters("http://localhost:8080/json");
        w.writeEndElement();
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"root\":{\"child\":\"http://localhost:8080/json\"}}", strWriter.toString());
    }
    public void testTextForwardSlashWithLeftAngle() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedNamespaceConvention con = new MappedNamespaceConvention();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        w.writeStartElement("child");
        
        w.writeCharacters("</abc>");
        w.writeEndElement();
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"root\":{\"child\":\"<\\/abc>\"}}", strWriter.toString());
    }
    public void testTextForwardSlashFirstChar() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedNamespaceConvention con = new MappedNamespaceConvention();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        w.writeStartElement("child");
        
        w.writeCharacters("/abc");
        w.writeEndElement();
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"root\":{\"child\":\"/abc\"}}", strWriter.toString());
    }
    
    public void testTextNullAsString() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedNamespaceConvention con = new MappedNamespaceConvention();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        w.writeStartElement("child");
        w.writeCharacters(null);
        w.writeEndElement();
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"root\":{\"child\":\"null\"}}", strWriter.toString());
    }
    
    public void testTextNullAsNull() throws Exception {
        StringWriter strWriter = new StringWriter();
        Configuration c = new Configuration();
        c.setWriteNullAsString(false);
        MappedNamespaceConvention con = new MappedNamespaceConvention(c);
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        w.writeStartElement("child");
        w.writeCharacters(null);
        w.writeEndElement();
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"root\":{\"child\":null}}", strWriter.toString());
    }
    
    public void testAttributes() throws Exception {
        StringWriter strWriter = new StringWriter();
        
        Map xtoj = new HashMap();
        xtoj.put("http://foo/", "foo");
        MappedNamespaceConvention con = new MappedNamespaceConvention(new Configuration(xtoj));
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        w.writeAttribute("att", "attvalue");
        w.writeAttribute("http://foo/", "att2", "attvalue");
        
        
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"root\":{\"@att\":\"attvalue\",\"@foo.att2\":\"attvalue\"}}", strWriter.toString());
    }
    
    public void testIntAttribute() throws Exception {
        StringWriter strWriter = new StringWriter();
        
        MappedNamespaceConvention con = new MappedNamespaceConvention(new Configuration());
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        w.writeAttribute("att", "123");
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"root\":{\"@att\":123}}", strWriter.toString());
    }
    public void testIntAttributeAsString() throws Exception {
        StringWriter strWriter = new StringWriter();
        
        Configuration c = new Configuration();
        c.setTypeConverter(new SimpleConverter());
        MappedNamespaceConvention con = new MappedNamespaceConvention(c);
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        w.writeAttribute("att", "123");
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"root\":{\"@att\":\"123\"}}", strWriter.toString());
    }
    

    public void testAttributesAsElements() throws Exception {
        StringWriter strWriter = new StringWriter();
        
        Map xtoj = new HashMap();
        xtoj.put("http://foo/", "foo");
        List atts = new ArrayList();
        atts.add(new QName("http://foo/", "att2"));
        
        Configuration c = new Configuration(xtoj, atts, null);
        
        MappedNamespaceConvention con = new MappedNamespaceConvention(c);
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        w.writeAttribute("att", "attvalue");
        w.writeAttribute("http://foo/", "att2", "attvalue");
        
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"root\":{\"@att\":\"attvalue\",\"foo.att2\":\"attvalue\"}}", strWriter.toString());
    }

    public void testAttributesWithAtSupressed() throws Exception {
        StringWriter strWriter = new StringWriter();
        
        Map xtoj = new HashMap();
        xtoj.put("http://foo/", "foo");
        List atts = new ArrayList();
        atts.add(new QName("http://foo/", "att2"));
        
        Configuration c = new Configuration(xtoj, atts, null);
        c.setSupressAtAttributes(true);
        
        MappedNamespaceConvention con = new MappedNamespaceConvention(c);
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        w.writeAttribute("att", "attvalue");
        w.writeAttribute("http://foo/", "att2", "attvalue");
        
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"root\":{\"att\":\"attvalue\",\"foo.att2\":\"attvalue\"}}", strWriter.toString());
    }
    
    public void testTwoChildren() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedNamespaceConvention con = new MappedNamespaceConvention();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        
        w.writeStartElement("child1");
        w.writeEndElement();
        
        w.writeStartElement("child2");
        w.writeEndElement();
        
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"root\":{\"child1\":\"\",\"child2\":\"\"}}", strWriter.toString());
    }
    
    public void testTwoChildrenWithSubChild() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedNamespaceConvention con = new MappedNamespaceConvention();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        
        w.writeStartElement("child1");
        w.writeStartElement("subchild");
        w.writeEndElement();
        w.writeEndElement();
        
        w.writeStartElement("child2");
        w.writeStartElement("subchild");
        w.writeEndElement();
        w.writeEndElement();
        
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"root\":{" +
                        "\"child1\":{\"subchild\":\"\"}," +
                        "\"child2\":{\"subchild\":\"\"}}}", strWriter.toString());
    }
 
    public void testTwoChildrenWithSubChildWithText() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedNamespaceConvention con = new MappedNamespaceConvention();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        
        w.writeStartElement("child1");
        w.writeStartElement("subchild1");
        w.writeCharacters("test");
        w.writeEndElement();
        
        w.writeStartElement("subchild2");
        w.writeCharacters("test");
        w.writeEndElement();
        
        w.writeEndElement();
        
        w.writeStartElement("child2");
        w.writeStartElement("subchild");
        w.writeCharacters("test");
        w.writeEndElement();
        w.writeEndElement();
        
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"root\":{" +
                        "\"child1\":{\"subchild1\":\"test\",\"subchild2\":\"test\"}," +
                        "\"child2\":{\"subchild\":\"test\"}}}", strWriter.toString());
    }
    
    public void testNestedArrayOfChildren() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedNamespaceConvention con = new MappedNamespaceConvention();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        
        	w.writeStartElement("subchild1");
        
        		w.writeStartElement("subchild2");
        			w.writeCharacters("first sub2");
        		w.writeEndElement();
        
        		w.writeStartElement("subchild2");
        			w.writeStartElement("subchild3");
        				w.writeCharacters("first sub3");
        			w.writeEndElement();
        			w.writeStartElement("subchild3");
        				w.writeCharacters("second sub3");
        			w.writeEndElement();
        		w.writeEndElement();
        
        		w.writeStartElement("subchild2");
        			w.writeCharacters("third sub2");
        		w.writeEndElement();
        
        	w.writeEndElement();
        
        	w.writeStartElement("subchild1");
        		w.writeCharacters("sub1");
        	w.writeEndElement();
        	
        	//w.writeEndElement();
        
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"root\":{\"subchild1\":[{\"subchild2\":[\"first sub2\",{\"subchild3\":[\"first sub3\",\"second sub3\"]},\"third sub2\"]},\"sub1\"]}}"
, strWriter.toString());
    }
    
    //ISSUE-48
    public void testNestedArrayOfChildrenWithComplexElements() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedNamespaceConvention con = new MappedNamespaceConvention();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        
        	w.writeStartElement("subchild1");
        
        		w.writeStartElement("subchild2");
        			w.writeCharacters("first sub2");
        		w.writeEndElement();
        		
        	w.writeEndElement();
        	
        	w.writeStartElement("subchild1");
    			w.writeCharacters("text");
    		w.writeEndElement();
    		
        	w.writeStartElement("subchild1");
		 	   w.writeCharacters("text1");
		    w.writeEndElement();
			
			w.writeStartElement("outer");
				w.writeCharacters("test");
			w.writeEndElement();
        
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals(strWriter.toString(), "{\"root\":{\"subchild1\":[{\"subchild2\":\"first sub2\"},\"text\",\"text1\"],\"outer\":\"test\"}}");
    }
    
    public void testArrayOfChildren() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedNamespaceConvention con = new MappedNamespaceConvention();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        
        w.writeStartElement("child");
        w.writeCharacters("first");
        w.writeEndElement();
        
        w.writeStartElement("child");
        w.writeCharacters("second");
        w.writeEndElement();
        
        w.writeStartElement("child");
        w.writeCharacters("third");
        w.writeEndElement();
        
        w.writeEndElement();
        
        w.writeStartElement("other");
        w.writeCharacters("test");
        w.writeEndElement();
        
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"root\":{\"child\":[\"first\",\"second\",\"third\"]},\"other\":\"test\"}", strWriter.toString());
    }
    
    public void testTextInManyPieces() throws Exception {
        // Each piece of text of an element with attributes or child elements
        // used to be appended by copying all the text before it, which took
        // time quadratic in the number of pieces
        int count = 100000;
        StringWriter strWriter = new StringWriter();
        MappedXMLStreamWriter w = new MappedXMLStreamWriter(new MappedNamespaceConvention(), strWriter);
        w.writeStartDocument();
        w.writeStartElement("t");
        w.writeAttribute("id", "1");
        StringBuilder expected = new StringBuilder();
        for (int i = 0; i < count; i++) {
            w.writeCharacters("chunk" + i);
            expected.append("chunk").append(i);
        }
        w.writeEndElement();
        w.writeEndDocument();
        w.close();
        assertEquals("{\"t\":{\"@id\":1,\"$\":\"" + expected + "\"}}", strWriter.toString());
    }

    public void testTextAroundChildElements() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedXMLStreamWriter w = new MappedXMLStreamWriter(new MappedNamespaceConvention(), strWriter);
        w.writeStartDocument();
        w.writeStartElement("p");
        w.writeAttribute("id", "1");
        w.writeCharacters("one ");
        w.writeCharacters(" two");
        w.writeStartElement("b");
        w.writeCharacters("x");
        w.writeEndElement();
        w.writeCharacters("three");
        w.writeCharacters(" ");
        w.writeCharacters("four");
        w.writeEndElement();
        w.writeEndDocument();
        w.close();
        // mixed text is trimmed
        assertEquals("{\"p\":{\"@id\":1,\"$\":\"onetwothreefour\",\"b\":\"x\"}}", strWriter.toString());
    }

    public void testTextWithChildElementNamedAsTheValueKey() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedXMLStreamWriter w = new MappedXMLStreamWriter(new MappedNamespaceConvention(), strWriter);
        w.setValueKey("t");
        w.writeStartDocument();
        w.writeStartElement("p");
        w.writeAttribute("id", "1");
        w.writeCharacters("a");
        w.writeCharacters(" b");
        w.writeCharacters(" c");
        // the text and the child element make an array, and later text is
        // appended to it as a string
        w.writeStartElement("t");
        w.writeCharacters("child");
        w.writeEndElement();
        w.writeCharacters("d");
        w.writeCharacters("e");
        w.writeCharacters("f");
        // and text after the value key changes goes to the new key
        w.setValueKey("u");
        w.writeCharacters("g");
        w.writeCharacters("h");
        w.writeCharacters("i");
        w.writeEndElement();
        w.writeEndDocument();
        w.close();
        assertEquals("{\"p\":{\"@id\":1,\"t\":\"[\\\"a b c\\\",\\\"child\\\"]def\",\"u\":\"ghi\"}}",
            strWriter.toString());
    }

    public void testArrayKeysWithSlash() throws Exception {
        StringWriter strWriter = new StringWriter();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(new MappedNamespaceConvention(), strWriter);
        // only the item elements of the a elements are arrays
        w.serializeAsArray("root/a/item");
        w.writeStartDocument();
        w.writeStartElement("root");
        w.writeAttribute("id", "1");
        w.writeStartElement("a");
        w.writeCharacters("text");
        w.writeStartElement("item");
        w.writeCharacters("1");
        w.writeEndElement();
        w.writeEndElement();
        w.writeStartElement("b");
        w.writeStartElement("item");
        w.writeCharacters("2");
        w.writeEndElement();
        w.writeEndElement();
        w.writeStartElement("a");
        w.writeStartElement("item");
        w.writeCharacters("3");
        w.writeEndElement();
        w.writeEndElement();
        w.writeEndElement();
        w.writeEndDocument();
        w.close();

        assertEquals("{\"root\":{\"@id\":1,\"a\":[{\"$\":\"text\",\"item\":[1]},{\"item\":[3]}],"
            + "\"b\":{\"item\":2}}}", strWriter.toString());
    }

    public void testArrayKeysWithSlashConfiguredWhileWriting() throws Exception {
        StringWriter strWriter = new StringWriter();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(new MappedNamespaceConvention(), strWriter);
        w.writeStartDocument();
        w.writeStartElement("root");
        w.writeStartElement("a");
        w.serializeAsArray("root/a/item");
        w.writeStartElement("item");
        w.writeCharacters("1");
        w.writeEndElement();
        w.writeEndElement();
        w.writeEndElement();
        w.writeEndDocument();
        w.close();

        assertEquals("{\"root\":{\"a\":{\"item\":[1]}}}", strWriter.toString());
    }

    public void testOpenElementsDontKeepTheirAncestorKeys() throws Exception {
        // Each open element used to keep the keys of all its ancestors, which
        // took memory quadratic in the depth: 400MB for these names
        int depth = 450;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 2000; i++) {
            sb.append('n');
        }
        String name = sb.toString();
        StringWriter strWriter = new StringWriter();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(new MappedNamespaceConvention(), strWriter);
        w.writeStartDocument();
        for (int i = 0; i < depth; i++) {
            w.writeStartElement(name);
        }
        java.lang.reflect.Field currentField = MappedXMLStreamWriter.class.getDeclaredField("current");
        currentField.setAccessible(true);
        Object current = currentField.get(w);
        for (Class<?> c = current.getClass(); c != null; c = c.getSuperclass()) {
            for (java.lang.reflect.Field field : c.getDeclaredFields()) {
                if (field.getType() == String.class) {
                    field.setAccessible(true);
                    String value = (String) field.get(current);
                    assertTrue(field.getName(), value == null || value.length() <= name.length());
                }
            }
        }
        w.writeCharacters("x");
        for (int i = 0; i < depth; i++) {
            w.writeEndElement();
        }
        w.writeEndDocument();
        w.close();
        StringBuilder expected = new StringBuilder();
        for (int i = 0; i < depth; i++) {
            expected.append("{\"").append(name).append("\":");
        }
        expected.append("\"x\"");
        for (int i = 0; i < depth; i++) {
            expected.append('}');
        }
        assertEquals(expected.toString(), strWriter.toString());
    }

    public void testMixedArrayAndJSONObject() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedNamespaceConvention con = new MappedNamespaceConvention();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        w.serializeAsArray("results");
        w.writeStartDocument();
        w.writeStartElement("SearchResult");
        w.writeStartElement("results");
        w.writeStartElement("field");
        w.writeCharacters("1");
        w.writeEndElement();
        w.writeStartElement("field");
        w.writeCharacters("2");
        w.writeEndElement();
        w.writeEndElement();
        w.writeStartElement("results");
        w.writeStartElement("field");
        w.writeCharacters("1");
        w.writeEndElement();
        w.writeStartElement("field");
        w.writeCharacters("2");
        w.writeEndElement();
        w.writeEndElement();
        
        w.writeStartElement("total");
        w.writeCharacters("2");
        w.writeEndElement();
        
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        assertEquals("{\"SearchResult\":{\"results\":[{\"field\":[1,2]},{\"field\":[1,2]}],\"total\":2}}", 
        	strWriter.toString());
    }
    
    public void testMixedArrayAndJSONObject2() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedNamespaceConvention con = new MappedNamespaceConvention();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        w.writeStartDocument();
        w.writeStartElement("TestResult");
        w.writeStartElement("company");
        w.writeStartElement("name");
        w.writeCharacters("Acme");
        w.writeEndElement();
        w.writeStartElement("phone");
        w.writeStartElement("type");
        w.writeCharacters("main");
        w.writeEndElement();
        w.writeStartElement("number");
        w.writeCharacters("123");
        w.writeEndElement();
        w.writeEndElement();
        
        w.writeStartElement("ceo");
        w.writeStartElement("firstname");
        w.writeCharacters("John");
        w.writeEndElement();
        w.writeStartElement("phone");
        w.writeCharacters("567");
        w.writeEndElement();
        w.writeEndElement();
        
        w.writeStartElement("address");
        w.writeCharacters("Main st");
        w.writeEndElement();
        
        w.writeEndElement();
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        assertEquals("{\"TestResult\":{\"company\":{\"name\":\"Acme\",\"phone\":"
        		+ "{\"type\":\"main\",\"number\":123},\"ceo\":{\"firstname\":\"John\","
        		+ "\"phone\":567},\"address\":\"Main st\"}}}", 
        	strWriter.toString());
    }
    
    public void testComplexArrayOfChildren() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedNamespaceConvention con = new MappedNamespaceConvention();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        
        addChild(w);
        addChild(w);
        addChild(w);
        addChild(w);
        
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"root\":{\"child\":[" +
                     "{\"subchild1\":\"test\",\"subchild2\":\"test\"}," +
                     "{\"subchild1\":\"test\",\"subchild2\":\"test\"}," +
                     "{\"subchild1\":\"test\",\"subchild2\":\"test\"}," +
                     "{\"subchild1\":\"test\",\"subchild2\":\"test\"}]}}", strWriter.toString());
    }

    private void addChild(AbstractXMLStreamWriter w) throws XMLStreamException {
        w.writeStartElement("child");
        
        w.writeStartElement("subchild1");
        w.writeCharacters("test");
        w.writeEndElement();
        
        w.writeStartElement("subchild2");
        w.writeCharacters("test");
        w.writeEndElement();
        
        w.writeEndElement();
    }
    
    public void testNamespacedElements() throws Exception {
        StringWriter strWriter = new StringWriter();
        
        Map xtoj = new HashMap();
        xtoj.put("http://foo/", "foo");
        MappedNamespaceConvention con = new MappedNamespaceConvention(new Configuration(xtoj));
        
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("http://foo/", "root");
        
        w.writeStartElement("http://foo/", "child");
        w.writeEndElement();
        
        w.writeStartElement("http://foo/", "child");
        w.writeEndElement();
        
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"foo.root\":{\"foo.child\":[\"\",\"\"]}}", strWriter.toString());
    }
    
    public void testIssue18Enh() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedNamespaceConvention con = new MappedNamespaceConvention();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("", "a", "");

        w.writeStartElement("", "vals", "");
        
        w.writeStartElement("", "string", "");
        w.writeCharacters("1");
        w.writeEndElement();
        
        w.writeStartElement("", "string", "");
        w.writeCharacters("2");
        w.writeEndElement();
        
        w.writeStartElement("", "string", "");
        w.writeCharacters("3");
        w.writeEndElement();
        
        w.writeEndElement();
        
        w.writeStartElement("", "n", "");
        w.writeCharacters("5");
        w.writeEndElement();
        
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();

        assertEquals("{\"a\":{\"vals\":{\"string\":[1,2,3]},\"n\":5}}", strWriter.toString());
    }
    
    public void testMap() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedNamespaceConvention con = new MappedNamespaceConvention();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        w.writeStartDocument();
        
        w.writeStartElement("map");
        	w.writeStartElement("entry");
        		w.writeStartElement("string");
        			w.writeCharacters("id");
        		w.writeEndElement();
        		w.writeStartElement("string");
        			w.writeCharacters("6");
        		w.writeEndElement();
        	w.writeEndElement();
        	w.writeStartElement("entry");
        		w.writeStartElement("string");
    				w.writeCharacters("name");
    			w.writeEndElement();
    			w.writeStartElement("string");
    				w.writeCharacters("Dejan");
    			w.writeEndElement();
    		w.writeEndElement();
    		w.writeStartElement("entry");
        		w.writeStartElement("string");
        			w.writeCharacters("city");
        		w.writeEndElement();
        		w.writeStartElement("string");
    				w.writeCharacters("Belgrade");
    			w.writeEndElement();
    		w.writeEndElement();
        w.writeEndElement();
        
        w.writeEndDocument();
        w.close();
        strWriter.close();
        String result = strWriter.toString();
        assertEquals(result, "{\"map\":{\"entry\":[{\"string\":[\"id\",6]},{\"string\":[\"name\",\"Dejan\"]},{\"string\":[\"city\",\"Belgrade\"]}]}}");
    }
    
    public void testPrimitiveTypes() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedNamespaceConvention con = new MappedNamespaceConvention();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        
        w.writeStartElement("subchild1");
        
        w.writeStartElement("subchild2");
        w.writeCharacters(5 + "");
        w.writeEndElement();
        
        w.writeStartElement("subchild2");
        w.writeCharacters(3.14 + "");
        w.writeEndElement();
        
        w.writeStartElement("subchild2");
        w.writeCharacters(true + "");
        w.writeEndElement();
        
        w.writeStartElement("subchild2");
        w.writeCharacters("000123");
        w.writeEndElement();

        w.writeStartElement("subchild2");
        w.writeCharacters("Infinity");
        w.writeEndElement();
        
        w.writeEndElement();
        
        w.writeStartElement("subchild1");
        w.writeCharacters("sub1");
        w.writeEndElement();
        
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        String expected = "{\"root\":{\"subchild1\":[{\"subchild2\":[5,3.14,true,\"000123\",\"Infinity\"]},\"sub1\"]}}";
        String actual = strWriter.toString();
        assertEquals(expected, actual);
    }

    // issue 64
    public void testPrimitiveInfinityNaN() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedNamespaceConvention con = new MappedNamespaceConvention();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);

        w.writeStartDocument();
        w.writeStartElement("root");


        w.writeStartElement("subchild1");
        w.writeCharacters("Infinity");
        w.writeEndElement();

        w.writeStartElement("subchild1");
        w.writeCharacters("NaN");
        w.writeEndElement();


        w.writeEndElement();
        w.writeEndDocument();

        w.close();
        strWriter.close();
        String expected = "{\"root\":{\"subchild1\":[\"Infinity\",\"NaN\"]}}";
        String actual = strWriter.toString();
        assertEquals(expected, actual);
    }

    //issue 29
    public void testComplexElements() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedNamespaceConvention con = new MappedNamespaceConvention();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("", "a", "");

        w.writeStartElement("", "o", "");
        w.writeAttribute("class", "string");
        w.writeCharacters("1");
        w.writeEndElement();
        
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"a\":{\"o\":{\"@class\":\"string\",\"$\":\"1\"}}}", strWriter.toString());
    }
    
    //issue 29
    public void testIgnoreComplexElements() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedNamespaceConvention con = new MappedNamespaceConvention();
        MappedXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        w.setValueKey(null);
        
        w.writeStartDocument();
        w.writeStartElement("", "a", "");

        w.writeStartElement("", "o", "");
        w.writeAttribute("class", "string");
        w.writeCharacters("1");
        w.writeEndElement();
        
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"a\":{\"o\":{\"@class\":\"string\"}}}", strWriter.toString());
    }    
    
    public void testSingleArrayElement() throws Exception {
		StringWriter strWriter = new StringWriter();
		MappedNamespaceConvention con = new MappedNamespaceConvention();
		AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
		w.serializeAsArray(con.createKey("", "", "array-a"));

		w.writeStartDocument();
		w.writeStartElement("", "array-a", "");

		w.writeStartElement("", "a", "");
		w.writeStartElement("", "n", "");
		w.writeCharacters("1");
		w.writeEndElement();
		w.writeEndElement();

		w.writeEndElement();
		w.writeEndDocument();

		w.close();
		strWriter.close();

		assertEquals("{\"array-a\":[{\"a\":{\"n\":1}}]}", strWriter.toString());
	}
    
    public void testEmptySerializedArrayElement() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedNamespaceConvention con = new MappedNamespaceConvention();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        w.serializeAsArray(con.createKey("", "", "array-a"));

        w.writeStartDocument();
        w.writeStartElement("", "array-a", "");

        w.writeEndElement();
        w.writeEndDocument();

        w.close();
        strWriter.close();

        assertEquals("{\"array-a\":[\"\"]}", strWriter.toString());
    }
    
    public void testNestedSerializedArrayElement() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedNamespaceConvention con = new MappedNamespaceConvention();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        w.serializeAsArray(con.createKey("", "", "docs"));
        w.serializeAsArray(con.createKey("", "", "filters"));
        w.serializeAsArray(con.createKey("", "", "hosts"));

        w.writeStartDocument();
        w.writeStartElement("", "docs", "");
        w.writeStartElement("", "doc", "");
        
        w.writeStartElement("", "id", "");
        w.writeCharacters("24");
        w.writeEndElement();
        
        w.writeStartElement("", "filters", "");
        w.writeEndElement();
        
        w.writeStartElement("", "hosts", "");
        w.writeStartElement("", "host", "");
        w.writeStartElement("", "name", "");
        w.writeCharacters("foobar.com");
        w.writeEndElement(); //name
        w.writeStartElement("", "ip", "");
        w.writeCharacters("255.255.255.255");
        w.writeEndElement(); //ip
        w.writeEndElement(); // host
        w.writeEndElement(); //hosts

        w.writeEndElement(); // doc
        w.writeEndElement(); // docs
        w.writeEndDocument();

        w.close();
        strWriter.close();

        assertEquals("{\"docs\":[{\"doc\":{\"id\":24,\"filters\":[\"\"],\"hosts\":[{\"host\":{\"name\":\"foobar.com\",\"ip\":\"255.255.255.255\"}}]}}]}", strWriter.toString());
    }
    
    public void testSingleArrayElementIgnore() throws Exception {
		StringWriter strWriter = new StringWriter();
		MappedNamespaceConvention con = new MappedNamespaceConvention();
		AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);

		w.writeStartDocument();
		w.writeStartElement("", "array-a", "");

		w.writeStartElement("", "a", "");
		w.writeStartElement("", "n", "");
		w.writeCharacters("1");
		w.writeEndElement();
		w.writeEndElement();

		w.writeEndElement();
		w.writeEndDocument();

		w.close();
		strWriter.close();

		assertEquals("{\"array-a\":{\"a\":{\"n\":1}}}", strWriter.toString());
	} 
    
    //issue 26
    public void testArraysAndAttributes() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedNamespaceConvention con = new MappedNamespaceConvention();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        
        w.writeStartElement("child");
        w.writeAttribute("x", "y");
        w.writeCharacters("value");
        w.writeEndElement();
        
        w.writeStartElement("child");
        w.writeAttribute("a", "b");
        w.writeCharacters("value");
        w.writeEndElement();
        
        w.writeStartElement("child");
        w.writeAttribute("x", "z");
        w.writeCharacters("value");
        w.writeEndElement();        
        
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"root\":{\"child\":[{\"@x\":\"y\",\"$\":\"value\"},{\"@a\":\"b\",\"$\":\"value\"},{\"@x\":\"z\",\"$\":\"value\"}]}}", strWriter.toString());
    }

    //issue 36
    public void testConverter() throws Exception {
        StringWriter strWriter = new StringWriter();
        Configuration config = new Configuration();
        config.setTypeConverter(new SimpleConverter());
        MappedNamespaceConvention con = new MappedNamespaceConvention(config);
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);

        w.writeStartDocument();
        w.writeStartElement("root");
        w.writeCharacters("true");
        w.writeEndElement();

        w.writeEndDocument();

        w.close();
        strWriter.close();

        assertEquals("{\"root\":\"true\"}", strWriter.toString());        
    }
    
    //issue 52
    public void testAttributeKey() throws Exception {
        StringWriter strWriter = new StringWriter();
        
        Map xtoj = new HashMap();
        xtoj.put("http://foo/", "foo");
        Configuration conf = new Configuration(xtoj);
        conf.setAttributeKey("!");
        MappedNamespaceConvention con = new MappedNamespaceConvention(conf);
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        w.writeAttribute("att", "attvalue");
        w.writeAttribute("http://foo/", "att2", "attvalue");
        
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"root\":{\"!att\":\"attvalue\",\"!foo.att2\":\"attvalue\"}}", strWriter.toString());
    }   
    
    // issue 63
    public void testArrayAsFirstInAnArray() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedNamespaceConvention con = new MappedNamespaceConvention();
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        w.serializeAsArray(con.createKey("", "", "bazs"));
        w.serializeAsArray(con.createKey("", "", "quacks"));

        w.writeStartDocument();
        w.writeStartElement("Foo");
        	w.writeStartElement("bazs"); // array
        		w.writeStartElement("quacks"); // array
        			w.writeStartElement("goof");
        			w.writeEndElement();
        		w.writeEndElement();
        w.writeEndElement();
        w.writeEndElement();
        w.writeEndDocument();

        w.close();
        strWriter.close();

        assertEquals("{\"Foo\":{\"bazs\":[{\"quacks\":[{\"goof\":\"\"}]}]}}", strWriter.toString());
    }

    // JETTISON-65
    public void x_testImplicitCollections() throws Exception {
        StringWriter strWriter = new StringWriter();
        Configuration conf = new Configuration();
        MappedNamespaceConvention con = new MappedNamespaceConvention(conf);
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        
        w.writeStartDocument();
        w.writeStartElement("root");
        
        addChild(w);
        addChild(w);
        addChild(w);
        addChild(w);
        
        w.writeEndElement();
        w.writeEndDocument();
        
        w.close();
        strWriter.close();
        
        assertEquals("{\"root\":[" +
                     "{\"subchild1\":\"test\",\"subchild2\":\"test\"}," +
                     "{\"subchild1\":\"test\",\"subchild2\":\"test\"}," +
                     "{\"subchild1\":\"test\",\"subchild2\":\"test\"}," +
                     "{\"subchild1\":\"test\",\"subchild2\":\"test\"}]}", strWriter.toString());
    }

    // JETTISON-57
    public void testChildClassPropertyNameSameAsParentObject() throws Exception {

        StringWriter strWriter = new StringWriter();
        Configuration conf = new Configuration();
        MappedNamespaceConvention con = new MappedNamespaceConvention(conf);
        AbstractXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);

        w.writeStartDocument();
            w.writeStartElement("definition");
                w.writeStartElement("structure");
                    w.writeAttribute("name", "conversation");
                    w.writeStartElement("symbolic");
                        w.writeAttribute("name", "reason");
                    w.writeEndElement();
                    w.writeStartElement("symbolic");
                        w.writeAttribute("name", "terms");
                    w.writeEndElement();
                    w.writeStartElement("numeric");
                        w.writeAttribute("name", "amountasked");
                    w.writeEndElement();
                    w.writeStartElement("numeric");
                        w.writeAttribute("name", "amountoffered");
                    w.writeEndElement();
                    w.writeStartElement("structure");
                        w.writeAttribute("name", "check");
                        w.writeStartElement("symbolic");
                            w.writeAttribute("name", "date");
                        w.writeEndElement();
                        w.writeStartElement("structure");
                            w.writeAttribute("name", "lines");
                            w.writeAttribute("repeating", "true");
                            w.writeStartElement("symbolic");
                                w.writeAttribute("name", "type");
                            w.writeEndElement();
                            w.writeStartElement("numeric");
                                w.writeAttribute("name", "amount");
                            w.writeEndElement();
                            w.writeStartElement("numeric");
                                w.writeAttribute("name", "cost");
                            w.writeEndElement();
                        w.writeEndElement();
                    w.writeEndElement();
                w.writeEndElement();
            w.writeEndElement();
        w.writeEndDocument();

        w.close();
        strWriter.close();

        assertEquals("{\"definition\":" +
                "{\"structure\":{\"@name\":\"conversation\",\"symbolic\":" +
                "[{\"@name\":\"reason\"},{\"@name\":\"terms\"}],\"numeric\":[" +
                "{\"@name\":\"amountasked\"},{\"@name\":\"amountoffered\"}]," +
                "\"structure\":{\"@name\":\"check\",\"symbolic\":" +
                "{\"@name\":\"date\"},\"structure\":{\"@name\":\"lines\",\"@repeating\":true,\"symbolic\"" +
                ":{\"@name\":\"type\"},\"numeric\":[{\"@name\":\"amount\"},{\"@name\":\"cost\"}]}}}}}"
                , strWriter.toString());
    }

    public void testRepeatedElementAfterNullValue() throws Exception {
        assertEquals("{\"root\":{\"a\":[null,1]}}", writeRepeated(false, "null", "1"));
        assertEquals("{\"root\":{\"a\":[1,null]}}", writeRepeated(false, "1", "null"));
        assertEquals("{\"root\":{\"a\":[null,null,1]}}", writeRepeated(false, "null", "null", "1"));
        // with writeNullAsString (the default), null is written as the string "null"
        assertEquals("{\"root\":{\"a\":[\"null\",1]}}", writeRepeated(true, "null", "1"));
    }

    private String writeRepeated(boolean writeNullAsString, String... values) throws Exception {
        Configuration config = new Configuration();
        config.setWriteNullAsString(writeNullAsString);
        StringWriter strWriter = new StringWriter();
        MappedXMLStreamWriter w = new MappedXMLStreamWriter(new MappedNamespaceConvention(config), strWriter);
        w.writeStartDocument();
        w.writeStartElement("root");
        for (String value : values) {
            w.writeStartElement("a");
            w.writeCharacters(value);
            w.writeEndElement();
        }
        w.writeEndElement();
        w.writeEndDocument();
        w.close();
        return strWriter.toString();
    }

    public void testWriteEmptyElementWithNamespace() throws Exception {
        Map<String, String> namespaces = new HashMap<String, String>();
        namespaces.put("http://a", "ns1");
        MappedNamespaceConvention con = new MappedNamespaceConvention(new Configuration(namespaces));

        StringWriter strWriter = new StringWriter();
        MappedXMLStreamWriter w = new MappedXMLStreamWriter(con, strWriter);
        w.writeStartDocument();
        w.writeStartElement("root");
        w.writeEmptyElement("", "a");
        w.writeEmptyElement("http://a", "b");
        w.writeEndElement();
        w.writeEndDocument();
        w.close();
        assertEquals("{\"root\":{\"a\":\"\",\"ns1.b\":\"\"}}", strWriter.toString());
    }

    public void testCreateKey() throws Exception {
        Map<String, String> xtoj = new HashMap<String, String>();
        xtoj.put("http://foo/", "foo");
        MappedNamespaceConvention con = new MappedNamespaceConvention(new Configuration(xtoj));
        assertEquals("local", con.createKey("", "", "local"));
        assertEquals("local", con.createKey(null, null, "local"));
        assertEquals("null", con.createKey("", "", null));
        assertEquals("foo.local", con.createKey("", "http://foo/", "local"));
        assertEquals("p.local", con.createKey("p", "urn:unmapped", "local"));
        try {
            con.createKey("", "urn:unmapped", "local");
            fail();
        } catch (IllegalStateException e) {
            // expected
        }
    }

    public void testUnmappedNamespaceInWriterThrowsXMLStreamException() throws Exception {
        assertUnmappedNamespaceRejected(new WriterCall() {
            public void call(MappedXMLStreamWriter w) throws Exception {
                w.writeStartElement("", "a", "urn:x");
            }
        });
        assertUnmappedNamespaceRejected(new WriterCall() {
            public void call(MappedXMLStreamWriter w) throws Exception {
                w.writeStartElement("urn:x", "a");
            }
        });
        assertUnmappedNamespaceRejected(new WriterCall() {
            public void call(MappedXMLStreamWriter w) throws Exception {
                w.writeEmptyElement("urn:x", "a");
            }
        });
        assertUnmappedNamespaceRejected(new WriterCall() {
            public void call(MappedXMLStreamWriter w) throws Exception {
                w.writeEmptyElement("", "a", "urn:x");
            }
        });
        assertUnmappedNamespaceRejected(new WriterCall() {
            public void call(MappedXMLStreamWriter w) throws Exception {
                w.writeAttribute("urn:x", "a", "v");
            }
        });
        assertUnmappedNamespaceRejected(new WriterCall() {
            public void call(MappedXMLStreamWriter w) throws Exception {
                w.writeAttribute("", "urn:x", "a", "v");
            }
        });
    }

    public void testPassedPrefixUsedForUnmappedNamespace() throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedXMLStreamWriter w = new MappedXMLStreamWriter(
                new MappedNamespaceConvention(new Configuration()), strWriter);
        w.writeStartDocument();
        w.writeStartElement("p", "a", "urn:x");
        w.writeAttribute("q", "urn:x", "att", "v");
        w.writeEndElement();
        w.writeEndDocument();
        w.close();
        assertEquals("{\"p.a\":{\"@q.att\":\"v\"}}", strWriter.toString());
    }

    private interface WriterCall {
        void call(MappedXMLStreamWriter w) throws Exception;
    }

    private void assertUnmappedNamespaceRejected(WriterCall call) throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedXMLStreamWriter w = new MappedXMLStreamWriter(
                new MappedNamespaceConvention(new Configuration()), strWriter);
        w.writeStartDocument();
        try {
            call.call(w);
            fail("Expected XMLStreamException for unmapped namespace");
        } catch (XMLStreamException e) {
            assertEquals("No JSON prefix for namespace urn:x: add it to the Configuration's namespace map",
                    e.getMessage());
            assertTrue(e.getCause() instanceof IllegalStateException);
            assertEquals("Invalid JSON namespace: urn:x", e.getCause().getMessage());
        }
    }

    public void testWriterUsableAfterUnmappedNamespaceRejected() throws Exception {
        // a rejected element or attribute leaves the writer as it was, so the
        // document can still be completed
        StringWriter strWriter = new StringWriter();
        MappedXMLStreamWriter w = new MappedXMLStreamWriter(
                new MappedNamespaceConvention(new Configuration()), strWriter);
        w.writeStartDocument();
        w.writeStartElement("root");
        try {
            w.writeStartElement("urn:x", "a");
            fail("Expected XMLStreamException for unmapped namespace");
        } catch (XMLStreamException e) {
            // expected
        }
        try {
            w.writeAttribute("urn:x", "att", "v");
            fail("Expected XMLStreamException for unmapped namespace");
        } catch (XMLStreamException e) {
            // expected
        }
        w.writeStartElement("b");
        w.writeCharacters("text");
        w.writeEndElement();
        w.writeEndElement();
        w.writeEndDocument();
        w.close();
        assertEquals("{\"root\":{\"b\":\"text\"}}", strWriter.toString());
    }

    public void testNullValueKeyWithTextBeforeChildElement() throws Exception {
        // with a null value key, text in an element with child elements is dropped,
        // wherever it appears
        assertEquals("{\"a\":{\"b\":1}}", writeWithNullValueKey("\n  ", null));
        assertEquals("{\"a\":{\"b\":1}}", writeWithNullValueKey("text", null));
        assertEquals("{\"a\":{\"b\":1}}", writeWithNullValueKey(null, "\n"));
        assertEquals("{\"a\":{\"b\":1}}", writeWithNullValueKey("text", "more"));
    }

    private String writeWithNullValueKey(String before, String after) throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedXMLStreamWriter w = new MappedXMLStreamWriter(new MappedNamespaceConvention(new Configuration()), strWriter);
        w.setValueKey(null);
        w.writeStartDocument();
        w.writeStartElement("a");
        if (before != null) {
            w.writeCharacters(before);
        }
        w.writeStartElement("b");
        w.writeCharacters("1");
        w.writeEndElement();
        if (after != null) {
            w.writeCharacters(after);
        }
        w.writeEndElement();
        w.writeEndDocument();
        w.close();
        return strWriter.toString();
    }

    public void testIgnoreEmptyArrayValuesForEveryItem() throws Exception {
        assertEquals("{\"a\":{\"b\":[]}}", writeArrayItems(true, true, ""));
        assertEquals("{\"a\":{\"b\":[]}}", writeArrayItems(true, true, "", ""));
        assertEquals("{\"a\":{\"b\":[\"x\"]}}", writeArrayItems(true, true, "", "x"));
        assertEquals("{\"a\":{\"b\":[\"x\"]}}", writeArrayItems(true, true, "x", ""));
        assertEquals("{\"a\":{\"b\":[\"x\",\"y\"]}}", writeArrayItems(true, true, "x", "", "y"));
    }

    public void testEmptyArrayValuesAreKeptOtherwise() throws Exception {
        assertEquals("{\"a\":{\"b\":[\"x\",\"\"]}}", writeArrayItems(false, true, "x", ""));
        // the option only applies to elements serialized as arrays
        assertEquals("{\"a\":{\"b\":[\"x\",\"\"]}}", writeArrayItems(true, false, "x", ""));
    }

    public void testIgnoreNullArrayValues() throws Exception {
        Configuration config = new Configuration();
        config.setIgnoreEmptyArrayValues(true);
        // with writeNullAsString (the default), null is written as the string "null"
        assertEquals("{\"a\":{\"b\":[\"x\",\"null\"]}}", writeArrayItems(config, true, "x", "null"));

        config.setWriteNullAsString(false);
        assertEquals("{\"a\":{\"b\":[]}}", writeArrayItems(config, true, "null"));
        assertEquals("{\"a\":{\"b\":[\"x\"]}}", writeArrayItems(config, true, "x", "null"));
        assertEquals("{\"a\":{\"b\":[\"x\",\"y\"]}}", writeArrayItems(config, true, "x", "null", "y"));

        config.setIgnoreEmptyArrayValues(false);
        assertEquals("{\"a\":{\"b\":[\"x\",null]}}", writeArrayItems(config, true, "x", "null"));
    }

    public void testIgnoreEmptyArrayValuesAfterOtherElement() throws Exception {
        Configuration config = new Configuration();
        config.setIgnoreEmptyArrayValues(true);
        StringWriter strWriter = new StringWriter();
        MappedXMLStreamWriter w = new MappedXMLStreamWriter(new MappedNamespaceConvention(config), strWriter);
        w.serializeAsArray("b");
        w.writeStartDocument();
        w.writeStartElement("a");
        w.writeEmptyElement("c");
        w.writeEmptyElement("b");
        w.writeEndElement();
        w.writeEndDocument();
        w.close();
        assertEquals("{\"a\":{\"c\":\"\",\"b\":[]}}", strWriter.toString());
    }

    private String writeArrayItems(boolean ignoreEmpty, boolean serializeAsArray, String... items) throws Exception {
        Configuration config = new Configuration();
        config.setIgnoreEmptyArrayValues(ignoreEmpty);
        return writeArrayItems(config, serializeAsArray, items);
    }

    private String writeArrayItems(Configuration config, boolean serializeAsArray, String... items) throws Exception {
        StringWriter strWriter = new StringWriter();
        MappedXMLStreamWriter w = new MappedXMLStreamWriter(new MappedNamespaceConvention(config), strWriter);
        if (serializeAsArray) {
            w.serializeAsArray("b");
        }
        w.writeStartDocument();
        w.writeStartElement("a");
        for (String item : items) {
            w.writeStartElement("b");
            w.writeCharacters(item);
            w.writeEndElement();
        }
        w.writeEndElement();
        w.writeEndDocument();
        w.close();
        return strWriter.toString();
    }
}
