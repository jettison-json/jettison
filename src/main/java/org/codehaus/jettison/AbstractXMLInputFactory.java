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
package org.codehaus.jettison;

import java.io.*;

import javax.xml.stream.EventFilter;
import javax.xml.stream.Location;
import javax.xml.stream.StreamFilter;
import javax.xml.stream.XMLEventReader;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLReporter;
import javax.xml.stream.XMLResolver;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import javax.xml.stream.util.StreamReaderDelegate;
import javax.xml.stream.util.XMLEventAllocator;
import javax.xml.transform.Source;
import javax.xml.transform.stream.StreamSource;

import org.codehaus.jettison.json.JSONException;
import org.codehaus.jettison.json.JSONTokener;

public abstract class AbstractXMLInputFactory extends XMLInputFactory {

    private final static int INPUT_BUF_SIZE = 1024;

    private int bufSize = INPUT_BUF_SIZE;

    // The limits that aren't set for this factory are left as the tokener has them
    private final static int NOT_SET = -1;

    private int recursionDepthLimit = NOT_SET;

    private int arrayLengthLimit = NOT_SET;

    private int objectKeyLimit = NOT_SET;

    private int numberLengthLimit = NOT_SET;
    
    protected AbstractXMLInputFactory() {
    	
    }
    
    protected AbstractXMLInputFactory(int bufSize) {
    	this.bufSize = bufSize;
    }
    
    public XMLEventReader createFilteredReader(XMLEventReader arg0, EventFilter arg1) throws XMLStreamException {
        // TODO Auto-generated method stub
        return null;
    }

    
    /**
     * Starts at the current event if accepted, otherwise at the first accepted
     * event or the end of the document. {@link XMLStreamReader#next()} stops
     * at END_DOCUMENT even if the filter rejects it.
     * <p>
     * {@link XMLStreamReader#nextTag()} filters the tags returned by the
     * underlying reader. That reader determines how to handle non-tag content
     * and may throw an XMLStreamException before returning another tag.
     * <p>
     * Explicit calls to {@link XMLStreamReader#getElementText()} read the
     * underlying element text even when the filter excludes text events.
     * The underlying reader determines the position after the call.
     * Filtering resumes on the next call to next() or nextTag().
     */
    @Override
    public XMLStreamReader createFilteredReader(XMLStreamReader reader, StreamFilter filter)
            throws XMLStreamException {
        FilteredStreamReader filtered = new FilteredStreamReader(reader, filter);
        if (filtered.getEventType() != XMLStreamReader.END_DOCUMENT && !filter.accept(filtered)) {
            filtered.next();
        }
        return filtered;
    }

    public XMLEventReader createXMLEventReader(InputStream arg0, String encoding) throws XMLStreamException {
        // TODO Auto-generated method stub
        return null;
    }

    
    public XMLEventReader createXMLEventReader(InputStream arg0) throws XMLStreamException {
        // TODO Auto-generated method stub
        return null;
    }

    
    public XMLEventReader createXMLEventReader(Reader arg0) throws XMLStreamException {
        // TODO Auto-generated method stub
        return null;
    }

    
    public XMLEventReader createXMLEventReader(Source arg0) throws XMLStreamException {
        // TODO Auto-generated method stub
        return null;
    }

    
    public XMLEventReader createXMLEventReader(String systemId, InputStream arg1) throws XMLStreamException {
        // TODO Auto-generated method stub
        return null;
    }

    
    public XMLEventReader createXMLEventReader(String systemId, Reader arg1) throws XMLStreamException {
        // TODO Auto-generated method stub
        return null;
    }

    
    public XMLEventReader createXMLEventReader(XMLStreamReader arg0) throws XMLStreamException {
        // TODO Auto-generated method stub
        return null;
    }

    
    public XMLStreamReader createXMLStreamReader(InputStream is) throws XMLStreamException {
        return createXMLStreamReader(is, null);
    }

    public XMLStreamReader createXMLStreamReader(InputStream is, String charset) throws XMLStreamException {
        /* !!! This is not really correct: should (try to) auto-detect
         * encoding, since JSON only allows 3 Unicode-based variants.
         * For now it's ok to default to UTF-8 though.
         */
        if (charset == null) {
            charset = "UTF-8";
        }
        try {
            String doc = readAll(is, charset);
            return createXMLStreamReader(createLimitedJSONTokener(doc));
        } catch (IOException e) {
            throw new XMLStreamException(e);
        }
    }

    /**
     * Create the JSONTokener used to parse a JSON document, whether it was
     * supplied as an InputStream, a Reader or a Source. Subclasses can
     * override this to customize the tokener, for example to set a stricter
     * object key limit. The limits that are set on this factory take
     * precedence over those of the tokener.
     * @param doc The JSON document.
     * @return the JSONTokener.
     */
    protected JSONTokener createNewJSONTokener(String doc) {
    	return new JSONTokener(doc);
    }

