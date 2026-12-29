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

import java.io.IOException;
import java.io.Writer;
import java.util.Stack;

import javax.xml.namespace.NamespaceContext;
import javax.xml.stream.XMLStreamException;

import org.codehaus.jettison.AbstractXMLStreamWriter;
import org.codehaus.jettison.json.JSONArray;
import org.codehaus.jettison.json.JSONException;
import org.codehaus.jettison.json.JSONObject;

public class MappedXMLStreamWriter extends AbstractXMLStreamWriter {
	private static final String MIXED_CONTENT_VALUE_KEY = "$";
	private MappedNamespaceConvention convention;
	protected Writer writer;
	private NamespaceContext namespaceContext;
	/**
	 * What key is used for text content, when an element has both text and
	 * other content?
	 */
	private String valueKey = MIXED_CONTENT_VALUE_KEY;
	/** Stack of open elements. */
	private Stack<JSONProperty> stack = new Stack<JSONProperty>();
	/** Element currently being processed. */
	private JSONProperty current;

	/**
	 * JSON property currently being constructed. For efficiency, this is
	 * concretely represented as either a property with a String value or an
	 * Object value.
	 */
	private abstract class JSONProperty {
		private String key;
		// The property of the parent element, to build the tree key from
		private JSONProperty parent;
		// The tree key, kept only when slash-separated array keys are configured,
		// as keeping it for each open element takes memory quadratic in the depth
		String treeKey;
		public JSONProperty(String key, JSONProperty parent) {
			this.key = key;
			this.parent = parent;
		}
		/** Get the key of the property. */
		public String getKey() {
			return key;
		}
		public JSONProperty getParent() {
			return parent;
		}
		/**
		 * Get the keys of the property and its ancestors, separated by '/',
		 * e.g. "root/child", omitting the null key of the document property.
		 */
		public String getTreeKey() {
			return treeKey != null ? treeKey : parent == null ? key : buildTreeKey();
		}
		// kept out of getTreeKey(), which is called for every element
		private String buildTreeKey() {
			// the keys from this property up to the document property, which
			// has a null key and no parent
			int length = -1;
			for (JSONProperty p = this; p != null && !p.isDocument(); p = p.parent) {
				length += String.valueOf(p.key).length() + 1;
			}
			if (length < 0) {
				return null;
			}
			char[] treeKey = new char[length];
			int end = length;
			for (JSONProperty p = this; p != null && !p.isDocument(); p = p.parent) {
				String k = String.valueOf(p.key);
				end -= k.length();
				k.getChars(0, k.length(), treeKey, end);
				if (end > 0) {
					treeKey[--end] = '/';
				}
			}
			return new String(treeKey);
		}
		/** Keep the tree key, for the tree keys of child elements. */
		void keepTreeKey() {
			String parentTreeKey = parent == null ? null : parent.getTreeKey();
			treeKey = parentTreeKey == null ? key : parentTreeKey + "/" + key;
		}
		private boolean isDocument() {
			return key == null && parent == null;
		}
		/** Get the value of the property */
		public abstract Object getValue();
		/** Add text */
		public abstract void addText(String text);
		/** Return a new property object with this property added */
		public abstract JSONPropertyObject withProperty(JSONProperty property, boolean add);
		public JSONPropertyObject withProperty(JSONProperty property) {
			return withProperty(property, true);
		}
	}

	/**
	 * Property with a String value.
	 */
	private final class JSONPropertyString extends JSONProperty {
		private StringBuilder object = new StringBuilder();
		public JSONPropertyString(String key, JSONProperty parent) {
			super(key, parent);
		}
		public Object getValue() {
			return object.toString();
		}
		public void addText(String text) {
			object.append(text);
		}
		public JSONPropertyObject withProperty(JSONProperty property, boolean add) {
			// Duplicate some code from JSONPropertyObject
			// because we can do things with fewer checks, and
			// therefore more efficiently.
			JSONObject jo = new JSONObject(false,
					                       convention.getIgnoredElements(),
					                       convention.isWriteNullAsString(),
					                       convention.isEscapeForwardSlashAlways());
			try {
				// only add the text property if it's non-empty, and if text
				// is to be written at all (it isn't if the value key is null)
				String strValue = getValue().toString();
				if (MIXED_CONTENT_VALUE_KEY == valueKey) {
					strValue = strValue.trim();
				}
				if (valueKey != null && strValue.length() > 0) {
					jo.put(valueKey, strValue);
				}
				
				Object value = property.getValue();
				boolean emptyString = value instanceof String && ((String)value).isEmpty();
				if (value instanceof String && !emptyString) {
				    value = convention.convertToJSONPrimitive((String)value);
				}
				if (getSerializedAsArrays().contains(getPropertyArrayKey(property))) {
				    JSONArray values = new JSONArray();
				    if (!convention.isIgnoreEmptyArrayValues() 
				    		|| (!emptyString && value != null)) {
				    	values.put(value);
				    }
					value = values;
				    
				}
				jo.put(property.getKey(), value);
			} catch (JSONException e) {
				// Impossible by construction
				throw new AssertionError(e);				
			}
			JSONPropertyObject result = new JSONPropertyObject(getKey(), getParent(), jo);
			result.treeKey = treeKey;
			return result;
		}
	}

