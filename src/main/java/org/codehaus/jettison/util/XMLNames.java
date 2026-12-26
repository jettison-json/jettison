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
 * <p>
 * Only the characters that can end a name or start markup are rejected, not
 * every character that the XML name grammar leaves out, so a key that isn't a
 * valid XML name but can't turn into markup, such as <code>123</code> or
 * <code>a:b</code>, is still read as a name.
 */
public final class XMLNames {

    private XMLNames() {
    }

    /**
     * Check that a name taken from a JSON key can name an element or an
     * attribute without becoming markup.
     * @param name The name to check.
     * @throws XMLStreamException if the name is empty, holds a character
     *  that can end a name or start markup, or holds a character that XML
     *  cannot represent.
     */
    public static void checkName(String name) throws XMLStreamException {
        if (name == null || name.length() == 0 || hasMarkupChar(name)) {
            throw new XMLStreamException("Invalid XML name '" + name + "'");
        }
        XMLChars.check(name, "name");
    }

    /**
     * Check that a namespace prefix taken from a JSON key can be a prefix
     * without becoming markup. The empty prefix, which declares the default
     * namespace, is allowed.
     * @param prefix The prefix to check.
     * @throws XMLStreamException if the prefix holds a character that can end
     *  a name or start markup, or that XML cannot represent.
     */
    public static void checkPrefix(String prefix) throws XMLStreamException {
        if (prefix == null || hasMarkupChar(prefix)) {
            throw new XMLStreamException("Invalid XML namespace prefix '" + prefix + "'");
        }
        XMLChars.check(prefix, "namespace prefix");
    }

    private static boolean hasMarkupChar(String name) {
        for (int i = 0; i < name.length(); i++) {
            if (isMarkupChar(name.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    /*
     * Whether the character can end a name, so that the rest of a key becomes
     * attributes, or start markup of its own.
     */
    private static boolean isMarkupChar(char c) {
        switch (c) {
        case '<':
        case '>':
        case '&':
        case '"':
        case '\'':
        case '=':
        case '/':
        case '!':
        case '?':
            return true;
        default:
            return Character.isWhitespace(c) || Character.isSpaceChar(c)
                || Character.isISOControl(c);
        }
    }
}
