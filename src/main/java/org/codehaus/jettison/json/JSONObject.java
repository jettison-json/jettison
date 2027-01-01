/*
Copyright (c) 2002 JSON.org

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

   http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
*/
package org.codehaus.jettison.json;

import java.io.IOException;
import java.io.Serializable;
import java.io.Writer;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.atomic.AtomicLong;

import org.codehaus.jettison.JSONSequenceTooLargeException;

/**
 * A JSONObject is an unordered collection of name/value pairs. Its
 * external form is a string wrapped in curly braces with colons between the
 * names and values, and commas between the values and names. The internal form
 * is an object having <code>get</code> and <code>opt</code> methods for
 * accessing the values by name, and <code>put</code> methods for adding or
 * replacing values by name. The values can be any of these types:
 * <code>Boolean</code>, <code>JSONArray</code>, <code>JSONObject</code>,
 * <code>Number</code>, <code>String</code>, or the <code>JSONObject.NULL</code>
 * object. A JSONObject constructor can be used to convert an external form
 * JSON text into an internal form whose values can be retrieved with the
 * <code>get</code> and <code>opt</code> methods, or to convert values into a
 * JSON text using the <code>put</code> and <code>toString</code> methods.
 * A <code>get</code> method returns a value if one can be found, and throws an
 * exception if one cannot be found. An <code>opt</code> method returns a
 * default value instead of throwing an exception, and so is useful for
 * obtaining optional values.
 * <p>
 * The generic <code>get()</code> and <code>opt()</code> methods return an
 * object, which you can cast or query for type. There are also typed
 * <code>get</code> and <code>opt</code> methods that do type checking and type
 * coersion for you.
 * <p>
 * The <code>put</code> methods adds values to an object. For example, <pre>
 *     myString = new JSONObject().put("JSON", "Hello, World!").toString();</pre>
 * produces the string <code>{"JSON": "Hello, World"}</code>.
 * <p>
 * The texts produced by the <code>toString</code> methods strictly conform to
 * the JSON sysntax rules.
 * The constructors are more forgiving in the texts they will accept:
 * <ul>
 * <li>An extra <code>,</code>&nbsp;<small>(comma)</small> may appear just
 *     before the closing brace.</li>
 * <li>Strings may be quoted with <code>'</code>&nbsp;<small>(single
 *     quote)</small>.</li>
 * <li>Strings do not need to be quoted at all if they do not begin with a quote
 *     or single quote, and if they do not contain leading or trailing spaces,
 *     and if they do not contain any of these characters:
 *     <code>{ } [ ] / \ : , = ; #</code> and if they do not look like numbers
 *     and if they are not the reserved words <code>true</code>,
 *     <code>false</code>, or <code>null</code>.</li>
 * <li>Keys can be followed by <code>=</code> or <code>=&gt;</code> as well as
 *     by <code>:</code>.</li>
 * <li>Values can be followed by <code>;</code> <small>(semicolon)</small> as
 *     well as by <code>,</code> <small>(comma)</small>.</li>
 * <li>Numbers may have leading zeros, which are ignored: numbers are always
 *     read as decimal, so <code>010</code> is 10. Hex (<code>0x</code>) values
 *     are not converted to numbers.</li>
 * <li>Comments written in the slashshlash, slashstar, and hash conventions
 *     will be ignored.</li>
 * </ul>
 * @author JSON.org
 * @version 2
 */
public class JSONObject implements Serializable {

    /**
     * The serialVersionUID computed for the 1.5.7 release, so that JSONObjects serialized
     * by 1.5.7 can be deserialized by later versions and vice versa. It was previously
     * computed by the JVM, so it changed with most changes to the class.
     */
    private static final long serialVersionUID = -7515433022233132635L;

    /**
     * The default recursion depth limit to prevent stack overflow issues on deeply nested structures.
     */
    final static int DEFAULT_RECURSION_DEPTH_LIMIT = 500;
    
    static volatile int RECURSION_DEPTH_LIMIT = DEFAULT_RECURSION_DEPTH_LIMIT;

    /**
     * JSONObject.NULL is equivalent to the value that JavaScript calls null,
     * whilst Java's null is equivalent to the value that JavaScript calls
     * undefined.
     */
     private static final class Null implements Serializable {

         private static final long serialVersionUID = 1L;

    	 boolean explicitNull;

    	 public Null() {

    	 }

         public Null(boolean explicitNull) {
    		 this.explicitNull = explicitNull;
    	 }

        /**
         * There is only intended to be a single instance of the NULL object,
         * so the clone method returns itself.
         * @return     NULL.
         */
        protected final Object clone() {
            return this;
        }


        /**
         * A Null object is equal to the null value and to itself.
         * @param object    An object to test for nullness.
         * @return true if the object parameter is the JSONObject.NULL object
         *  or null.
         */
        public boolean equals(Object object) {
            return object == null || object == this;
        }


        /**
         * Get the "null" string value.
         * @return The string "null".
         */
        public String toString() {
            return isExplicitNull() ? null : "null";
        }

        public boolean isExplicitNull() {
            return explicitNull;
        }

        /**
         * Resolve a deserialized instance to the NULL or EXPLICIT_NULL singleton,
         * as these are compared by identity.
         */
        private Object readResolve() {
            return explicitNull ? EXPLICIT_NULL : NULL;
        }
    }


    /**
     * The hash map where the JSONObject's properties are kept.
     */
    private LinkedHashMap<Object,Object> myHashMap;
    private boolean dropRootElement;
    private List ignoredElements;
    private boolean writeNullAsString = true;
    private boolean escapeForwardSlashAlways = true;


    /**
     * It is sometimes more convenient and less ambiguous to have a
     * <code>NULL</code> object than to use Java's <code>null</code> value.
     * <code>JSONObject.NULL.equals(null)</code> returns <code>true</code>.
     * <code>JSONObject.NULL.toString()</code> returns <code>"null"</code>.
     */
    public static final Object NULL = new Null();
    public static final Object EXPLICIT_NULL = new Null(true);


    /**
     * Construct an empty JSONObject.
     */
    public JSONObject() {
        this(false, null, true, true);
    }

    public JSONObject(List ignoredElements) {
    	this(false, ignoredElements, true, true);
    }

    public JSONObject(boolean dropRootElement, List ignoredElements, boolean writeNullAsString,
    		          boolean escapeForwardSlash) {
        this.myHashMap = new LinkedHashMap<Object,Object>();
        this.dropRootElement = dropRootElement;
        this.ignoredElements = ignoredElements;
        this.writeNullAsString = writeNullAsString;
        this.escapeForwardSlashAlways = escapeForwardSlash;
    }


    /**
     * Construct a JSONObject from a subset of another JSONObject.
     * An array of strings is used to identify the keys that should be copied.
     * Missing keys are ignored.
     * @param jo A JSONObject.
     * @param sa An array of strings.
     * @exception JSONException If a value is a non-finite number.
     */
    public JSONObject(JSONObject jo, String[] sa) throws JSONException {
        this();
        for (int i = 0; i < sa.length; i += 1) {
            putOpt(sa[i], jo.opt(sa[i]));
        }
    }


