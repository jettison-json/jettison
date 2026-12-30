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

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.xml.XMLConstants;
import javax.xml.namespace.NamespaceContext;
import javax.xml.namespace.QName;
import javax.xml.stream.XMLStreamException;

import org.codehaus.jettison.Convention;
import org.codehaus.jettison.Node;
import org.codehaus.jettison.json.JSONArray;
import org.codehaus.jettison.json.JSONException;
import org.codehaus.jettison.json.JSONObject;

/**
 * 
 *
 */
public class MappedNamespaceConvention implements Convention, NamespaceContext {
	private static final String DOT_NAMESPACE_SEP = ".";
	private static final String XMLNS = "xmlns";
	private static final String XMLNS_PREFIX = XMLNS + ":";
    private Map<Object, Object> xnsToJns = new HashMap<Object, Object>();
    private Map<String, Object> jnsToXns = new HashMap<String, Object>();
    private List<?> attributesAsElements;
    private List<?> ignoredElements;
    private boolean supressAtAttributes;
    private boolean ignoreNamespaces;
    private String attributeKey = "@";
    private TypeConverter typeConverter;
    private Set<?> primitiveArrayKeys;
    private boolean dropRootElement;
    private boolean writeNullAsString = true;
    private boolean rootElementArrayWrapper = true;
    private boolean ignoreEmptyArrayValues;
    private boolean readNullAsString;
    private boolean standardGetElementText;
    private boolean escapeForwardSlashAlways;
    private String jsonNamespaceSeparator;
    public MappedNamespaceConvention() {
        super();
        typeConverter = Configuration.newDefaultConverterInstance();
    }
    public MappedNamespaceConvention(Configuration config) {
        super();
        this.xnsToJns = config.getXmlToJsonNamespaces();
        this.attributesAsElements = config.getAttributesAsElements();
        this.supressAtAttributes = config.isSupressAtAttributes();
        this.ignoreNamespaces = config.isIgnoreNamespaces();
        this.dropRootElement = config.isDropRootElement();
        this.rootElementArrayWrapper = config.isRootElementArrayWrapper();
        this.attributeKey = config.getAttributeKey();
        this.primitiveArrayKeys = config.getPrimitiveArrayKeys();
        this.ignoredElements = config.getIgnoredElements();
        this.ignoreEmptyArrayValues = config.isIgnoreEmptyArrayValues();
        this.escapeForwardSlashAlways = config.isEscapeForwardSlashAlways();
        this.jsonNamespaceSeparator = config.getJsonNamespaceSeparator();
        for (Iterator<Map.Entry<Object, Object>> itr = xnsToJns.entrySet().iterator(); itr.hasNext();) {
            Map.Entry<?, ?> entry = itr.next();
            jnsToXns.put((String)entry.getValue(), entry.getKey());
        }

        this.readNullAsString = config.isReadNullAsString();
        this.standardGetElementText = config.isStandardGetElementText();
        this.writeNullAsString = config.isWriteNullAsString();
        typeConverter = config.getTypeConverter();
        if (!writeNullAsString && typeConverter != null) {
        	typeConverter = new NullStringConverter(typeConverter);
        }
    }

