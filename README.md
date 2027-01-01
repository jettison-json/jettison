Jettison is a Java library for converting XML to JSON and vice-versa with the help of StAX (https://en.wikipedia.org/wiki/StAX).
It implements XMLStreamWriter and XMLStreamReader and supports Mapped and BadgerFish conventions. Latest release is 1.5.8.

For example, with a Mapped convention, JAXB processes JAXB beans and emits XMLStreamWriter events which are processed by Jettison
with the XML data being converted to JSON. Likewise, when it reads JSON, it reports XMLStreamReader events for JAXB to populate JAXB
beans.

Note improving and supporting the Mapped convention code is the main focus of this project. However the pull requests from 
BadgerFish convention users are welcomed. 

Jettison was originally created by Dan Diephouse and hosted at Codehause.

## Preserving decimal text in the Mapped convention

By default, `<version>1.0</version>` becomes `{"version":1}` and reads back as `1`.
Enable `setPreserveDecimalText(true)` on a `DefaultConverter` to write `{"version":"1.0"}`
and read back the original text. Values such as `1.5` and `1.0E7` still become JSON numbers.

```java
DefaultConverter converter = new DefaultConverter();
converter.setPreserveDecimalText(true);
Configuration config = new Configuration();
config.setTypeConverter(converter);
MappedXMLOutputFactory factory = new MappedXMLOutputFactory(config);
```

## Security limits

Jettison includes default parser safety limits to help prevent excessive memory/stack usage from deeply nested or extremely large JSON payloads:

- Default recursion depth limit: `500` (configured in `JSONObject`).
- Default `JSONArray` length limit: `1,000,000` elements.

These can be adjusted globally at application startup:

- `JSONObject.setGlobalRecursionDepthLimit(int)`
- `JSONArray.setGlobalArrayLengthLimit(int)`

A limit of `0` means no limit. A negative limit is rejected with an `IllegalArgumentException`.

## Release notes

### Next release

- If the class named by the `jettison.mapped.typeconverter.class` system property can't be created, creating a `Configuration` now throws an `IllegalStateException` that names the property and the class. Previously the first use failed with an `ExceptionInInitializerError` and every later one with a `NoClassDefFoundError`. The property is now read each time a default converter is created, so a corrected value takes effect without restarting the JVM (#256).

- `Configuration.setIgnoreEmptyArrayValues(true)` now leaves empty values out of the whole array for elements serialized as arrays. Previously it only applied to the first item, so later empty strings, and nulls when `writeNullAsString` is `false`, were still written. Arrays can now be shorter for users who enable this option, including through the `JSONProvider` of Apache CXF. The option is off by default, and the default output is unchanged.

- The Mapped and BadgerFish input factories now return a working filtered reader from `createFilteredReader(XMLStreamReader, StreamFilter)` instead of `null` (#258).

- A `Collection` or a `Map` that is put as an `Object`, for example with `JSONObject.put(String, Object)`, `accumulate`, `append` or `JSONArray.put(Object)`, is now covered by the recursion depth limit when it is converted to text. If it is nested too deeply or contains a cycle, `toString(int)`, `write(Writer)` and `getString` throw a `JSONException`, `toString()` returns `null` and `optString` returns the default value. The Mapped and BadgerFish readers throw an `XMLStreamException`, or a `JSONException` from their constructors, if they read such a value from a `JSONObject`. Previously this could cause a `StackOverflowError`. The text written for other values is unchanged.

- `JSONObject(Map)` now throws a `JSONException` if the map, or a map nested in it, has a `Collection` or a `Map` as a key. This also applies to the other methods that convert a `Map` or a `Collection`, such as `JSONObject.put(String, Map)` and `JSONArray(Collection)`. Previously such a key was converted with `toString()`, for example to `"[a, b]"`, which could cause a `StackOverflowError` if the key was deeply nested or contained a cycle. To keep the previous behaviour, convert these keys to strings before passing the map to Jettison. Other keys, such as numbers and booleans, are still converted to strings.

- Configuration.setAttributesAsElements now accepts String entries as well as QName entries, and throws an IllegalArgumentException for anything else when the MappedNamespaceConvention is created. Listed attributes that are written without a namespace, for example with writeAttribute("a", "1"), are now written as elements. Previously they were written as attributes, for example "@a".

- The Mapped and BadgerFish input factories now preserve the supplied `systemId` in reader locations and in the location of malformed JSON errors, without resolving or opening it (#280).

- `JSONObject.setRecursionDepthLimit(int)` and `JSONObject.getRecursionDepthLimit()`, deprecated since 1.5.3, have been removed. They looked like settings for one object, but changed and returned the limit for the whole JVM. Call `JSONObject.setGlobalRecursionDepthLimit(int)` and `JSONObject.getGlobalRecursionDepthLimit()` instead, which have the same effect.

- `JSONObject.setGlobalRecursionDepthLimit(int)`, `JSONArray.setGlobalArrayLengthLimit(int)` and `JSONTokener.setGlobalNumberLengthLimit(int)` now throw an `IllegalArgumentException` for a negative limit, and `0` now means no limit, as it already does for the object key limit of `JSONTokener(String, int)`. Previously a negative limit was accepted without an error, and `0` rejected any nested object or array, any array that isn't empty, or any number read as a `BigDecimal`. If you set one of these limits to `0` to be as strict as possible, change it to `1`, because `0` now turns the limit off.