    /**
     * Construct a JSONObject from a JSONTokener.
     * @param x A JSONTokener object containing the source string.
     * @throws JSONException If there is a syntax error in the source string.
     */
    public JSONObject(JSONTokener x) throws JSONException {
        this();
        parse(x);
    }


    /**
     * Read the keys and values of this object from a JSONTokener, whose next
     * token is the '{' that begins it.
     * @param x A JSONTokener object containing the source string.
     * @throws JSONException If there is a syntax error in the source string.
     */
    private void parse(JSONTokener x) throws JSONException {
        char c;
        String key;

        if (x.nextClean() != '{') {
            throw x.syntaxError("A JSONObject text must begin with '{'");
        }
        for (;;) {
            c = x.nextClean();
            switch (c) {
            case 0:
                throw x.syntaxError("A JSONObject text must end with '}'");
            case '}':
                return;
            case '{':
            case '[':
                throw x.syntaxError("Expected a key");                
            default:
                x.back();
                Object keyValue = x.nextValue();
                // an unquoted null key is read as the explicit null value, whose
                // toString() is null, so use the "null" text as the key
                key = keyValue == EXPLICIT_NULL ? "null" : keyValue.toString();
            }

            /*
             * The key is followed by ':'. We will also tolerate '=' or '=>'.
             */

            c = x.nextClean();
            if (c == '=') {
                if (x.next() != '>') {
                    x.back();
                }
            } else if (c != ':') {
                throw x.syntaxError("Expected a ':' after a key");
            }
            Object value = x.nextValue();
            if (value != null && this.myHashMap.containsKey(key)) {
                testValidity(value);
                putRepeatedKey(key, value, x.getArrayLengthLimit());
            } else {
                doPut(key, value, x.getThreshold(), true);
            }

            /*
             * Pairs are separated by ','. We will also tolerate ';'.
             */

            switch (x.nextClean()) {
            case ';':
            case ',':
                if (x.nextClean() == '}') {
                    return;
                }
                x.back();
                break;
            case '}':
                return;
            default:
                throw x.syntaxError("Expected a ',' or '}'");
            }
        }
    }


    /**
     * Construct a JSONObject from a Map.
     * @param map A map object that can be used to initialize the contents of
     *  the JSONObject. The keys are converted to strings.
     * @throws JSONException If the map, or a map nested in it, has a Collection
     *  or a Map as a key, or if the structure is nested more deeply than the
     *  global recursion depth limit (for example because it contains a cycle).
     */
    public JSONObject(Map map) throws JSONException {
        this(map, 0);
    }

    /**
     * Construct a JSONObject from a Map, which is nested at the given depth
     * within the Map and Collection structure being converted.
     * @param map A map object that can be used to initialize the contents of
     *  the JSONObject.
     * @param recursionDepth The nesting depth of the map (0 for the top level).
     * @throws JSONException If the map, or a map nested in it, has a Collection
     *  or a Map as a key, or if the structure is nested more deeply than the
     *  global recursion depth limit (for example because it contains a cycle).
     */
    JSONObject(Map map, int recursionDepth) throws JSONException {

        if (recursionDepth > RECURSION_DEPTH_LIMIT) {
            throw new JSONException("JSONObject has reached recursion depth limit of " + RECURSION_DEPTH_LIMIT);
        }
        if (map == null) {
            this.myHashMap = new LinkedHashMap<Object,Object>();
            return;
        }
        // sized as for a copy of the map, so that it isn't resized while it's filled
        this.myHashMap = new LinkedHashMap<Object,Object>(Math.max((int) (map.size() / .75f) + 1, 16));
        for (Object o : map.entrySet()) {
            Entry entry = (Entry) o;
            Object key = entry.getKey();
            // A Collection or Map key would be turned into a string with a
            // recursive toString(), which a cycle or deep nesting could run to
            // a StackOverflowError: the recursion depth limit is checked for the
            // values, but String.valueOf() on the key is outside it. Such a key
            // can't meaningfully name a JSON field, so reject it as a value
            // nested too deeply is rejected, rather than stringify it unbounded.
            if (key instanceof Collection || key instanceof Map) {
                throw new JSONException("JSONObject key is a "
                    + key.getClass().getName() + "; a Collection or Map can't be a key");
            }
            Object v = entry.getValue();
            // ensure a pure hierarchy of JSONObjects and JSONArrays
            if (v instanceof Collection) {
                v = new JSONArray((Collection) v, recursionDepth + 1);
            } else if (v instanceof Map && v != map) {
                v = new JSONObject((Map) v, recursionDepth + 1);
            }
            // JSON keys are strings, and the keys are looked up as strings
            this.myHashMap.put(String.valueOf(key), v);
        }
    }


    /**
     * Construct a JSONObject from an Object, using reflection to find the
     * public members. The resulting JSONObject's keys will be the strings
     * from the names array, and the values will be the field values associated
     * with those keys in the object. If a key is not found or not visible,
     * then it will not be copied into the new JSONObject.
     * @param object An object that has fields that should be used to make a
     * JSONObject.
     * @param names An array of strings, the names of the fields to be used
     * from the object.
     */
    public JSONObject(Object object, String names[]) {
        this();
        Class c = object.getClass();
        for (int i = 0; i < names.length; i += 1) {
                try {
                        String name = names[i];
                        Field field = c.getField(name);
                        Object value = field.get(object);
                        this.put(name, value);
                } catch (Exception e) {
                        /* forget about it */
                }
        }
    }


    /**
     * Construct a JSONObject from a string.
     * This is the most commonly used JSONObject constructor.
     * @param string    A string beginning
     *  with <code>{</code>&nbsp;<small>(left brace)</small> and ending
     *  with <code>}</code>&nbsp;<small>(right brace)</small>.
     * @exception JSONException If there is a syntax error in the source string,
     *  or it holds anything other than whitespace after the object.
     */
    public JSONObject(String string) throws JSONException {
        this();
        JSONTokener x = new JSONTokener(string);
        parse(x);
        x.checkEndOfText();
    }


    /**
     * Accumulate values under a key. It is similar to the put method except
     * that if there is already an object stored under the key then a
     * JSONArray is stored under the key to hold all of the accumulated values.
     * If there is already a JSONArray, then the new value is appended to it.
     * In contrast, the put method replaces the previous value.
     * @param key   A key string.
     * @param value An object to be accumulated under the key.
     * @return this.
     * @throws JSONException If the value is an invalid number
     *  or if the key is null.
     * @throws org.codehaus.jettison.JSONSequenceTooLargeException If the
     *  accumulated values would exceed the JSONArray length limit.
     */
    public JSONObject accumulate(String key, Object value)
            throws JSONException {
        testValidity(value);
        Object o = opt(key);
        if (o == null) {
            put(key, value);
        } else if (o instanceof JSONArray) {
            ((JSONArray)o).putWithinLimit(value);
        } else {
            put(key, new JSONArray().putWithinLimit(o).putWithinLimit(value));
        }
        return this;
    }