	/**
	 * Property with a JSONObject value.
	 */
	private final class JSONPropertyObject extends JSONProperty {
	    private JSONObject object;
	    // The text of the value key, to append further text to. Putting the
	    // whole text in the object for each piece of text took time quadratic
	    // in the number of pieces, so it's put when the object is next used,
	    // if the object still has the text that was last put. The builder is
	    // only made for a third piece of text, as most text has fewer.
	    private StringBuilder text;
	    private String textKey;
	    private String textPut;
	    private boolean textPending;
	    private boolean textAppended;
	    public JSONPropertyObject(String key, JSONProperty parent, JSONObject object) {
	        super(key, parent);
	        this.object = object;
	    }
	    public Object getValue() {
	        putPendingText();
	        return object;
	    }
	    public void addText(String text) {
	    	if (MIXED_CONTENT_VALUE_KEY == valueKey) {
	    		text = text.trim();
	    		if (text.length() == 0) {
	    			return;
	    		}
	    	}
	    	if (valueKey == null) {
	    		// no text is written
	    		return;
	    	}
	    	if (textPut != null && valueKey.equals(textKey) && object.opt(valueKey) == textPut) {
	    		if (this.text == null && !textAppended) {
	    			// a second piece of text, put as before
	    			textAppended = true;
	    			putText(textPut + text);
	    			return;
	    		}
	    		if (this.text == null) {
	    			this.text = new StringBuilder(textPut.length() + text.length() + 16).append(textPut);
	    		}
	    		this.text.append(text);
	    		textPending = true;
	    		return;
	    	}
	    	putPendingText();
	        try {
	            text = object.getString(valueKey) + text;
	        } catch (JSONException e) {
	            // no existing text, that's fine
	        }
	        textKey = valueKey;
	        textAppended = false;
	        putText(text);
	    }
	    private void putText(String text) {
	        try {
	        	object.put(textKey, text);
	        } catch (JSONException e) {
	            // Impossible by construction
	            throw new AssertionError(e);
	        }
	        this.text = null;
	        textPut = text;
	        textPending = false;
	    }
	    private void putPendingText() {
	    	if (textPending) {
	    		StringBuilder pending = text;
	    		putText(pending.toString());
	    		// keep appending to the builder
	    		text = pending;
	    	}
	    }
	    public JSONPropertyObject withProperty(JSONProperty property, boolean add) {
	        if (textPending && property.getKey() != null && property.getKey().equals(textKey)) {
	            // the property is added to the text
	            putPendingText();
	        }
	        Object value = property.getValue();
	        if(value instanceof String && !((String)value).isEmpty()) {
	            value = convention.convertToJSONPrimitive((String)value);
	        }
	        Object old = object.opt(property.getKey());
	        try {
	            // A null value is stored as null when writeNullAsString is false,
	            // so a null from opt() doesn't mean there's no property: check
	            // has() then, which spares the lookup for a repeated element
	            if(old != null || object.has(property.getKey())) {
	                JSONArray values;
	                // Convert an existing property to an array
	                // and append to the array
	                if (old instanceof JSONArray) {
	                    values = (JSONArray)old;
	                } else {
	                    values = new JSONArray();
	                    values.put(old);
	                }
	                if (!isIgnoredArrayValue(property, value)) {
	                    values.put(value);
	                }

	                object.put(property.getKey(), values);
	            } else if(getSerializedAsArrays().contains(getPropertyArrayKey(property))) {
	                JSONArray values = new JSONArray();
	                boolean emptyString = value instanceof String && ((String)value).isEmpty();
	                if (!convention.isIgnoreEmptyArrayValues()  
				    		|| (!emptyString && value != null)) {
				    	values.put(value);
				    }
	                object.put(property.getKey(), values);
	            } else {
	                // Add the property directly.
	                object.put(property.getKey(), value);
	            }
	        } catch (JSONException e) {
	            // TODO Auto-generated catch block
	            e.printStackTrace();
	        }
                return this;
	    }
	    private boolean isIgnoredArrayValue(JSONProperty property, Object value) {
	        return convention.isIgnoreEmptyArrayValues()
	            && (value == null || "".equals(value))
	            && getSerializedAsArrays().contains(getPropertyArrayKey(property));
	    }
	}
	
	public MappedXMLStreamWriter(MappedNamespaceConvention convention, Writer writer) {
		super();
		this.convention = convention;
		this.writer = writer;
		this.namespaceContext = convention;
	}

	private String getPropertyArrayKey(JSONProperty property) {
		return isArrayKeysWithSlashAvailable()  ? property.getTreeKey() : property.getKey(); 
	}
	
	public NamespaceContext getNamespaceContext() {
		return namespaceContext;
	}

