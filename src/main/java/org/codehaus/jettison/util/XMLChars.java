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
 * Checks the characters of the names, values and text that the readers take
 * from JSON input. A JSON string can hold any character, including the C0
 * control characters and a surrogate that isn't part of a pair, which the Char
 * production of XML 1.0 leaves out. A consumer of the events is given such a
 * character as it is, and a writer puts it into its output as it is, where no
 * parser can read it back, so it has to be rejected rather than reported.
 */
public final class XMLChars {

    private XMLChars() {
    }

    /**
     * Check that a string taken from JSON input holds only characters that can
     * appear in XML.
     * @param value The string to check, which may be null.
     * @param description What the string is, for the error message.
     * @throws XMLStreamException if the string holds a character that XML
     *  cannot represent.
     */
    public static void check(String value, String description) throws XMLStreamException {
        if (value == null) {
            return;
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (isChar(c)) {
                continue;
            }
            // a surrogate pair stands for a character above U+FFFF, which XML allows
            if (Character.isHighSurrogate(c) && i + 1 < value.length()
                && Character.isLowSurrogate(value.charAt(i + 1))) {
                i++;
                continue;
            }
            throw new XMLStreamException("Invalid XML character " + codePoint(c)
                + " in the " + description);
        }
    }

    /*
     * Whether the Char production of XML 1.0 allows the character on its own:
     * tab, newline and carriage return, and the characters from the space up,
     * apart from the surrogates, which stand for a character only as a pair,
     * and U+FFFE and U+FFFF, which are not characters.
     */
    private static boolean isChar(char c) {
        if (c < 0x20) {
            return c == '\t' || c == '\n' || c == '\r';
        }
        return (c < 0xD800 || c > 0xDFFF) && c < 0xFFFE;
    }

    private static String codePoint(char c) {
        StringBuilder sb = new StringBuilder(6).append("U+");
        for (int shift = 12; shift >= 0; shift -= 4) {
            sb.append("0123456789ABCDEF".charAt((c >> shift) & 0xF));
        }
        return sb.toString();
    }
}