    private JSONTokener createLimitedJSONTokener(String doc) {
        JSONTokener tokener = createNewJSONTokener(doc);
        if (recursionDepthLimit != NOT_SET) {
            tokener.setRecursionDepthLimit(recursionDepthLimit);
        }
        if (arrayLengthLimit != NOT_SET) {
            tokener.setArrayLengthLimit(arrayLengthLimit);
        }
        if (objectKeyLimit != NOT_SET) {
            tokener.setObjectKeyLimit(objectKeyLimit);
        }
        if (numberLengthLimit != NOT_SET) {
            tokener.setNumberLengthLimit(numberLengthLimit);
        }
        return tokener;
    }

    /**
     * Set the maximum nesting depth of objects and arrays, for the documents that this factory reads from an InputStream, a
     * Reader or a Source, without changing any other parser in the JVM.
     * @param recursionDepthLimit the recursion depth limit, or 0 for no limit
     * @throws IllegalArgumentException If the limit is negative.
     * @see JSONTokener#setRecursionDepthLimit(int)
     */
    public void setRecursionDepthLimit(int recursionDepthLimit) {
        this.recursionDepthLimit = checkLimit("recursion depth", recursionDepthLimit);
    }

    /**
     * Set the maximum length of an array, for the documents that this factory reads from an InputStream, a
     * Reader or a Source, without changing any other parser in the JVM.
     * @param arrayLengthLimit the array length limit, or 0 for no limit
     * @throws IllegalArgumentException If the limit is negative.
     * @see JSONTokener#setArrayLengthLimit(int)
     */
    public void setArrayLengthLimit(int arrayLengthLimit) {
        this.arrayLengthLimit = checkLimit("array length", arrayLengthLimit);
    }

    /**
     * Set the limit for the number of keys of an object, for the documents that this factory reads from an InputStream, a
     * Reader or a Source, without changing any other parser in the JVM.
     * @param objectKeyLimit the object key limit, or 0 for no limit
     * @throws IllegalArgumentException If the limit is negative.
     * @see JSONTokener#setObjectKeyLimit(int)
     */
    public void setObjectKeyLimit(int objectKeyLimit) {
        this.objectKeyLimit = checkLimit("object key", objectKeyLimit);
    }

    /**
     * Set the maximum length of a number that is parsed as a BigDecimal, for the documents that this factory reads from an InputStream, a
     * Reader or a Source, without changing any other parser in the JVM.
     * @param numberLengthLimit the number length limit, or 0 for no limit
     * @throws IllegalArgumentException If the limit is negative.
     * @see JSONTokener#setNumberLengthLimit(int)
     */
    public void setNumberLengthLimit(int numberLengthLimit) {
        this.numberLengthLimit = checkLimit("number length", numberLengthLimit);
    }

    private static int checkLimit(String name, int limit) {
        if (limit < 0) {
            throw new IllegalArgumentException("The " + name + " limit can't be negative: " + limit);
        }
        return limit;
    }

    /**
     * This helper method tries to read and decode input efficiently
     * into a result String.
     */
    private String readAll(InputStream in, String encoding)
        throws IOException
    {
        final byte[] buffer = new byte[bufSize];
        ByteArrayOutputStream bos = null;
        while (true) {
            int count = in.read(buffer);
            if (count < 0) { // EOF
                break;
            }
            /* Let's create buffer lazily, to be able to create something
             * that's not too small (many resizes) or too big (slower
             * to allocate): mostly to speed up handling of tiny docs.
             */
            if (bos == null) {
                int cap;
                if (count < 64) {
                    cap = 64;
                } else if (count == bufSize) {
                    // Let's assume there's more coming, not just this chunk
                    cap = bufSize * 4;
                } else {
                    cap = count;
                }
                bos = new ByteArrayOutputStream(cap);
            }
            bos.write(buffer, 0, count);
        }
        return (bos == null) ? "" : bos.toString(encoding);
    }
    
    public abstract XMLStreamReader createXMLStreamReader(JSONTokener tokener) throws XMLStreamException;

    public XMLStreamReader createXMLStreamReader(Reader reader) throws XMLStreamException {
        try {
            return createXMLStreamReader(createLimitedJSONTokener(readAll(reader)));
        } catch (IOException e) {
            throw new XMLStreamException(e);
        }
    }