	public void setNamespaceContext(NamespaceContext context)
			throws XMLStreamException {
		this.namespaceContext = context;
	}

	public String getTextKey() {
		return valueKey;
	}

	public void setValueKey(String valueKey) {
		this.valueKey = valueKey;
	}

	public void writeStartDocument() throws XMLStreamException {
		// The document is an object with one property -- the root element
		current = new JSONPropertyObject(null, 
				                         null,
		    new JSONObject(convention.isDropRootElement(), 
		    		       convention.getIgnoredElements(),
		    		       convention.isWriteNullAsString(),
		    		       convention.isEscapeForwardSlashAlways()));
		stack.clear();
	}
	
	public void writeStartElement(String prefix, String local, String ns) throws XMLStreamException {
		// find the key first, so that a rejected call leaves the writer as it was
		String key;
		try {
			key = convention.createKey(prefix, ns, local);
		} catch (MappedNamespaceConvention.UnmappedNamespaceException e) {
			throw noJSONPrefix(ns, e);
		}
		if (current == null) {
			this.writeStartDocument();
		}
		stack.push(current);
		current = new JSONPropertyString(key, current);
		if (isArrayKeysWithSlashAvailable()) {
			current.keepTreeKey();
		}
	}
	
	public void writeAttribute(String prefix, String ns, String local, String value) throws XMLStreamException {
		String key;
		try {
			key = convention.isElement(prefix, ns, local)
				? convention.createKey(prefix, ns, local)
				: convention.createAttributeKey(prefix, ns, local);
		} catch (MappedNamespaceConvention.UnmappedNamespaceException e) {
			throw noJSONPrefix(ns, e);
		}
		JSONPropertyString prop = new JSONPropertyString(key, null);
		prop.addText(value);
		current = current.withProperty(prop, false);
	}

	/**
	 * Build the XMLStreamException thrown when a namespace is not in the
	 * configured namespace map and no prefix was passed for it.
	 */
	private XMLStreamException noJSONPrefix(String ns,
			MappedNamespaceConvention.UnmappedNamespaceException e) {
		return new XMLStreamException("No JSON prefix for namespace " + ns
			+ ": add it to the Configuration's namespace map", e);
	}

	public void writeAttribute(String ns, String local, String value) throws XMLStreamException {
		writeAttribute(null, ns, local, value);
	}

	public void writeAttribute(String local, String value) throws XMLStreamException {
		writeAttribute(null, local, value);
	}

	public void writeCharacters(String text) throws XMLStreamException {
	    current.addText(text);
	}
	
	public void writeEndElement() throws XMLStreamException {
		if (stack.isEmpty()) throw new XMLStreamException("Too many closing tags.");
		current = stack.pop().withProperty(current);
	}

	public void writeEndDocument() throws XMLStreamException {
		if (!stack.isEmpty()) throw new XMLStreamException("Missing some closing tags.");
		// We know the root is a JSONPropertyObject so this cast is safe
		writeJSONObject((JSONObject)current.getValue());
		try {
			writer.flush();
		} catch (IOException e) {
			throw new XMLStreamException(e);
		}
	}
	
	/**
	 * For clients who want to modify the output object before writing to override.
     * @param root root
     * @throws XMLStreamException XMLStreamException
	 */
	protected void writeJSONObject(JSONObject root) throws XMLStreamException {
		try {
			if (root == null) writer.write("null");
			else root.write(writer);
		} catch (JSONException e) {
			throw new XMLStreamException(e);
		} catch (IOException e) {
			throw new XMLStreamException(e);
		}
	}

	//////////////////////////////////////////////////////////////////////////////////////////
	// The following methods are supplied only to satisfy the interface

	public void close() throws XMLStreamException {
		// TODO Auto-generated method stub

	}

	public void flush() throws XMLStreamException {
		// TODO Auto-generated method stub

	}

	public String getPrefix(String arg0) throws XMLStreamException {
		// TODO Auto-generated method stub
		return null;
	}

	public Object getProperty(String arg0) throws IllegalArgumentException {
		// TODO Auto-generated method stub
		return null;
	}

	public void setDefaultNamespace(String arg0) throws XMLStreamException {
		// TODO Auto-generated method stub

	}

	public void setPrefix(String arg0, String arg1) throws XMLStreamException {
		// TODO Auto-generated method stub

	}

	public void writeDefaultNamespace(String arg0) throws XMLStreamException {
		// TODO Auto-generated method stub

	}

	public void writeEntityRef(String arg0) throws XMLStreamException {
		// TODO Auto-generated method stub

	}

	public void writeNamespace(String arg0, String arg1) throws XMLStreamException {
		// TODO Auto-generated method stub

	}

	public void writeProcessingInstruction(String arg0) throws XMLStreamException {
		// TODO Auto-generated method stub

	}

	public void writeProcessingInstruction(String arg0, String arg1) throws XMLStreamException {
		// TODO Auto-generated method stub

	}
	public MappedNamespaceConvention getConvention() {
		return convention;
	}
}