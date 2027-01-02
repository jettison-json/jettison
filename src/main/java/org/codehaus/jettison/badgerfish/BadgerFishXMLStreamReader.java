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
package org.codehaus.jettison.badgerfish;


import javax.xml.stream.XMLStreamException;

import org.codehaus.jettison.AbstractXMLStreamReader;
import org.codehaus.jettison.Node;
import org.codehaus.jettison.json.JSONArray;
import org.codehaus.jettison.json.JSONException;
import org.codehaus.jettison.json.JSONObject;
import org.codehaus.jettison.util.FastStack;
import org.codehaus.jettison.util.XMLChars;

public class BadgerFishXMLStreamReader extends AbstractXMLStreamReader {
    private static final BadgerFishConvention CONVENTION = new BadgerFishConvention();
    // the convention for the items of arrays, which gives an item the name of
    // the previous item rather than creating it again from the key
    private final ArrayItemConvention itemConvention = new ArrayItemConvention(CONVENTION, true);
    private FastStack nodes;
    private String currentText;
    
    public BadgerFishXMLStreamReader(JSONObject obj) 
        throws JSONException, XMLStreamException {
        if (obj.length() == 0) {
            throw new XMLStreamException("The JSON object has no root element");
        }
        String rootName = (String) obj.keys().next();
        this.node = new Node(null, rootName, obj.getJSONObject(rootName), CONVENTION);
        this.nodes = new FastStack();
        nodes.push(node);
        event = START_DOCUMENT;
    }

    public int next() throws XMLStreamException {
        if (event == START_DOCUMENT) {
            event = START_ELEMENT;
        } else {
            // Loop rather than recurse when an empty array produces no event, so
            // that the stack depth doesn't depend on the input
            boolean producedEvent = false;
            while (!producedEvent) {
                if (event == END_ELEMENT && nodes.size() != 0) {
                    node = (Node) nodes.peek();
                }

                if (node.getArray() != null
                    && node.getArray().length() > node.getArrayIndex()) {
                    Node arrayNode = node;
                    int idx = arrayNode.getArrayIndex();

                    try {
                        Object o = arrayNode.getArray().get(idx);
                        // move on before processing the item, so it can't be read again
                        arrayNode.setArrayIndex(idx + 1);
                        checkNotNestedArray(arrayNode.getCurrentKey(), o);
                        producedEvent = processKey(arrayNode.getCurrentKey(), o, true);
                    } catch (JSONException e) {
                        throw new XMLStreamException(e);
                    }
                } else if (node.getKeys() != null && node.getKeys().hasNext()) {
                    producedEvent = processElement();
                } else {
                    if (nodes.size() != 0) {
                        event = END_ELEMENT;
                        node = (Node)nodes.pop();
                    } else {
                        event = END_DOCUMENT;
                    }
                    producedEvent = true;
                }
            }
        }

        if (event == START_ELEMENT) {
            checkNames();
        } else if (event == CHARACTERS) {
            XMLChars.check(currentText, "text");
        }
        return event;
    }

    private boolean processElement() throws XMLStreamException {
        try {
            String nextKey = (String) node.getKeys().next();
            
            Object newObj = node.getObject().get(nextKey);
            
            return processKey(nextKey, newObj, false);
        } catch (JSONException e) {
            throw new XMLStreamException(e);
        }
    }

    /**
     * Process the value of a key, setting the next event.
     * @param arrayItem whether the value is an item of an array
     * @return false if the value is an empty array, which produces no event
     */
    private boolean processKey(String nextKey, Object newObj, boolean arrayItem) throws JSONException, XMLStreamException {
        if (nextKey.equals("$")) {
            event = CHARACTERS;
            if (newObj instanceof JSONArray) {
                JSONArray arr = (JSONArray)newObj;
                StringBuilder buf = new StringBuilder();
                for (int i = 0; i < arr.length(); i++) {
                    // getString() limits the depth of a Collection or Map put as an Object
                    buf.append(arr.getString(i));
                }
                currentText = buf.toString();
            } else {
                // the text of an element is always a value of its object
                currentText = newObj == null ? null : node.getObject().getString(nextKey);
            }
            return true;
        } else if (newObj instanceof JSONObject) {
            node = new Node((Node)nodes.peek(), nextKey, (JSONObject) newObj,
                arrayItem ? itemConvention : CONVENTION);
            nodes.push(node);
            event = START_ELEMENT;
            return true;
        } else if (newObj instanceof JSONArray) {
            JSONArray arr = (JSONArray) newObj;

            if (arr.length() == 0) {
                return false;
            }
            
            checkNotNestedArray(nextKey, arr.get(0));

            // save some state information...
            node.setArray(arr);
            node.setArrayIndex(1);
            node.setCurrentKey(nextKey);
            
            return processKey(nextKey, arr.get(0), true);
        }
        else {
            throw new JSONException("Element [" + nextKey + "] did not contain object, array or text content.");
        }        
    }

    /**
     * An array of an array has no XML representation in the BadgerFish convention,
     * where an array holds the repeated occurrences of an element.
     */
    private static void checkNotNestedArray(String key, Object item) throws XMLStreamException {
        if (item instanceof JSONArray) {
            throw new XMLStreamException("The element [" + key + "] contains a nested array, which is not supported");
        }
    }

    public void close() throws XMLStreamException {
    }

    public String getCharacterEncodingScheme() {
        return null;
    }

    /**
     * Read the text content of a text-only element, as specified by
     * {@link javax.xml.stream.XMLStreamReader#getElementText()}: the reader must be
     * positioned on a START_ELEMENT, and is left on the corresponding END_ELEMENT.
     * For backwards compatibility, calling this method on a CHARACTERS event returns
     * the current text without moving the reader.
     */
    public String getElementText() throws XMLStreamException {
        if (event == CHARACTERS) {
            return currentText;
        }
        if (event != START_ELEMENT) {
            throw new XMLStreamException("The reader must be on a START_ELEMENT to read the element text");
        }
        StringBuilder content = new StringBuilder();
        int eventType = next();
        while (eventType != END_ELEMENT) {
            if (eventType == CHARACTERS) {
                if (currentText != null) {
                    content.append(currentText);
                }
            } else if (eventType == START_ELEMENT) {
                throw new XMLStreamException("The element text content may not contain a START_ELEMENT");
            } else {
                throw new XMLStreamException("Unexpected event type " + eventType + " while reading the element text");
            }
            eventType = next();
        }
        return content.toString();
    }

    public String getText() {
        return currentText;
    }  
}