    /**
     * Append values to the array under a key. If the key does not exist in the
     * JSONObject, then the key is put in the JSONObject with its value being a
     * JSONArray containing the value parameter. If the key was already
     * associated with a JSONArray, then the value parameter is appended to it.
     * @param key   A key string.
     * @param value An object to be accumulated under the key.
     * @return this.
     * @throws JSONException If the key is null or if the current value
     *  associated with the key is not a JSONArray.
     * @throws org.codehaus.jettison.JSONSequenceTooLargeException If the
     *  JSONArray is already at the JSONArray length limit.
     */
    public JSONObject append(String key, Object value)
            throws JSONException {
        testValidity(value);
        Object o = opt(key);
        if (o == null) {
            put(key, new JSONArray().putWithinLimit(value));
        } else if (!(o instanceof JSONArray)){
            throw new JSONException("JSONObject[" + key +
                        "] is not a JSONArray.");
        } else {
        	((JSONArray)o).putWithinLimit(value);
        }
        return this;
    }


    /**
     * Produce a string from a double. The string "null" will be returned if
     * the number is not finite.
     * @param  d A double.
     * @return A String.
     */
    static public String doubleToString(double d) {
        if (Double.isInfinite(d) || Double.isNaN(d)) {
                return "null";
        }

// Shave off trailing zeros and decimal point, if possible.

        String s = Double.toString(d);
        if (s.indexOf('.') > 0 && s.indexOf('e') < 0 && s.indexOf('E') < 0) {
            while (s.endsWith("0")) {
                s = s.substring(0, s.length() - 1);
            }
            if (s.endsWith(".")) {
                s = s.substring(0, s.length() - 1);
            }
        }
        return s;
    }


    /**
     * Get the value object associated with a key.
     *
     * @param key   A key string.
     * @return      The object associated with the key.
     * @throws   JSONException if the key is not found.
     */
    public Object get(String key) throws JSONException {
        Object o = opt(key);
        if (o == null) {
            throw new JSONException("JSONObject[" + quote(key) +
                    "] not found.");
        }
        return o;
    }


    /**
     * Get the boolean value associated with a key.
     *
     * @param key   A key string.
     * @return      The truth.
     * @throws   JSONException
     *  if the value is not a Boolean or the String "true" or "false".
     */
    public boolean getBoolean(String key) throws JSONException {
        return doGetBoolean(key, get(key));
    }
    private boolean doGetBoolean(String key, Object o) throws JSONException {
        if (o.equals(Boolean.FALSE) ||
                (o instanceof String &&
                ((String)o).equalsIgnoreCase("false"))) {
            return false;
        } else if (o.equals(Boolean.TRUE) ||
                (o instanceof String &&
                ((String)o).equalsIgnoreCase("true"))) {
            return true;
        }
        throw new JSONException("JSONObject[" + quote(key) +
                "] is not a Boolean.");
    }


    /**
     * Get the double value associated with a key.
     * @param key   A key string.
     * @return      The numeric value.
     * @throws JSONException if the key is not found or
     *  if the value is not a Number object and cannot be converted to a number.
     */
    public double getDouble(String key) throws JSONException {
        return doGetDouble(key, get(key));
    }
    private double doGetDouble(String key, Object o) throws JSONException {
        try {
            return o instanceof Number ?
                ((Number)o).doubleValue() :
                Double.valueOf((String)o).doubleValue();
        } catch (Exception e) {
            throw new JSONException("JSONObject[" + quote(key) +
                "] is not a number.");
        }
    }


    /**
     * Get the int value associated with a key. If the number value is too
     * large for an int, it will be clipped.
     *
     * @param key   A key string.
     * @return      The integer value.
     * @throws   JSONException if the key is not found or if the value cannot
     *  be converted to an integer.
     */
    public int getInt(String key) throws JSONException {
        return doGetInt(key, get(key));

    }
    private int doGetInt(String key, Object o) throws JSONException {
        return o instanceof Number ? toClippedInt((Number)o) : (int)getDouble(key);
    }

    /**
     * Convert a number to an int, clipping a value outside the int range to
     * Integer.MIN_VALUE or Integer.MAX_VALUE (as for a double value), rather than
     * wrapping around.
     */
    static int toClippedInt(Number n) {
        if (n instanceof Long || n instanceof BigInteger || n instanceof BigDecimal
            || n instanceof AtomicLong) {
            // Clip the value as a long to the int range. Converting a BigDecimal
            // to a double first would round its fraction, e.g. 0.99999999999999999999
            // to 1, rather than truncate it as intValue() does.
            long value = toClippedLong(n);
            if (value > Integer.MAX_VALUE) {
                return Integer.MAX_VALUE;
            }
            if (value < Integer.MIN_VALUE) {
                return Integer.MIN_VALUE;
            }
            return (int) value;
        }
        return n.intValue();
    }

    /**
     * Convert a number to a long, clipping a value outside the long range to
     * Long.MIN_VALUE or Long.MAX_VALUE (as for a double value), rather than
     * wrapping around.
     */
    static long toClippedLong(Number n) {
        if (n instanceof BigInteger) {
            BigInteger value = (BigInteger) n;
            if (value.bitLength() < 64) {
                return value.longValue();
            }
            return value.signum() > 0 ? Long.MAX_VALUE : Long.MIN_VALUE;
        }
        if (n instanceof BigDecimal) {
            BigDecimal value = (BigDecimal) n;
            if (value.compareTo(LONG_MAX_VALUE) > 0) {
                return Long.MAX_VALUE;
            }
            if (value.compareTo(LONG_MIN_VALUE) < 0) {
                return Long.MIN_VALUE;
            }
            return value.longValue();
        }
        return n.longValue();
    }

    private static final BigDecimal LONG_MAX_VALUE = BigDecimal.valueOf(Long.MAX_VALUE);
    private static final BigDecimal LONG_MIN_VALUE = BigDecimal.valueOf(Long.MIN_VALUE);


    /**
     * Get the JSONArray value associated with a key.
     *
     * @param key   A key string.
     * @return      A JSONArray which is the value.
     * @throws   JSONException if the key is not found or
     *  if the value is not a JSONArray.
     */
    public JSONArray getJSONArray(String key) throws JSONException {
        Object o = get(key);
        if (o instanceof JSONArray) {
            return (JSONArray)o;
        }
        throw new JSONException("JSONObject[" + quote(key) +
                "] is not a JSONArray.");
    }


    /**
     * Get the JSONObject value associated with a key.
     *
     * @param key   A key string.
     * @return      A JSONObject which is the value.
     * @throws   JSONException if the key is not found or
     *  if the value is not a JSONObject.
     */
    public JSONObject getJSONObject(String key) throws JSONException {
        Object o = get(key);
        if (o instanceof JSONObject) {
            return (JSONObject)o;
        }
        throw new JSONException("JSONObject[" + quote(key) +
                "] is not a JSONObject.");
    }


    /**
     * Get the long value associated with a key. If the number value is too
     * long for a long, it will be clipped.
     *
     * @param key   A key string.
     * @return      The long value.
     * @throws   JSONException if the key is not found or if the value cannot
     *  be converted to a long.
     */
    public long getLong(String key) throws JSONException {
        return doGetLong(key, get(key));
    }

    private long doGetLong(String key, Object o) throws JSONException {
        if (o instanceof Number) {
            return toClippedLong((Number)o);
        }
        if (o instanceof String) {
            // Parse integral strings directly to avoid losing precision above 2^53
            try {
                return Long.parseLong((String)o);
            } catch (NumberFormatException ex) {
                // Not an integral string, so fall back to a double conversion
            }
        }
        return (long)doGetDouble(key, o);
    }