    /* (non-Javadoc)
     * @see org.codehaus.xson.mapped.Convention#processNamespaces(org.codehaus.xson.Node, org.json.JSONObject)
     */
    public void processAttributesAndNamespaces( Node n, JSONObject object )
        throws JSONException, XMLStreamException {

        // Read in the namespace declarations first, so that the prefixes of the
        // attributes can be resolved regardless of the order of the keys
        readNamespaces( n, object );

        // Read in the attributes, and stop when there are no more
        for (Iterator<?> itr = object.keys(); itr.hasNext();) {
            String key = (String) itr.next();
            String k = stripSupressedAttributeKey( key );

            if ( k.startsWith( attributeKey ) ) {
                Object o = object.opt( k );
                //                String value = object.optString( k );
                k = k.substring( attributeKey.length() );
                if ( k.equals( XMLNS ) ) {
                    // With the 1.0 release, the default behavior was to treat an @xmlns
                    // JSON field name (without a namespace prefix), as the attribute for
                    // the default namespace URI. During JSON->XML serialization, this
                    // default behavior resulted in an xmlns (without a namespace prefix)
                    // attribute appearing on the applicable element, with the default
                    // namespace uri as it's value.
                    //
                    // The code refactoring in this processAttributesAndNamespaces
                    // method back in the 2.0 release, no longer assigns the default
                    // namespace URI to the xmlns (without a namespace prefix) during JSON->XML
                    // serialization, which in some cases is causing unmarshaling issues.
                    // Putting in the following conditional check, restores the previous
                    // default behavior, without breaking anything added during the earlier
                    // refactoring exercise.
                    if (o instanceof String) {
                        String uri = o.toString();
                        QName name = Node.createAttributeName( XMLConstants.NULL_NS_URI, k );
                        n.setAttribute(name, uri);
                    }
                }
                else if ( declaredPrefix( k, o ) == null ) {
                    String strValue = o == null ? null : o.toString();
                    QName name = attributeName( k, n );
                    if ( n.getAttributes().containsKey( name ) ) {
                        // two keys naming one attribute, such as the keys of two
                        // prefixes bound to the same namespace: XML has no document
                        // with both, and keeping the last of them would drop the
                        // other without saying so
                        throw new XMLStreamException( "Duplicate attribute '" + name + "'" );
                    }
                    n.setAttribute( name, strValue );
                }
                // don't modify the JSON object, which belongs to the caller
                n.skipKey(key);
            }
            else {
                // set namespace if one is specified on this attribute.
                int dot = k.lastIndexOf( getNamespaceSeparator() );
                if ( dot != -1 ) {
                    String jns = k.substring( 0, dot );
                    String xns = getNamespaceURI( jns );
                    n.setNamespace( "", xns );
                }
            }
        }
    }

    /**
     * Read the namespaces an element declares: the prefix to URI object of an
     * "@xmlns" key, and the URI an "@xmlns:p" key gives for the prefix p. Both
     * are read before the attributes, so that the prefix of an attribute key
     * resolves whichever order the keys are in. A URI is read as text, as the
     * value of an attribute is, so a key bound to a number or to a structure
     * declares the text of it. If both an "@xmlns" object and an "@xmlns:p" key
     * bind the prefix p, the last of the two keys read wins, as two keys
     * binding it in one "@xmlns" object do.
     * @param n The node of the element.
     * @param object The JSON object the element is read from.
     * @throws JSONException If a key of the object cannot be read.
     */
    private void readNamespaces( Node n, JSONObject object ) throws JSONException {

        for (Iterator<?> itr = object.keys(); itr.hasNext();) {
            String k = stripSupressedAttributeKey( (String) itr.next() );

            if ( !k.startsWith( attributeKey ) ) {
                continue;
            }
            Object o = object.opt( k );
            k = k.substring( attributeKey.length() );

            if ( k.equals( XMLNS ) ) {
                // if its a string its a default namespace
                if ( o instanceof JSONObject ) {
                    JSONObject jo = (JSONObject) o;
                    for (Iterator<?> pitr = jo.keys(); pitr.hasNext();) {
                        // set namespace if one is specified on this attribute.
                        String prefix = (String) pitr.next();
                        String uri = jo.getString( prefix );

                        //                            if ( prefix.equals( "$" ) ) {
                        //                                prefix = "";
                        //                            }

                        n.setNamespace( prefix, uri );
                    }
                }
            }
            else {
                String prefix = declaredPrefix( k, o );
                if ( prefix != null ) {
                    n.setNamespace( prefix, o.toString() );
                }
            }
        }
    }

    /**
     * A key of the JSON object of an element with the attribute key stripped
     * from it if attribute keys are suppressed, so that a key naming an
     * attribute of the element starts with the attribute key and the name
     * follows it. Both passes over the keys go through this, so that they take
     * the same keys as attributes.
     * @param key A key of the JSON object of the element.
     * @return the key to read.
     */
    private String stripSupressedAttributeKey( String key ) {

        if ( this.supressAtAttributes && key.startsWith( attributeKey ) ) {
            return key.substring( attributeKey.length() );
        }
        return key;
    }

