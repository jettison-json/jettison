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
package org.codehaus.jettison.util;

import javax.xml.stream.XMLStreamException;

/**
 * Checks the element names, attribute names and namespace prefixes that the
 * readers take from the keys of JSON input. A consumer of the XML events is
 * given a name as it is, and a writer puts it into its output as it is, so a
 * key that holds the markup of a tag has to be rejected rather than written
 * out: a key such as <code>a x="1"</code> would otherwise add an attribute to
 * the element it names, and <code>a&gt;&lt;b</code> would add an element.
 */
public final class XMLNames {

    private XMLNames() {
    }

    /**
     * Check that a name taken from a JSON key can name an element or an
     * attribute.
     * @param name The name to check.
     * @throws XMLStreamException if the name can't be an XML name.
     */
    public static void checkName(String name) throws XMLStreamException {
        if (!isName(name)) {
            throw new XMLStreamException("Invalid XML name '" + name + "'");
        }
    }

    /**
     * Check that a namespace prefix taken from a JSON key can be a prefix.
     * The empty prefix, which declares the default namespace, is allowed.
     * @param prefix The prefix to check.
     * @throws XMLStreamException if the prefix is neither empty nor a name.
     */
    public static void checkPrefix(String prefix) throws XMLStreamException {
        if (prefix == null || (prefix.length() > 0 && !isName(prefix))) {
            throw new XMLStreamException("Invalid XML namespace prefix '" + prefix + "'");
        }
    }

    /*
     * Whether the text is an NCName, as the XML 1.0 (Fifth Edition) grammar
     * and Namespaces in XML give one, with the markers of the conventions
     * allowed as well.
     */
    private static boolean isName(String name) {
        if (name == null || name.length() == 0) {
            return false;
        }
        for (int i = 0; i < name.length(); ) {
            int c = name.codePointAt(i);
            if (!isMarker(c) && (i == 0 ? !isNameStartChar(c) : !isNameChar(c))) {
                return false;
            }
            i += Character.charCount(c);
        }
        return true;
    }

    /*
     * The characters that mark the text ('$') and the attributes ('@') of an
     * element. A reader reports such a key as a name when the configuration
     * turns its marker off (setValueKey(null), setSupressAtAttributes(true)),
     * so a name may hold them. Neither can be the markup of a tag.
     */
    private static boolean isMarker(int c) {
        return c == '$' || c == '@';
    }

    // NameStartChar, without ':'
    private static boolean isNameStartChar(int c) {
        return c >= 'a' && c <= 'z'
            || c >= 'A' && c <= 'Z'
            || c == '_'
            || c >= 0xC0 && c <= 0xD6
            || c >= 0xD8 && c <= 0xF6
            || c >= 0xF8 && c <= 0x2FF
            || c >= 0x370 && c <= 0x37D
            || c >= 0x37F && c <= 0x1FFF
            || c >= 0x200C && c <= 0x200D
            || c >= 0x2070 && c <= 0x218F
            || c >= 0x2C00 && c <= 0x2FEF
            || c >= 0x3001 && c <= 0xD7FF
            || c >= 0xF900 && c <= 0xFDCF
            || c >= 0xFDF0 && c <= 0xFFFD
            || c >= 0x10000 && c <= 0xEFFFF;
    }

    // NameChar, without ':'
    private static boolean isNameChar(int c) {
        return isNameStartChar(c)
            || c == '-'
            || c == '.'
            || c >= '0' && c <= '9'
            || c == 0xB7
            || c >= 0x300 && c <= 0x36F
            || c >= 0x203F && c <= 0x2040;
    }
}