    /**
     * Get the string associated with a key.
     *
     * @param key   A key string.
     * @return      A string which is the value.
     * @throws   JSONException if the key is not found.
     */
    public String getString(String key) throws JSONException {
        return textOf(get(key), 0);
    }


    /**
     * Determine if the JSONObject contains a specific key.
     * @param key   A key string.
     * @return      true if the key exists in the JSONObject.
     */
    public boolean has(String key) {
        return this.myHashMap.containsKey(key);
    }


    /**
     * Determine if the value is null, if there is no value.
     * @param value The value to check.
     * @return      true if value is null, JSONObject.NULL,
     *   or JSONObject.EXPLICIT_NULL.
     */
    public static boolean isNullValue(Object value) {
        return value == null || NULL.equals(value) || EXPLICIT_NULL.equals(value);
    }


    /**
     * Determine if the value associated with the key is null or if there is
     *  no value.
     * @param key   A key string.
     * @return      true if there is no value associated with the key or if
     *  the value is the JSONObject.NULL object.
     */
    public boolean isNull(String key) {
        return isNullValue(opt(key));
    }


    /**
     * Get an enumeration of the keys of the JSONObject.
     *
     * @return An iterator of the keys.
     */
    public Iterator keys() {
        return this.myHashMap.keySet().iterator();
    }


    /**
     * Get the number of keys stored in the JSONObject.
     *
     * @return The number of keys in the JSONObject.
     */
    public int length() {
        return this.myHashMap.size();
    }


    /**
     * Produce a JSONArray containing the names of the elements of this
     * JSONObject.
     * @return A JSONArray containing the key strings, or null if the JSONObject
     * is empty.
     */
    public JSONArray names() {
        JSONArray ja = new JSONArray();
        Iterator  keys = keys();
        while (keys.hasNext()) {
            ja.put(keys.next());
        }
        return ja.length() == 0 ? null : ja;
    }

    /**
     * Produce a string from a Number.
     * @param  n A Number
     * @return A String.
     * @throws JSONException If n is a non-finite number.
     */
    static public String numberToString(Number n)
            throws JSONException {
        if (n == null) {
            throw new JSONException("Null pointer");
        }
        testValidity(n);

// Shave off trailing zeros and decimal point, if possible.

        String s = n.toString();
        if (s.indexOf('.') > 0 && s.indexOf('e') < 0 && s.indexOf('E') < 0) {
            while (s.endsWith("0")) {
                s = s.substring(0, s.length() - 1);
            }
            if (s.endsWith(".")) {
                s = s.substring(0, s.length() - 1);
            }
        }
        return s;
    }


    /**
     * Get an optional value associated with a key.
     * @param key   A key string.
     * @return      An object which is the value, or null if there is no value.
     */
    public Object opt(String key) {
        return key == null ? null : this.myHashMap.get(key);
    }


    /**
     * Get an optional boolean associated with a key.
     * It returns false if there is no such key, or if the value is not
     * Boolean.TRUE or the String "true".
     *
     * @param key   A key string.
     * @return      The truth.
     */
    public boolean optBoolean(String key) {
        return optBoolean(key, false);
    }


    /**
     * Get an optional boolean associated with a key.
     * It returns the defaultValue if there is no such key, or if it is not
     * a Boolean or the String "true" or "false" (case insensitive).
     *
     * @param key              A key string.
     * @param defaultValue     The default.
     * @return      The truth.
     */
    public boolean optBoolean(String key, boolean defaultValue) {
        Object o = opt(key);
        if (o == null) {
        	return defaultValue;
        } else {
        	try {
        	    return doGetBoolean(key, o);
        	} catch (JSONException ex) {
        		return defaultValue;
        	}
        }
    }


    /**
     * Put a key/value pair in the JSONObject, where the value will be a
     * JSONArray which is produced from a Collection.
     * @param key       A key string.
     * @param value     A Collection value.
     * @return          this.
     * @throws JSONException JSONException
     */
    public JSONObject put(String key, Collection value) throws JSONException {
        put(key, new JSONArray(value));
        return this;
    }


    /**
     * Get an optional double associated with a key,
     * or NaN if there is no such key or if its value is not a number.
     * If the value is a string, an attempt will be made to evaluate it as
     * a number.
     *
     * @param key   A string which is the key.
     * @return      An object which is the value.
     */
    public double optDouble(String key) {
        return optDouble(key, Double.NaN);
    }


    /**
     * Get an optional double associated with a key, or the
     * defaultValue if there is no such key or if its value is not a number.
     * If the value is a string, an attempt will be made to evaluate it as
     * a number.
     *
     * @param key   A key string.
     * @param defaultValue     The default.
     * @return      An object which is the value.
     */
    public double optDouble(String key, double defaultValue) {
    	Object o = opt(key);
        if (o == null) {
        	return defaultValue;
        } else {
        	try {
        	    return doGetDouble(key, o);
        	} catch (JSONException ex) {
        		return defaultValue;
        	}
        }
    }


    /**
     * Get an optional int value associated with a key,
     * or zero if there is no such key or if the value is not a number.
     * If the value is a string, an attempt will be made to evaluate it as
     * a number.
     *
     * @param key   A key string.
     * @return      An object which is the value.
     */
    public int optInt(String key) {
        return optInt(key, 0);
    }


    /**
     * Get an optional int value associated with a key,
     * or the default if there is no such key or if the value is not a number.
     * If the value is a string, an attempt will be made to evaluate it as
     * a number.
     *
     * @param key   A key string.
     * @param defaultValue     The default.
     * @return      An object which is the value.
     */
    public int optInt(String key, int defaultValue) {
    	Object o = opt(key);
        if (o == null) {
        	return defaultValue;
        } else {
        	try {
        	    return doGetInt(key, o);
        	} catch (JSONException ex) {
        		return defaultValue;
        	}
        }
    }


    /**
     * Get an optional JSONArray associated with a key.
     * It returns null if there is no such key, or if its value is not a
     * JSONArray.
     *
     * @param key   A key string.
     * @return      A JSONArray which is the value.
     */
    public JSONArray optJSONArray(String key) {
        Object o = opt(key);
        return o instanceof JSONArray ? (JSONArray)o : null;
    }


    /**
     * Get an optional JSONObject associated with a key.
     * It returns null if there is no such key, or if its value is not a
     * JSONObject.
     *
     * @param key   A key string.
     * @return      A JSONObject which is the value.
     */
    public JSONObject optJSONObject(String key) {
        Object o = opt(key);
        return o instanceof JSONObject ? (JSONObject)o : null;
    }


    /**
     * Get an optional long value associated with a key,
     * or zero if there is no such key or if the value is not a number.
     * If the value is a string, an attempt will be made to evaluate it as
     * a number.
     *
     * @param key   A key string.
     * @return      An object which is the value.
     */
    public long optLong(String key) {
        return optLong(key, 0);
    }


    /**
     * Get an optional long value associated with a key,
     * or the default if there is no such key or if the value is not a number.
     * If the value is a string, an attempt will be made to evaluate it as
     * a number.
     *
     * @param key   A key string.
     * @param defaultValue     The default.
     * @return      An object which is the value.
     */
    public long optLong(String key, long defaultValue) {
    	Object o = opt(key);
        if (o == null) {
        	return defaultValue;
        } else {
        	try {
        	    return doGetLong(key, o);
        	} catch (JSONException ex) {
        		return defaultValue;
        	}
        }
    }


