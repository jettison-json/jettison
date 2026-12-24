Jettison is a Java library for converting XML to JSON and vice-versa with the help of StAX (https://en.wikipedia.org/wiki/StAX).
It implements XMLStreamWriter and XMLStreamReader and supports Mapped and BadgerFish conventions. Latest release is 1.5.7.

For example, with a Mapped convention, JAXB processes JAXB beans and emits XMLStreamWriter events which are processed by Jettison
with the XML data being converted to JSON. Likewise, when it reads JSON, it reports XMLStreamReader events for JAXB to populate JAXB
beans.

Note improving and supporting the Mapped convention code is the main focus of this project. However the pull requests from 
BadgerFish convention users are welcomed. 

Jettison was originally created by Dan Diephouse and hosted at Codehause.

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

- `JSONObject(Map)` now throws a `JSONException` if the map, or a map nested in it, has a `Collection` or a `Map` as a key. This also applies to the other methods that convert a `Map` or a `Collection`, such as `JSONObject.put(String, Map)` and `JSONArray(Collection)`. Previously such a key was converted with `toString()`, for example to `"[a, b]"`, which could cause a `StackOverflowError` if the key was deeply nested or contained a cycle. To keep the previous behaviour, convert these keys to strings before passing the map to Jettison. Other keys, such as numbers and booleans, are still converted to strings.
- `JSONObject.setRecursionDepthLimit(int)` and `JSONObject.getRecursionDepthLimit()`, deprecated since 1.5.3, have been removed. They looked like settings for one object, but changed and returned the limit for the whole JVM. Call `JSONObject.setGlobalRecursionDepthLimit(int)` and `JSONObject.getGlobalRecursionDepthLimit()` instead, which have the same effect.
- `JSONObject.setGlobalRecursionDepthLimit(int)`, `JSONArray.setGlobalArrayLengthLimit(int)` and `JSONTokener.setGlobalNumberLengthLimit(int)` now throw an `IllegalArgumentException` for a negative limit, and `0` now means no limit, as it already does for the object key limit of `JSONTokener(String, int)`. Previously a negative limit was accepted without an error, and `0` rejected any nested object or array, any array that isn't empty, or any number read as a `BigDecimal`. If you set one of these limits to `0` to be as strict as possible, change it to `1`, because `0` now turns the limit off.