    /**
     * The prefix an "@xmlns:p" key declares, or null if the key declares none.
     * The key stands for an xmlns:p attribute of the element, which declares a
     * prefix rather than naming an attribute, so reading it as an attribute
     * would put a declaration in the output of a consumer that the reader never
     * reported. A prefix no document may declare, which is one holding a colon,
     * "xmlns", or "xml" bound to anything but the XML namespace, is read as it
     * was: there is no declaration to report for it, and an attribute of that
     * name can only produce XML that doesn't parse.
     * @param name The name from the key.
     * @param value The value of the key.
     * @return the prefix, or null.
     */
    private static String declaredPrefix( String name, Object value ) {

        if ( value == null || !name.startsWith( XMLNS_PREFIX ) ) {
            return null;
        }
        String prefix = name.substring( XMLNS_PREFIX.length() );
        if ( prefix.length() == 0 || prefix.indexOf( ':' ) != -1 || XMLNS.equals( prefix ) ) {
            return null;
        }
        if ( XMLConstants.XML_NS_PREFIX.equals( prefix )
            && !XMLConstants.XML_NS_URI.equals( value.toString() ) ) {
            return null;
        }
        return prefix;
    }

    /**
     * The name of an attribute read from a key. A colon in the key stands for a
     * namespace prefix, as it does in the XML the key is read as, so the name is
     * in the namespace the prefix is bound to on the element, whether or not the
     * key also holds the namespace separator. A key holding no prefix that is
     * bound goes through the namespace map if it holds the separator, as it did.
     * @param name The name from the key.
     * @param n The node of the element.
     * @return the name of the attribute.
     */
    private QName attributeName( String name, Node n ) {

        QName prefixed = prefixedAttributeName( name, n );
        if ( prefixed != null ) {
            return prefixed;
        }
        // note that a non-prefixed attribute name implies NO namespace,
        // i.e. as opposed to the in-scope default namespace
        if ( name.contains( getNamespaceSeparator() ) ) {
            return createQName( name, n );
        }
        return Node.createAttributeName( XMLConstants.NULL_NS_URI, name );
    }

    /**
     * The name a prefixed attribute key holds, or null if the key holds no
     * prefix bound to a namespace on the element. The prefix is the part before
     * the one colon of the key: a key holding two colons names nothing XML can
     * write, as a key holding an unbound prefix doesn't, so it is left as it
     * was. The "xml" prefix is bound to the XML namespace wherever it isn't
     * declared, as a document always binds it.
     * @param name The name from the key.
     * @param n The node of the element.
     * @return the name of the attribute, or null.
     */
    private static QName prefixedAttributeName( String name, Node n ) {

        int colon = name.indexOf( ':' );
        if ( colon <= 0 || name.indexOf( ':', colon + 1 ) != -1 ) {
            return null;
        }
        String prefix = name.substring( 0, colon );
        String uri = XMLConstants.XML_NS_PREFIX.equals( prefix )
            ? XMLConstants.XML_NS_URI : n.getNamespaceURI( prefix );
        if ( uri == null || uri.length() == 0 ) {
            return null;
        }
        return new QName( uri, name.substring( colon + 1 ), prefix );
    }

    /*
     * (non-Javadoc)
     * @see javax.xml.namespace.NamespaceContext#getNamespaceURI(java.lang.String)
     */
    public String getNamespaceURI( String prefix ) {

        if ( ignoreNamespaces ) {
            return "";
        }
        else {
            return (String) jnsToXns.get( prefix );
        }
    }

    /*
     * (non-Javadoc)
     * @see javax.xml.namespace.NamespaceContext#getPrefix(java.lang.String)
     */
    public String getPrefix( String namespaceURI ) {

        if ( ignoreNamespaces ) {
            return "";
        }
        else {
            return (String) xnsToJns.get( namespaceURI );
        }
    }

    public Iterator<String> getPrefixes( String namespaceURI ) {

        if ( ignoreNamespaces ) {
            return Collections.<String>emptySet().iterator();
        }
        List<String> prefixes = new ArrayList<String>();
        for (Map.Entry<String, Object> entry : jnsToXns.entrySet()) {
            if (entry.getValue() != null && entry.getValue().equals(namespaceURI)) {
                prefixes.add(entry.getKey());
            }
        }
        return Collections.unmodifiableList(prefixes).iterator();
    }

    public QName createQName( String rootName, Node node ) {

        return createQName( rootName );
    }

    @SuppressWarnings("unused")
    private void readAttribute( Node n, String k, JSONArray array ) throws JSONException {

        for (int i = 0; i < array.length(); i++) {
            readAttribute( n, k, array.getString( i ) );
        }
    }

    private void readAttribute( Node n, String name, String value ) throws JSONException {

        QName qname = createQName( name );
        n.setAttribute( qname, value );
    }