    /**
     * Get an optional string associated with a key.
     * It returns an empty string if there is no such key. If the value is not
     * a string and is not null, then it is coverted to a string.
     *
     * @param key   A key string.
     * @return      A string which is the value.
     */
    public String optString(String key) {
        return optString(key, "");
    }


    /**
     * Get an optional string associated with a key.
     * It returns the defaultValue if there is no such key, or if the value
     * is an explicit JSON null, or a Collection or Map that is nested more
     * deeply than the global recursion depth limit.
     *
     * @param key   A key string.
     * @param defaultValue     The default.
     * @return      A string which is the value.
     */
    public String optString(String key, String defaultValue) {
        Object o = opt(key);
        return o != null && o != EXPLICIT_NULL ? optTextOf(o, defaultValue) : defaultValue;
    }


    /**
     * Put a key/boolean pair in the JSONObject.
     *
     * @param key   A key string.
     * @param value A boolean which is the value.
     * @return this.
     * @throws JSONException If the key is null.
     */
    public JSONObject put(String key, boolean value) throws JSONException {
        put(key, value ? Boolean.TRUE : Boolean.FALSE);
        return this;
    }


    /**
     * Put a key/double pair in the JSONObject.
     *
     * @param key   A key string.
     * @param value A double which is the value.
     * @return this.
     * @throws JSONException If the key is null or if the number is invalid.
     */
    public JSONObject put(String key, double value) throws JSONException {
        put(key, new Double(value));
        return this;
    }


    /**
     * Put a key/int pair in the JSONObject.
     *
     * @param key   A key string.
     * @param value An int which is the value.
     * @return this.
     * @throws JSONException If the key is null.
     */
    public JSONObject put(String key, int value) throws JSONException {
        put(key, Integer.valueOf(value));
        return this;
    }


    /**
     * Put a key/long pair in the JSONObject.
     *
     * @param key   A key string.
     * @param value A long which is the value.
     * @return this.
     * @throws JSONException If the key is null.
     */
    public JSONObject put(String key, long value) throws JSONException {
        put(key, Long.valueOf(value));
        return this;
    }


    /**
     * Put a key/value pair in the JSONObject, where the value will be a
     * JSONObject which is produced from a Map.
     * @param key       A key string.
     * @param value     A Map value.
     * @return          this.
     * @throws JSONException JSONException
     */
    public JSONObject put(String key, Map value) throws JSONException {
        put(key, new JSONObject(value));
        return this;
    }


    /**
     * Put a key/value pair in the JSONObject. If the value is null,
     * then the key will be removed from the JSONObject if it is present.
     * @param key   A key string.
     * @param value An object which is the value. It should be of one of these
     *  types: Boolean, Double, Integer, JSONArray, JSONObject, Long, String,
     *  or the JSONObject.NULL object.
     * @return this.
     * @throws JSONException If the value is non-finite number
     *  or if the key is null.
     */
    public JSONObject put(String key, Object value) throws JSONException {
        return doPut(key, value, -1, false);
    }

    protected JSONObject doPut(String key,
    		                   Object value,
    		                   int threshold,
    		                   boolean checkExistingValue)
    		throws JSONException {
        if (key == null) {
            throw new JSONException("Null key.");
        }
        if (value != null) {
            testValidity(value);
            if (!checkExistingValue || !this.myHashMap.containsKey(key)) {
                this.myHashMap.put(key, value);
                if (threshold > 0 && myHashMap.size() >= threshold) {
                	throw new JSONSequenceTooLargeException("Threshold has been exceeded");
                }
            } else {
            	putRepeatedKey(key, value, JSONArray.ARRAY_LENGTH_LIMIT);
            }
        } else if (!writeNullAsString) {
        	this.myHashMap.put(key, null);
        } else {
        	remove(key);
        }
        return this;
    }

    /**
     * Add a value for a key that already has one, by collecting the values in
     * a JSONArray. Duplicate keys don't grow the map, so the object key
     * threshold doesn't apply; enforce the array length limit instead.
     */
    private void putRepeatedKey(String key, Object value, int arrayLengthLimit) throws JSONException {
        Object existingValue = this.myHashMap.get(key);
        JSONArray array;
        if (existingValue instanceof JSONArray) {
            array = (JSONArray) existingValue;
        } else {
            array = new JSONArray().putWithinLimit(existingValue, arrayLengthLimit);
            this.myHashMap.put(key, array);
        }
        array.putWithinLimit(value, arrayLengthLimit);
    }


    /**
     * Put a key/value pair in the JSONObject, but only if the
     * key and the value are both non-null.
     * @param key   A key string.
     * @param value An object which is the value. It should be of one of these
     *  types: Boolean, Double, Integer, JSONArray, JSONObject, Long, String,
     *  or the JSONObject.NULL object.
     * @return this.
     * @throws JSONException If the value is a non-finite number.
     */
    public JSONObject putOpt(String key, Object value) throws JSONException {
        if (key != null && value != null) {
            put(key, value);
        }
        return this;
    }



    /**
     * Produce a string in double quotes with backslash sequences in all the
     * right places. A backslash will be inserted within &lt;/, allowing JSON
     * text to be delivered in HTML. In JSON text, a string cannot contain a
     * control character or an unescaped quote or backslash. A surrogate that
     * isn't part of a surrogate pair is escaped as well, as it can't be
     * encoded in any of the encodings a JSON text is written in.
     * @param string A String
     * @return  A String correctly formatted for insertion in a JSON text.
     */
    public static String quote(String string) {
    	return quote(string, true);
    }
    public static String quote(String string, boolean escapeForwardSlashAlways) {
        if (string == null || string.length() == 0) {
            return "\"\"";
        }

        char         c = 0;
        int          i;
        int          len = string.length();
        StringBuilder sb = new StringBuilder(len + 4);
        String       t;

        sb.append('"');
        for (i = 0; i < len; i += 1) {
            c = string.charAt(i);
            switch (c) {
            case '\\':
                sb.append("\\\\");
                break;
            case '"':
                sb.append("\\\"");
                break;
            case '/':
            	if (escapeForwardSlashAlways || i > 0 && string.charAt(i - 1) == '<') {
                    sb.append('\\');
            	}
                sb.append(c);
                break;
            case '\b':
                sb.append("\\b");
                break;
            case '\t':
                sb.append("\\t");
                break;
            case '\n':
                sb.append("\\n");
                break;
            case '\f':
                sb.append("\\f");
                break;
            case '\r':
                sb.append("\\r");
                break;
            case '\u2028':
                sb.append("\\u2028");
                break;
            case '\u2029':
                sb.append("\\u2029");
                break;
            default:
                if (c < ' ' || isUnpairedSurrogate(string, i)) {
                    t = "000" + Integer.toHexString(c);
                    sb.append("\\u" + t.substring(t.length() - 4));
                } else {
                    sb.append(c);
                }
            }
        }
        sb.append('"');
        return sb.toString();
    }