    private String readAll(Reader r)
        throws IOException
    {
        // Let's see if it's a small doc, can read it all in a single buffer
        char[] buf = new char[bufSize];
        int len = 0;

        do {
            int count = r.read(buf, len, buf.length-len);
            if (count < 0) { // Got it all
                return (len == 0) ? "" : new String(buf, 0, len);
            }
            len += count;
        } while (len < buf.length);

        /* Filled the read buffer, need to coalesce. Let's assume there'll
         * be a bit more data coming
         */
        CharArrayWriter wrt = new CharArrayWriter(bufSize * 4);
        wrt.write(buf, 0, len);

        while ((len = r.read(buf)) != -1) {
            wrt.write(buf, 0, len);
        }
        return wrt.toString();
    }
    
    public XMLStreamReader createXMLStreamReader(Source src) throws XMLStreamException
    {
        // Can only support simplest of sources:
        if (src instanceof StreamSource) {
            StreamSource ss = (StreamSource) src;
            InputStream in = ss.getInputStream();
            String systemId = ss.getSystemId();
            if (in != null) {
                if (systemId != null) {
                    return createXMLStreamReader(systemId, in);
                }
                return createXMLStreamReader(in);
            }
            Reader r = ss.getReader();
            if (r != null) {
                if (systemId != null) {
                    return createXMLStreamReader(systemId, r);
                }
                return createXMLStreamReader(r);
            }
            throw new UnsupportedOperationException("Only those javax.xml.transform.stream.StreamSource instances supported that have an InputStream or Reader");
        }
        throw new UnsupportedOperationException("Only javax.xml.transform.stream.StreamSource type supported");
    }

    
    @Override
    public XMLStreamReader createXMLStreamReader(String systemId, InputStream in) throws XMLStreamException {
        return withSystemId(systemId, () -> createXMLStreamReader(in, null));
    }

    @Override
    public XMLStreamReader createXMLStreamReader(String systemId, Reader reader) throws XMLStreamException {
        return withSystemId(systemId, () -> createXMLStreamReader(reader));
    }

    private interface ReaderCreation {
        XMLStreamReader create() throws XMLStreamException;
    }

    // The ID is per-document metadata. Never open it or store it on the shared factory.
    private static XMLStreamReader withSystemId(String systemId, ReaderCreation creation) throws XMLStreamException {
        if (systemId == null) {
            return creation.create();
        }
        try {
            XMLStreamReader reader = creation.create();
            if (reader instanceof AbstractXMLStreamReader) {
                ((AbstractXMLStreamReader) reader).setSystemId(systemId);
            }
            return reader;
        } catch (XMLStreamException ex) {
            // JSON is parsed before the reader exists. BadgerFish has no Location at this point.
            if (!(ex.getNestedException() instanceof JSONException)) {
                throw ex;
            }
            JSONException error = (JSONException) ex.getNestedException();
            if (error.getColumn() == -1) {
                // The error has no position, e.g. if the recursion depth limit was reached
                throw ex;
            }
            Location location = AbstractXMLStreamReader.createLocation(systemId, error.getLine(), error.getColumn());
            XMLStreamException located = new XMLStreamException(error.getMessage(), location, error);
            // Older JDKs set only the nested exception in the location constructor.
            if (located.getCause() == null) {
                located.initCause(error);
            }
            throw located;
        }
    }

    public XMLEventAllocator getEventAllocator() {
        // TODO Auto-generated method stub
        return null;
    }

    
    public Object getProperty(String arg0) throws IllegalArgumentException {
        // TODO: should gracefully handle standard properties
        throw new IllegalArgumentException();
    }

    
    public XMLReporter getXMLReporter() {
        return null;
    }

    
    public XMLResolver getXMLResolver() {
        return null;
    }

    
    public boolean isPropertySupported(String arg0) {
        return false;
    }

    
    public void setEventAllocator(XMLEventAllocator arg0) {
        // TODO Auto-generated method stub
        
    }

    
    public void setProperty(String arg0, Object arg1) throws IllegalArgumentException {
        // TODO: should gracefully handle standard properties
        throw new IllegalArgumentException();
    }

    
    public void setXMLReporter(XMLReporter arg0) {
        // TODO Auto-generated method stub
        
    }

    
    public void setXMLResolver(XMLResolver arg0) {
        // TODO Auto-generated method stub
        
    }

    private static final class FilteredStreamReader extends StreamReaderDelegate {
        private final StreamFilter filter;

        FilteredStreamReader(XMLStreamReader reader, StreamFilter filter) {
            super(reader);
            this.filter = filter;
        }

        @Override
        public int next() throws XMLStreamException {
            int event = super.next();
            // Both Jettison readers can return END_DOCUMENT repeatedly.
            while (event != END_DOCUMENT && !filter.accept(this)) {
                event = super.next();
            }
            return event;
        }

        @Override
        public int nextTag() throws XMLStreamException {
            int tag = super.nextTag();
            while (!filter.accept(this)) {
                tag = super.nextTag();
            }
            return tag;
        }
    }
}