    private QName createQName( String name ) {

    	String nsSeparator = getNamespaceSeparator();
        int dot = name.lastIndexOf( nsSeparator );
        QName qname = null;
        String local = name;

        if ( dot == -1 ) {
            dot = 0;
        }
        else {
            local = local.substring( dot + nsSeparator.length() );
        }

        String jns = name.substring( 0, dot );
        String xns = (String) getNamespaceURI( jns );

        if ( xns == null ) {
            qname = new QName( name );
        }
        else {
            qname = new QName( xns, local );
        }

        return qname;
    }

    public String createAttributeKey( String p, String ns, String local ) {

        StringBuilder builder = new StringBuilder();
        if ( !this.supressAtAttributes ) {
            builder.append( attributeKey );
        }
        String jns = getJSONNamespace(p, ns);
        //        String jns = getPrefix(ns);
        if ( jns != null && jns.length() != 0 ) {
            builder.append( jns ).append( getNamespaceSeparator() );
        }
        return builder.append( local ).toString();
    }

    private String getJSONNamespace(String providedPrefix, String ns ) {

        if ( ns == null || ns.length() == 0 || ignoreNamespaces )
            return "";

        String jns = (String) xnsToJns.get( ns );
        if (jns == null && providedPrefix != null && providedPrefix.length() > 0) {
        	jns = providedPrefix;
        }
        if ( jns == null ) {
            throw new UnmappedNamespaceException( ns );
        }
        return jns;
    }

    /**
     * Thrown by createKey and createAttributeKey when a namespace is not in
     * the namespace map and no prefix was passed for it. It is an
     * IllegalStateException, as before, so that callers of the convention
     * see no change; the Mapped writer catches this type alone, so that any
     * other IllegalStateException isn't reported as an unmapped namespace.
     */
    static final class UnmappedNamespaceException extends IllegalStateException {
        private static final long serialVersionUID = 1L;

        UnmappedNamespaceException( String ns ) {
            super( "Invalid JSON namespace: " + ns );
        }
    }

    public String createKey( String p, String ns, String local ) {

        String jns = getJSONNamespace(p, ns);
        //        String jns = getPrefix(ns);
        if ( jns == null || jns.length() == 0 ) {
            // the key is the local name: use it, rather than a copy of it, so
            // that its hash code needn't be found again as a key of the object
            // (a null name gives "null", as appending it did)
            return local != null ? local : "null";
        }
        return new StringBuilder().append( jns ).append( getNamespaceSeparator() )
            .append( local ).toString();
    }

    public boolean isElement( String p, String ns, String local ) {

        if ( attributesAsElements == null )
            return false;

        for (Iterator<?> itr = attributesAsElements.iterator(); itr.hasNext();) {
            QName q = (QName) itr.next();

            if ( q.getNamespaceURI().equals( ns ) && q.getLocalPart().equals( local ) ) {
                return true;
            }
        }
        return false;
    }

    public Object convertToJSONPrimitive( String text ) {

        return typeConverter.convertToJSONPrimitive( text );
    }

    public Set<?> getPrimitiveArrayKeys() {
		return primitiveArrayKeys;
	}
	public boolean isDropRootElement() {
		return dropRootElement;
	}
	public boolean isRootElementArrayWrapper() {
	    return rootElementArrayWrapper;
	}
	public List<?> getIgnoredElements() {
            return ignoredElements;
        }
        public boolean isWriteNullAsString() {
		return writeNullAsString;
	}
	public boolean isReadNullAsString() {
		return readNullAsString;
	}
	public boolean isStandardGetElementText() {
		return standardGetElementText;
	}
    
	public boolean isIgnoreEmptyArrayValues() {
		return ignoreEmptyArrayValues;
	}
	

	public boolean isEscapeForwardSlashAlways() {
		return escapeForwardSlashAlways;
	}
	public void setEscapeForwardSlashAlways(boolean escapeForwardSlash) {
		this.escapeForwardSlashAlways = escapeForwardSlash;
	}


	public String getNamespaceSeparator() {
		return jsonNamespaceSeparator == null ? DOT_NAMESPACE_SEP : jsonNamespaceSeparator;
	}
	
	private static class NullStringConverter implements TypeConverter {
		private static final String NULL_STRING = "null";
        private TypeConverter converter;
		
		public NullStringConverter(TypeConverter converter) {
			this.converter = converter;
		}
		public Object convertToJSONPrimitive(String text) {
			if (text != null && NULL_STRING.equals(text)) {
				return null;
			}
			return converter.convertToJSONPrimitive(text);
		} 
		
	}
}