    /**
     * Whether the character at the given index is a surrogate that isn't part
     * of a surrogate pair. Such a character stands for no code point, so it
     * has no representation in UTF-8, UTF-16 or UTF-32, the encodings RFC 8259
     * allows for a JSON text, and quote() writes it as a unicode escape.
     */
    private static boolean isUnpairedSurrogate(String string, int i) {
        char c = string.charAt(i);
        if (Character.isHighSurrogate(c)) {
            return i + 1 == string.length()
                || !Character.isLowSurrogate(string.charAt(i + 1));
        }
        return Character.isLowSurrogate(c)
            && (i == 0 || !Character.isHighSurrogate(string.charAt(i - 1)));
    }

    /**
     * Remove a name and its value, if present.
     * @param key The name to be removed.
     * @return The value that was associated with the name,
     * or null if there was no value.
     */
    public Object remove(String key) {
        return this.myHashMap.remove(key);
    }


    /**
     * Throw an exception if the object is an NaN or infinite number.
     * @param o The object to test.
     * @throws JSONException If o is a non-finite number.
     */
    static void testValidity(Object o) throws JSONException {
        if (o != null) {
            if (o instanceof Double) {
                if (((Double)o).isInfinite() || ((Double)o).isNaN()) {
                    throw new JSONException(
                        "JSON does not allow non-finite numbers");
                }
            } else if (o instanceof Float) {
                if (((Float)o).isInfinite() || ((Float)o).isNaN()) {
                    throw new JSONException(
                        "JSON does not allow non-finite numbers.");
                }
            }
        }
    }


    /**
     * Produce a JSONArray containing the values of the members of this
     * JSONObject.
     * @param names A JSONArray containing a list of key strings. This
     * determines the sequence of the values in the result.
     * @return A JSONArray of values.
     * @throws JSONException If any of the values are non-finite numbers.
     */
    public JSONArray toJSONArray(JSONArray names) throws JSONException {
        if (names == null || names.length() == 0) {
            return null;
        }
        JSONArray ja = new JSONArray();
        for (int i = 0; i < names.length(); i += 1) {
            ja.put(this.opt(names.getString(i)));
        }
        return ja;
    }

    @Override
    public int hashCode() {
    	return myHashMap.hashCode();
    }

    @Override
    public boolean equals(Object obj) {
    	if (obj instanceof JSONObject) {
    		return myHashMap.equals(((JSONObject)obj).myHashMap);
    	} else {
    		return false;
    	}
    }

    /**
     * Make a JSON text of this JSONObject. For compactness, no whitespace
     * is added. If this would not result in a syntactically correct JSON text,
     * then null will be returned instead. This includes structures that are
     * nested more deeply than the global recursion depth limit, or that
     * contain a cycle.
     *
     * @return a printable, displayable, portable, transmittable
     *  representation of the object, beginning
     *  with <code>{</code>&nbsp;<small>(left brace)</small> and ending
     *  with <code>}</code>&nbsp;<small>(right brace)</small>.
     * @see #setGlobalRecursionDepthLimit(int)
     */
    public String toString() {
        try {
            return toCompactString(0);
        } catch (Exception e) {
            return null;
        }
    }


    /**
     * Make a compact JSON text of this JSONObject, which is nested at the
     * given depth.
     * @param depth The nesting depth of this object (0 for the top level).
     * @return the JSON text.
     * @throws JSONException If the object contains an invalid number, or is
     *  nested too deeply (for example because it contains a cycle).
     */
    String toCompactString(int depth) throws JSONException {
        StringBuilder sb = new StringBuilder();
        appendCompactString(sb, depth);
        return sb.toString();
    }


    /**
     * Append a compact JSON text of this JSONObject, which is nested at the
     * given depth. Nested objects and arrays are appended to the same builder,
     * rather than each making a string that is copied into the enclosing one,
     * which made the cost proportional to the depth.
     */
    void appendCompactString(StringBuilder sb, int depth) throws JSONException {
        checkSerializationDepth(depth);
        Iterator     keys = keys();
        sb.append('{');
        boolean first = true;
        while (keys.hasNext()) {
            if (!first) {
                sb.append(',');
            }
            first = false;
            Object o = keys.next();
            sb.append(quote(o.toString(), escapeForwardSlashAlways));
            sb.append(':');
            appendValueString(sb, this.myHashMap.get(o), escapeForwardSlashAlways, depth + 1);
        }
        sb.append('}');
    }


    /**
     * Guard against unbounded recursion when serializing nested (or cyclic)
     * JSONObject and JSONArray structures.
     * @param depth The nesting depth of the object or array being serialized.
     * @throws JSONException If the depth exceeds the global recursion depth limit.
     */
    static void checkSerializationDepth(int depth) throws JSONException {
        if (depth > RECURSION_DEPTH_LIMIT) {
            throw new JSONException("JSON serialization has reached recursion depth limit of "
                    + RECURSION_DEPTH_LIMIT + "; the structure is nested too deeply or contains a cycle");
        }
    }


    /**
     * Get the toString() text of a value. A Collection or a Map that was put as
     * an Object is stored as it is, and its toString() calls that of the values
     * nested in it, with no limit on the depth. So the nesting is checked first,
     * as deep nesting or a cycle would cause a StackOverflowError.
     * @param value The value, which isn't null.
     * @param depth The nesting depth of the value (0 for the top level).
     * @return the text.
     * @throws JSONException If the value is nested more deeply than the global
     *  recursion depth limit (for example because it contains a cycle).
     */
    static String textOf(Object value, int depth) throws JSONException {
        if (value instanceof Collection || value instanceof Map) {
            checkNesting(value, depth, new IdentityHashMap<Object, Integer>());
        }
        return value.toString();
    }


    /**
     * Get the toString() text of a value, or the default value if it's nested
     * too deeply, for the methods that don't throw a JSONException.
     */
    static String optTextOf(Object value, String defaultValue) {
        try {
            return textOf(value, 0);
        } catch (JSONException e) {
            return defaultValue;
        }
    }


    /**
     * Check the nesting depth of a Collection, Map, JSONArray or JSONObject and
     * of the values in it. JSONObjects and JSONArrays are included as their
     * toString() starts again at depth 0 when a Collection or Map calls it.
     * @param container The value to check.
     * @param depth The nesting depth of the value.
     * @param heights The number of levels nested in each value checked so far,
     *  so that a value that occurs many times is only checked once.
     * @return the number of levels nested in the value.
     * @throws JSONException If the depth exceeds the global recursion depth limit.
     */
    private static int checkNesting(Object container, int depth, Map<Object, Integer> heights)
            throws JSONException {
        checkSerializationDepth(depth);
        Integer known = heights.get(container);
        if (known != null) {
            checkSerializationDepth(depth + known);
            return known;
        }
        int height = 0;
        if (container instanceof Map || container instanceof JSONObject) {
            Map<?, ?> map = container instanceof Map
                ? (Map<?, ?>) container : ((JSONObject) container).myHashMap;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                height = Math.max(height, checkNested(container, entry.getKey(), depth, heights));
                height = Math.max(height, checkNested(container, entry.getValue(), depth, heights));
            }
        } else {
            Collection<?> values = container instanceof Collection
                ? (Collection<?>) container : ((JSONArray) container).values();
            for (Object value : values) {
                height = Math.max(height, checkNested(container, value, depth, heights));
            }
        }
        heights.put(container, height);
        return height;
    }


    private static int checkNested(Object container, Object value, int depth, Map<Object, Integer> heights)
            throws JSONException {
        if (value instanceof JSONObject || value instanceof JSONArray) {
            return 1 + checkNesting(value, depth + 1, heights);
        }
        // the toString() of a Collection or a Map that directly contains itself
        // writes "(this Collection)" or "(this Map)" rather than recursing
        if ((value instanceof Collection || value instanceof Map) && value != container) {
            return 1 + checkNesting(value, depth + 1, heights);
        }
        return 0;
    }


    /**
     * Make a prettyprinted JSON text of this JSONObject.
     * @param indentFactor The number of spaces to add to each level of
     *  indentation.
     * @return a printable, displayable, portable, transmittable
     *  representation of the object, beginning
     *  with <code>{</code>&nbsp;<small>(left brace)</small> and ending
     *  with <code>}</code>&nbsp;<small>(right brace)</small>.
     * @throws JSONException If the object contains an invalid number, or is
     *  nested more deeply than the global recursion depth limit (for example
     *  because it contains a cycle).
     */
    public String toString(int indentFactor) throws JSONException {
        return toString(indentFactor, 0, 0);
    }


    /**
     * Make a prettyprinted JSON text of this JSONObject.
     * @param indentFactor The number of spaces to add to each level of
     *  indentation.
     * @param indent The indentation of the top level.
     * @return a printable, displayable, transmittable
     *  representation of the object, beginning
     *  with <code>{</code>&nbsp;<small>(left brace)</small> and ending
     *  with <code>}</code>&nbsp;<small>(right brace)</small>.
     * @throws JSONException If the object contains an invalid number, or is
     *  nested too deeply.
     */
    String toString(int indentFactor, int indent) throws JSONException {
        return toString(indentFactor, indent, 0);
    }


    /**
     * Make a prettyprinted JSON text of this JSONObject, which is nested at
     * the given depth.
     * @param indentFactor The number of spaces to add to each level of
     *  indentation.
     * @param indent The indentation of the top level.
     * @param depth The nesting depth of this object (0 for the top level).
     * @return the JSON text.
     * @throws JSONException If the object contains an invalid number, or is
     *  nested too deeply.
     */
    String toString(int indentFactor, int indent, int depth) throws JSONException {
        StringBuilder sb = new StringBuilder();
        appendString(sb, indentFactor, indent, depth);
        return sb.toString();
    }


    /**
     * Append a prettyprinted JSON text of this JSONObject, which is nested at
     * the given depth. Nested objects and arrays are appended to the same
     * builder.
     */
    void appendString(StringBuilder sb, int indentFactor, int indent, int depth) throws JSONException {
        checkSerializationDepth(depth);
        int          i;
        int          n = length();
        if (n == 0) {
            sb.append("{}");
            return;
        }
        Iterator     keys = keys();
        sb.append('{');
        boolean      first = true;
        int          newindent = indent + indentFactor;
        while (keys.hasNext()) {
            Object o = keys.next();
            if (!first) {
                sb.append(",\n");
            } else {
                sb.append('\n');
            }
            first = false;
            for (i = 0; i < newindent; i += 1) {
                sb.append(' ');
            }
            sb.append(quote(o.toString(), escapeForwardSlashAlways));
            sb.append(": ");
            appendValueString(sb, this.myHashMap.get(o), indentFactor,
                    newindent, escapeForwardSlashAlways, depth + 1);
        }
        if (!first) {
            sb.append('\n');
            for (i = 0; i < indent; i += 1) {
                sb.append(' ');
            }
        }
        sb.append('}');
    }


    /**
     * Convert a Java array (e.g. String[] or int[]) into a JSONArray so that it is
     * serialized as a JSON array rather than via its toString() method. Other values
     * are returned unchanged.
     * @param escapeForwardSlash whether the JSONArray escapes forward slashes, as
     *  the object or array holding the Java array does
     */
    static Object wrapJavaArray(Object value, boolean escapeForwardSlash) throws JSONException {
        if (value == null || !value.getClass().isArray()) {
            return value;
        }
        int length = Array.getLength(value);
        List<Object> list = new ArrayList<Object>(length);
        for (int i = 0; i < length; i++) {
            list.add(Array.get(value, i));
        }
        JSONArray array = new JSONArray(list);
        array.setEscapeForwardSlashAlways(escapeForwardSlash);
        return array;
    }


    /**
     * Make a JSON text of an Object value. If the object has an
     * value.toJSONString() method, then that method will be used to produce
     * the JSON text. The method is required to produce a strictly
     * conforming text. If the object does not contain a toJSONString
     * method (which is the most common case), then a text will be
     * produced by the rules.
     * <p>
     * @param value The value to be serialized.
     * @return a printable, displayable, transmittable
     *  representation of the object, beginning
     *  with <code>{</code>&nbsp;<small>(left brace)</small> and ending
     *  with <code>}</code>&nbsp;<small>(right brace)</small>.
     * @throws JSONException If the value is or contains an invalid number,
     *  or is nested too deeply.
     */
    static String valueToString(Object value, boolean escapeForwardSlash) throws JSONException {
        return valueToString(value, escapeForwardSlash, 0);
    }


    /**
     * Make a compact JSON text of an Object value, which is nested at the
     * given depth.
     * @param value The value to be serialized.
     * @param escapeForwardSlash Whether to escape forward slashes in strings.
     * @param depth The nesting depth of the value (0 for the top level).
     * @return the JSON text.
     * @throws JSONException If the value is or contains an invalid number,
     *  or is nested too deeply.
     */
    static String valueToString(Object value, boolean escapeForwardSlash, int depth) throws JSONException {

        if (value == null || value.equals(null)) {
            return "null";
        }
        value = wrapJavaArray(value, escapeForwardSlash);
        if (value instanceof JSONString) {
            String o;
            try {
                o = ((JSONString)value).toJSONString();
            } catch (Exception e) {
                throw new JSONException(e);
            }
            if (o != null) {
                return o;
            }
            throw new JSONException("Bad value from toJSONString: " + o);
        }
        if (value instanceof Number) {
            return numberToString((Number) value);
        }
        if (value instanceof Boolean) {
            return value.toString();
        }
        if (value instanceof JSONObject) {
            return ((JSONObject)value).toCompactString(depth);
        }
        if (value instanceof JSONArray) {
            return ((JSONArray)value).toCompactString(depth);
        }
        return quote(textOf(value, depth), escapeForwardSlash);
    }


    /**
     * Append a compact JSON text of an Object value, which is nested at the
     * given depth, as valueToString makes it. Objects and arrays are appended
     * directly, rather than copied from a string of their own.
     */
    static void appendValueString(StringBuilder sb, Object value, boolean escapeForwardSlash, int depth)
            throws JSONException {
        if (value instanceof JSONObject && !(value instanceof JSONString) && !value.equals(null)) {
            ((JSONObject) value).appendCompactString(sb, depth);
        } else if (value instanceof JSONArray && !(value instanceof JSONString) && !value.equals(null)) {
            ((JSONArray) value).appendCompactString(sb, depth);
        } else {
            sb.append(valueToString(value, escapeForwardSlash, depth));
        }
    }


    /**
     * Make a prettyprinted JSON text of an object value.
     * @param value The value to be serialized.
     * @param indentFactor The number of spaces to add to each level of
     *  indentation.
     * @param indent The indentation of the top level.
     * @return a printable, displayable, transmittable
     *  representation of the object, beginning
     *  with <code>{</code>&nbsp;<small>(left brace)</small> and ending
     *  with <code>}</code>&nbsp;<small>(right brace)</small>.
     * @throws JSONException If the object contains an invalid number, or is
     *  nested too deeply.
     */
     static String valueToString(Object value, int indentFactor, int indent, boolean escapeForwardSlash)
            throws JSONException {
        return valueToString(value, indentFactor, indent, escapeForwardSlash, 0);
    }


    /**
     * Make a prettyprinted JSON text of an object value, which is nested at
     * the given depth.
     * @param value The value to be serialized.
     * @param indentFactor The number of spaces to add to each level of
     *  indentation.
     * @param indent The indentation of the top level.
     * @param escapeForwardSlash Whether to escape forward slashes in strings.
     * @param depth The nesting depth of the value (0 for the top level).
     * @return the JSON text.
     * @throws JSONException If the object contains an invalid number, or is
     *  nested too deeply.
     */
    static String valueToString(Object value, int indentFactor, int indent, boolean escapeForwardSlash,
            int depth) throws JSONException {
        if (value == null || value.equals(null)) {
            return "null";
        }
        value = wrapJavaArray(value, escapeForwardSlash);
        try {
            if (value instanceof JSONString) {
                return ((JSONString)value).toJSONString();
            }
        } catch (Exception e) {
                /* forget about it */
        }
        if (value instanceof Number) {
            return numberToString((Number) value);
        }
        if (value instanceof Boolean) {
            return value.toString();
        }
        if (value instanceof JSONObject) {
            return ((JSONObject)value).toString(indentFactor, indent, depth);
        }
        if (value instanceof JSONArray) {
            return ((JSONArray)value).toString(indentFactor, indent, depth);
        }
        return quote(textOf(value, depth), escapeForwardSlash);
    }


    /**
     * Append a prettyprinted JSON text of an Object value, which is nested at
     * the given depth, as valueToString makes it. Objects and arrays are
     * appended directly, rather than copied from a string of their own.
     */
    static void appendValueString(StringBuilder sb, Object value, int indentFactor, int indent,
            boolean escapeForwardSlash, int depth) throws JSONException {
        if (value instanceof JSONObject && !(value instanceof JSONString) && !value.equals(null)) {
            ((JSONObject) value).appendString(sb, indentFactor, indent, depth);
        } else if (value instanceof JSONArray && !(value instanceof JSONString) && !value.equals(null)) {
            ((JSONArray) value).appendString(sb, indentFactor, indent, depth);
        } else {
            sb.append(valueToString(value, indentFactor, indent, escapeForwardSlash, depth));
        }
    }

    /**
     * Set the new recursion depth limit to prevent stack overflow issues on deeply nested structures. The default
     * value is 500
     * @param newRecursionDepthLimit the new recursion depth limit to set
     */
    public static void setGlobalRecursionDepthLimit(int newRecursionDepthLimit) {
        RECURSION_DEPTH_LIMIT = newRecursionDepthLimit;
    }

    /**
     * Set the new recursion depth limit to prevent stack overflow issues on deeply nested structures. The default
     * value is 500
     * @param newRecursionDepthLimit the new recursion depth limit to set
     */
    @Deprecated
    public void setRecursionDepthLimit(int newRecursionDepthLimit) {
        setGlobalRecursionDepthLimit(newRecursionDepthLimit);
    }

    /**
     * Get the new recursion depth limit to prevent stack overflow issues on deeply nested structures. The default
     * value is 500
     * @return the recursion depth limit
     */
    public static int getGlobalRecursionDepthLimit() {
        return RECURSION_DEPTH_LIMIT;
    }

    /**
     * Get the new recursion depth limit to prevent stack overflow issues on deeply nested structures. The default
     * value is 500
     * @return the recursion depth limit
     */
    @Deprecated
    public int getRecursionDepthLimit() {
        return getGlobalRecursionDepthLimit();
    }

     /**
      * Write the contents of the JSONObject as JSON text to a writer.
      * For compactness, no whitespace is added.
      *
      * @param writer The writer
      * @return The writer.
      * @throws JSONException If writing fails, the object contains an invalid
      *  number, or it is nested more deeply than the global recursion depth
      *  limit (for example because it contains a cycle).
      */
     public Writer write(Writer writer) throws JSONException {
        return write(writer, 0);
     }

     /**
      * Write the contents of the JSONObject, which is nested at the given
      * depth, as JSON text to a writer.
      *
      * @param writer The writer
      * @param depth The nesting depth of this object (0 for the top level).
      * @return The writer.
      * @throws JSONException If writing fails, the object contains an invalid
      *  number, or it is nested too deeply.
      */
     Writer write(Writer writer, int depth) throws JSONException {
        checkSerializationDepth(depth);
        try {
        	int hashMapSize = this.myHashMap.size();

        	boolean dropObjectKeyName = false;
        	if (hashMapSize == 1) {
        		dropObjectKeyName = dropRootElement
        			|| ignoredElements != null && ignoredElements.contains(keys().next());
        	}

            if (!dropObjectKeyName) {
                writer.write('{');
            }

            boolean  b = false;

            Iterator keys = keys();
            while (keys.hasNext()) {
                String k = keys.next().toString();
                Object v = wrapJavaArray(this.myHashMap.get(k), escapeForwardSlashAlways);

                boolean mayBeDropSimpleElement = false;
                if (!dropObjectKeyName) {
                	mayBeDropSimpleElement = hashMapSize > 1
                		&& ignoredElements != null && ignoredElements.contains(k);
                }
                // Only write a separator before an entry that is (at least partly)
                // written, so that dropping the last entry doesn't leave a trailing ','
                if (b && (!mayBeDropSimpleElement || v instanceof JSONObject || v instanceof JSONArray)) {
                    writer.write(',');
                    b = false;
                }
                if (!dropObjectKeyName && !mayBeDropSimpleElement) {
                    writer.write(quote(k, escapeForwardSlashAlways));
                    writer.write(':');
                }

                if (v instanceof JSONObject) {
                    ((JSONObject)v).write(writer, depth + 1);
                } else if (v instanceof JSONArray) {
                    ((JSONArray)v).write(writer, depth + 1);
                } else if (!mayBeDropSimpleElement) {
                	writer.write(valueToString(v, escapeForwardSlashAlways, depth + 1));
                }
                if (!mayBeDropSimpleElement) {
                    b = true;
                }
            }
            if (!dropObjectKeyName) {
                writer.write('}');
            }
            return writer;
        } catch (IOException e) {
            throw new JSONException(e);
        }
     }

     public boolean isEscapeForwardSlashAlways() {
       return escapeForwardSlashAlways;
     }

     public void setEscapeForwardSlashAlways(boolean escapeForwardSlashAlways) {
       this.escapeForwardSlashAlways = escapeForwardSlashAlways;
     }
    
     public Map toMap() {
       return Collections.unmodifiableMap(myHashMap);
     }

}
