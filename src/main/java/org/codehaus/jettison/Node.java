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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;

import javax.xml.namespace.QName;
import javax.xml.stream.XMLStreamException;

import org.codehaus.jettison.json.JSONArray;
import org.codehaus.jettison.json.JSONException;
import org.codehaus.jettison.json.JSONObject;


public class Node {
    
    JSONObject object;
    Map attributes;
    Map namespaces;
    Iterator keys;
    // the keys of the JSON object read as attributes or namespace declarations,
    // in the order they were skipped: a String for one key, a String[] for two,
    // which is as many as most elements have, and a list for more
    Object skippedKeys;
    QName name;
    JSONArray array;
    int arrayIndex;
    String currentKey;
    Node parent;
    // The indexes and caches that most nodes never need are kept in an object
    // created when first needed, and the chain for a node created with
    // Node(Node, JSONObject), as the BadgerFish writer creates them, in one
    // created only for such a node, when a namespace lookup first needs it,
    // so that they don't make every node bigger.
    // When the attribute index is the only one needed, as it is for most
    // elements read, the index itself is kept here, rather than in a Caches.
    private Object caches;
    // the chain, or PENDING for a node created with Node(Node, JSONObject) until
    // its chain is needed, or UNLINKED for one whose chain of parents includes
    // a node created otherwise that has a parent
    Link link;
    // whether the namespace map was given by a caller, which can change it
    // without telling the node; on the root of a chain, whether that's so for
    // a node in the chain, and then the nearest node declaring namespaces
    // isn't kept
    private boolean namespacesSetByCaller;

    private static final class Caches {
        // The attribute names and namespace prefixes in map order, so that the
        // indexed accessors used by StAX consumers don't walk the maps on every
        // call, which made reading all the attributes of an element quadratic;
        // the attribute names are followed by the map they were taken from
        Object[] attributeNames;
        Object[] namespacePrefixes;
        Map indexedNamespaces;
        // The prefixes declared on the node for each namespace URI, and the
        // sequences of prefixes in scope at the node for the URIs looked up, so
        // that NamespaceContext lookups don't scan every declaration in scope
        Map prefixesByUri;
        Map indexedPrefixesByUri;
        int indexedPrefixesByUriSize;
        Map prefixesInScope;
        Map indexedPrefixesInScope;
        int indexedPrefixesInScopeSize;
        // for a node in a chain, the version of the chain's declarations they
        // were found for
        int prefixesInScopeVersion;
    }

    // The node at the bottom of a node's chain of parents and its depth in the
    // chain, so that XsonNamespaceContext can check in constant time that the
    // nodes of a stack are linked, and the nearest node in the chain that
    // declares namespaces, kept for the version of the namespace declarations
    // in the chain (on the root's link) in which it was found, so that finding
    // the prefixes in scope doesn't walk up the chain for every lookup
    static class Link {
        final Node root;
        final int depth;
        Node declaringNode;
        int declaringNodeVersion = -1;

        Link(Node root, int depth) {
            this.root = root;
            this.depth = depth;
        }
    }

    // The link of the root of a chain, with the version of the namespace
    // declarations in the chain, which changes with every declaration, and
    // the depths in the chain at which they've changed, so that the prefixes
    // in scope kept at a node are found again only when a declaration at the
    // node or an enclosing node has changed since. A document is written by
    // declaring namespaces on the innermost element, which doesn't change
    // the prefixes in scope at the enclosing elements.
    static final class RootLink extends Link {
        int namespacesVersion;
        // the versions of the latest changes at each depth that no later
        // change at the same or a lower depth supersedes: the depths and the
        // versions both increase
        private int[] changeDepths;
        private int[] changeVersions;
        private int changes;

        RootLink(Node root) {
            super(root, 0);
        }

        void changed(int depth) {
            namespacesVersion++;
            int n = changes;
            while (n > 0 && changeDepths[n - 1] >= depth) {
                n--;
            }
            if (changeDepths == null) {
                changeDepths = new int[4];
                changeVersions = new int[4];
            } else if (n == changeDepths.length) {
                changeDepths = Arrays.copyOf(changeDepths, n * 2);
                changeVersions = Arrays.copyOf(changeVersions, n * 2);
            }
            changeDepths[n] = depth;
            changeVersions[n] = namespacesVersion;
            changes = n + 1;
        }

        // whether a declaration at the given depth or a lower one has changed
        // since the given version
        boolean changedSince(int depth, int version) {
            // the latest change at the depth or a lower one is the last one
            // at a depth no greater than it
            int low = 0;
            int high = changes - 1;
            int found = -1;
            while (low <= high) {
                int mid = (low + high) >>> 1;
                if (changeDepths[mid] <= depth) {
                    found = mid;
                    low = mid + 1;
                } else {
                    high = mid - 1;
                }
            }
            return found >= 0 && changeVersions[found] > version;
        }
    }

    private static final Link PENDING = new Link(null, -1);
    private static final Link UNLINKED = new Link(null, -1);

    // The node's chain, or null if it has none. The chain of a node created with
    // Node(Node, JSONObject) is made when it's first needed, which for the
    // BadgerFish writer is when a namespace is looked up, so that writing a
    // document without namespaces doesn't make one for every element. It's
    // made from the nearest enclosing node that has one, and also made for the
    // nodes in between, so that in a document written from the top down it's
    // made in constant time.
    Link link() {
        Link l = link;
        if (l == PENDING) {
            return makeLink();
        }
        return l == UNLINKED ? null : l;
    }

    private Link makeLink() {
        // find the nearest enclosing node with a chain, or the root of the chain
        Node anchor;
        int steps = 0;
        Node node = this;
        while (true) {
            steps++;
            Node p = node.parent;
            if (p == null) {
                // a node created with Node(null, JSONObject) is the root
                node.link = new RootLink(node);
                anchor = node;
                steps--;
                break;
            }
            Link pl = p.link;
            if (pl == PENDING) {
                node = p;
            } else if (pl != null && pl != UNLINKED) {
                anchor = p;
                break;
            } else if (pl == null && p.parent == null) {
                // e.g. a node for an enclosing element, which a caller created: make
                // it the root of the chain, so that its namespace changes are seen
                p.link = new RootLink(p);
                anchor = p;
                break;
            } else {
                // the chain is broken by a node created otherwise
                for (Node n = this; n != p; n = n.parent) {
                    n.link = UNLINKED;
                }
                return null;
            }
        }
        Node root = anchor.link.root;
        int depth = anchor.link.depth + steps;
        for (Node n = this; n != anchor; n = n.parent) {
            n.link = new Link(root, depth--);
            if (n.namespacesSetByCaller) {
                root.namespacesSetByCaller = true;
            }
        }
        return link;
    }

    private Caches caches() {
        Object c = caches;
        if (c instanceof Caches) {
            return (Caches) c;
        }
        Caches created = new Caches();
        created.attributeNames = (Object[]) c;
        caches = created;
        return created;
    }
    
    public Node(Node parent, String name, JSONObject object, Convention con) 
        throws JSONException, XMLStreamException {
        this.parent = parent;
        this.object = object;
        
        /* Should really use a _Linked_ HashMap to preserve
         * ordering (insert order) -- regular one has arbitrary ordering.
         * But there are some funky dependencies within unit tests
         * that will fail right now, need to investigate that bit more
         */
        this.namespaces = new LinkedHashMap();
        this.attributes = new AttributeMap();
        
        con.processAttributesAndNamespaces(this, object);
        
        keys = skippedKeys == null ? object.keys() : keysNotSkipped(object, skippedKeys);

        this.name = con.createQName(name, this);
    }

    public Node(String name, Convention con) throws XMLStreamException {
        this(null, name, con);
    }

    /**
     * Create a node for an element nested in the element of the given parent
     * node, so that the namespace declarations of the parent are in scope, for
     * an element whose content isn't a JSON object of its own, such as one
     * holding an array.
     */
    public Node(Node parent, String name, Convention con) throws XMLStreamException {
        this.parent = parent;
        this.namespaces = new HashMap();
        this.attributes = new HashMap();
        this.name = con.createQName(name, this);
    }

    public Node(JSONObject object) {
        this.object = object;
        this.namespaces = new HashMap();
        this.attributes = new HashMap();
    }

    /**
     * Create a node for an element nested in the element of the given parent
     * node, so that the namespace declarations of the parent are in scope.
     */
    public Node(Node parent, JSONObject object) {
        this(object);
        this.parent = parent;
        link = PENDING;
    }

    public int getNamespaceCount() {
        return namespaces.size();
    }

    public String getNamespaceURI(String prefix) {
        String result = (String) namespaces.get(prefix);
        if (result == null && parent != null) {
            result = parent.getNamespaceURI(prefix);
        }
        return result;
    }

    public String getNamespaceURI(int index) {
        if (index < 0 || index >= getNamespaceCount()) {
            throw new IllegalArgumentException("Illegal index: element has "+getNamespaceCount()+" namespace declarations");
        }
        Object ns = namespaces.get(namespacePrefixes()[index]);
        return ns == null ? "" : ns.toString();
    }

    public String getNamespacePrefix(String URI) {
        String result = null;
        for (Iterator nsItr = namespaces.entrySet().iterator(); nsItr.hasNext();) {
            Map.Entry e = (Map.Entry) nsItr.next();
            if (e.getValue().equals(URI)) {
                result = (String) e.getKey();
            }
        }
        if (result == null && parent != null) {
            result = parent.getNamespacePrefix(URI);
        }
        return result;
    }

    public String getNamespacePrefix(int index) {
        if (index < 0 || index >= getNamespaceCount()) {
            throw new IllegalArgumentException("Illegal index: element has "+getNamespaceCount()+" namespace declarations");
        }
        return namespacePrefixes()[index].toString();
    }

    /**
     * Set the namespace declarations of this node, mapping each prefix to its
     * namespace URI. The map is used as it is, not copied. The node keeps
     * indexes and the prefixes in scope found by lookups, so the map shouldn't
     * be changed afterwards: lookups at this node and the nodes nested in it,
     * including those of a NamespaceContext, and the indexed accessors such
     * as getNamespacePrefix(int), may not see the change. To change the
     * declarations, call setNamespace(String, String), or call this method
     * again with the changed map.
     */
    public void setNamespaces(Map namespaces) {
        this.namespaces = namespaces;
        // the caller can change the map without telling the node
        namespacesSetByCaller = true;
        if (link != null && link.root != null) {
            link.root.namespacesSetByCaller = true;
        }
        namespacesChanged();
    }

    public void setNamespace(String prefix, String uri) {
        namespaces.put(prefix, uri);
        namespacesChanged();
    }

    private void namespacesChanged() {
        if (caches instanceof Caches) {
            Caches c = (Caches) caches;
            c.namespacePrefixes = null;
            c.prefixesByUri = null;
            c.prefixesInScope = null;
        }
        if (link != null && link.root != null) {
            ((RootLink) link.root.link).changed(link.depth);
        }
    }

    public Map getAttributes() {
        return attributes;
    }

    /**
     * Create the name of an attribute, to set with setAttribute(). It equals
     * new QName(namespaceURI, localPart), and is kept in the attribute map as
     * it is, whereas another QName is copied.
     */
    public static QName createAttributeName(String namespaceURI, String localPart) {
        return new AttributeName(namespaceURI, localPart);
    }

    public void setAttribute(QName name, String value) {
        if (attributes instanceof AttributeMap) {
            ((AttributeMap) attributes).putName(AttributeName.of(name), value);
        } else {
            attributes.put(AttributeName.of(name), value);
        }
        if (caches instanceof Caches) {
            ((Caches) caches).attributeNames = null;
        } else {
            caches = null;
        }
    }

    /**
     * Get the name of the attribute at the given index, in the iteration order
     * of the attribute map. A negative index gives null, and an index past the
     * last attribute throws a NoSuchElementException.
     */
    QName getAttributeName(int index) {
        if (index < 0) {
            return null;
        }
        Object[] names = attributeNames();
        if (index >= names.length - 1) {
            throw new NoSuchElementException();
        }
        return (QName) names[index];
    }

    /**
     * Get the value of the attribute at the given index, in the iteration order
     * of the attribute map. A negative index gives null, and an index past the
     * last attribute throws a NoSuchElementException.
     */
    String getAttributeValue(int index) {
        QName name = getAttributeName(index);
        return name == null ? null : (String) attributes.get(name);
    }

    // The maps are normally filled in before the node is read, but they're
    // exposed, so rebuild the arrays if a map has been replaced or resized
    private Object[] attributeNames() {
        Object c = caches;
        Object[] names = c instanceof Caches ? ((Caches) c).attributeNames : (Object[]) c;
        int size = attributes.size();
        if (names == null || names.length != size + 1 || names[size] != attributes) {
            names = new Object[size + 1];
            int i = 0;
            for (Iterator itr = attributes.keySet().iterator(); itr.hasNext() && i < size;) {
                names[i++] = itr.next();
            }
            names[size] = attributes;
            if (c instanceof Caches) {
                ((Caches) c).attributeNames = names;
            } else {
                caches = names;
            }
        }
        return names;
    }

    /**
     * Get the prefixes in scope at this node that are bound to the given
     * namespace URI: those declared on this node, in declaration order,
     * followed by those in scope at the parent that aren't redeclared here.
     * The sequence is built lazily, so finding the first prefix doesn't
     * require finding them all.
     */
    PrefixSequence getPrefixesInScope(String uri) {
        // the prefixes in scope are those of the nearest node that declares any,
        // as nothing is declared or redeclared in between; this and the sequences
        // don't recurse through the ancestors, as the nesting isn't limited
        Node node;
        Link l = link();
        if (l != null && !l.root.namespacesSetByCaller) {
            node = declaringNode();
            if (node == null) {
                return PrefixSequence.EMPTY;
            }
        } else {
            node = this;
            while (node.namespaces.isEmpty()) {
                node = node.parent;
                if (node == null) {
                    return PrefixSequence.EMPTY;
                }
            }
        }
        return node.declaringPrefixesInScope(uri, l == null ? null : (RootLink) l.root.link);
    }

    // The nearest node in the chain from this node that declares namespaces, or
    // null, for a node with a linked root. It's kept until a namespace declaration
    // in the chain changes, and found from the parent's when the parent's is
    // current, so that in a document read or written from the top down it's found
    // in constant time.
    private Node declaringNode() {
        if (!namespaces.isEmpty()) {
            return this;
        }
        Link link = this.link;
        Node root = link.root;
        int version = ((RootLink) root.link).namespacesVersion;
        if (link.declaringNodeVersion != version) {
            Node found = null;
            Node stop = null;
            for (Node node = parent; node != null; node = node.parent) {
                if (!node.namespaces.isEmpty()) {
                    found = node;
                    stop = node;
                    break;
                }
                Link l = node.link;
                if (l != null && l.root == root && l.declaringNodeVersion == version) {
                    found = l.declaringNode;
                    stop = node;
                    break;
                }
            }
            // keep it for the enclosing nodes passed, too, so that the next node
            // nested in them finds it from its parent, even if they had no lookups
            for (Node node = this; node != stop; node = node.parent) {
                Link l = node.link;
                if (l != null && l.root == root) {
                    l.declaringNode = found;
                    l.declaringNodeVersion = version;
                }
            }
        }
        return link.declaringNode;
    }

    // The prefixes in scope for the URI at this node, which declares namespaces,
    // kept for later lookups. For a node in a chain, they're found again if a
    // declaration at the node or an enclosing node has changed since, as the
    // prefixes in scope at the parent are part of them.
    private PrefixSequence declaringPrefixesInScope(String uri, RootLink chain) {
        Caches c = caches();
        boolean current = c.prefixesInScope != null && c.indexedPrefixesInScope == namespaces
            && c.indexedPrefixesInScopeSize == namespaces.size();
        if (current && chain != null && c.prefixesInScopeVersion != chain.namespacesVersion) {
            // a declaration in the chain has changed since; unless it's at the
            // node or an enclosing node, they're still current for this version
            if (chain.changedSince(link.depth, c.prefixesInScopeVersion)) {
                current = false;
            } else {
                c.prefixesInScopeVersion = chain.namespacesVersion;
            }
        }
        if (!current) {
            c.prefixesInScope = new HashMap(4);
            c.indexedPrefixesInScope = namespaces;
            c.indexedPrefixesInScopeSize = namespaces.size();
            c.prefixesInScopeVersion = chain == null ? 0 : chain.namespacesVersion;
        }
        PrefixSequence sequence = (PrefixSequence) c.prefixesInScope.get(uri);
        if (sequence == null) {
            sequence = new PrefixSequence(this, uri);
            c.prefixesInScope.put(uri, sequence);
        }
        return sequence;
    }

    // The prefixes declared on this node for the URI, as getNamespaceURI(int)
    // reports their URIs
    private Iterator declaredPrefixes(String uri) {
        if (namespaces.size() <= SMALL_NAMESPACE_COUNT) {
            // cheaper to scan a few declarations than to index them
            ArrayList prefixes = null;
            for (Iterator itr = namespaces.entrySet().iterator(); itr.hasNext();) {
                Map.Entry e = (Map.Entry) itr.next();
                String value = e.getValue() == null ? "" : e.getValue().toString();
                if (value.equals(uri)) {
                    if (prefixes == null) {
                        prefixes = new ArrayList(1);
                    }
                    prefixes.add(e.getKey().toString());
                }
            }
            return prefixes == null ? EMPTY_ITERATOR : prefixes.iterator();
        }
        Caches c = caches();
        if (c.prefixesByUri == null || c.indexedPrefixesByUri != namespaces
            || c.indexedPrefixesByUriSize != namespaces.size()) {
            Map prefixesByUri = new HashMap();
            c.prefixesByUri = prefixesByUri;
            c.indexedPrefixesByUri = namespaces;
            c.indexedPrefixesByUriSize = namespaces.size();
            for (Iterator itr = namespaces.entrySet().iterator(); itr.hasNext();) {
                Map.Entry e = (Map.Entry) itr.next();
                String value = e.getValue() == null ? "" : e.getValue().toString();
                ArrayList prefixes = (ArrayList) prefixesByUri.get(value);
                if (prefixes == null) {
                    prefixes = new ArrayList(1);
                    prefixesByUri.put(value, prefixes);
                }
                prefixes.add(e.getKey().toString());
            }
        }
        ArrayList prefixes = (ArrayList) c.prefixesByUri.get(uri);
        return prefixes == null ? EMPTY_ITERATOR : prefixes.iterator();
    }

    private static final Iterator EMPTY_ITERATOR = new ArrayList(0).iterator();

    private static final int SMALL_NAMESPACE_COUNT = 8;

    /**
     * The prefixes in scope at a node for a namespace URI, found as they're
     * needed and kept for later lookups at the node and its descendants.
     */
    static final class PrefixSequence {
        static final PrefixSequence EMPTY = new PrefixSequence(null, null);

        private final Node node;
        private final String uri;
        private final ArrayList prefixes = new ArrayList(2);
        private Iterator declared;
        private PrefixSequence inherited;
        private int inheritedIndex;
        private boolean complete;

        PrefixSequence(Node node, String uri) {
            this.node = node;
            this.uri = uri;
            this.complete = node == null;
        }

        /**
         * Get the prefix at the given position, or null if there are no more.
         */
        String get(int index) {
            if (prefixes.size() <= index && !complete) {
                find(index);
            }
            return index < prefixes.size() ? (String) prefixes.get(index) : null;
        }

        // Find prefixes until there's one at the index, or there are no more. A
        // sequence that needs the next prefix of the parent's sequence waits on
        // a stack while that sequence finds it, rather than calling it.
        private void find(int index) {
            ArrayList waiting = null;
            PrefixSequence sequence = this;
            while (prefixes.size() <= index && !complete) {
                if (sequence.needsInherited()) {
                    if (waiting == null) {
                        waiting = new ArrayList();
                    }
                    waiting.add(sequence);
                    sequence = sequence.inherited;
                } else {
                    sequence.step();
                    if (waiting != null && !waiting.isEmpty()
                        && !((PrefixSequence) waiting.get(waiting.size() - 1)).needsInherited()) {
                        sequence = (PrefixSequence) waiting.remove(waiting.size() - 1);
                    }
                }
            }
        }

        // Whether the next prefix depends on a prefix of the parent's sequence
        // that hasn't been found yet
        private boolean needsInherited() {
            if (complete) {
                return false;
            }
            if (declared == null) {
                declared = node.declaredPrefixes(uri);
            }
            if (declared.hasNext()) {
                return false;
            }
            if (inherited == null) {
                inherited = node.parent == null ? EMPTY : node.parent.getPrefixesInScope(uri);
            }
            return inheritedIndex >= inherited.prefixes.size() && !inherited.complete;
        }

        // Consider one declared or inherited prefix, or complete the sequence if
        // there are no more; needsInherited() must be false
        private void step() {
            // a prefix declared on the node is in scope for the URI if looking
            // it up from the node gives the URI
            if (declared.hasNext()) {
                String prefix = (String) declared.next();
                // the declared prefixes are distinct
                if (uri.equals(lookUp(node, prefix))) {
                    prefixes.add(prefix);
                }
                return;
            }
            // a prefix in scope at the parent is in scope here unless it's bound
            // here, as looking it up from here then gives the same URI
            if (inheritedIndex >= inherited.prefixes.size()) {
                complete = true;
                return;
            }
            String prefix = (String) inherited.prefixes.get(inheritedIndex++);
            if (node.namespaces.get(prefix) == null
                // a prefix declared here with no URI is looked up from the parent,
                // so it may have been found among the declared prefixes already
                && !(node.namespaces.containsKey(prefix) && prefixes.contains(prefix))) {
                prefixes.add(prefix);
            }
        }

        // getNamespaceURI(prefix) of the node, without recursing
        private static String lookUp(Node node, String prefix) {
            for (Node n = node; n != null; n = n.parent) {
                String uri = (String) n.namespaces.get(prefix);
                if (uri != null) {
                    return uri;
                }
            }
            return null;
        }
    }

    /**
     * The name of an attribute, as a key of the attribute map. Attribute names
     * come from the input, and can be chosen so that their hash codes collide.
     * A HashMap keeps colliding keys in a tree if they're Comparable, which
     * QName isn't, so that otherwise each lookup scans the colliding keys and
     * reading an element is quadratic in its number of attributes. As equals()
     * and hashCode() of QName are final, the name equals the QName it's made
     * from, so the map is used as before.
     */
    static final class AttributeName extends QName implements Comparable<AttributeName> {
        private static final long serialVersionUID = 1L;

        private AttributeName(QName name) {
            super(name.getNamespaceURI(), name.getLocalPart(), name.getPrefix());
        }

        private AttributeName(String namespaceURI, String localPart) {
            super(namespaceURI, localPart);
        }

        static QName of(QName name) {
            return name == null || name instanceof AttributeName ? name : new AttributeName(name);
        }

        public int compareTo(AttributeName other) {
            // the same fields as equals()
            int result = getNamespaceURI().compareTo(other.getNamespaceURI());
            return result != 0 ? result : getLocalPart().compareTo(other.getLocalPart());
        }
    }

    /**
     * The attribute map of a node read from JSON input, which is exposed by
     * getAttributes(). It keeps the names as AttributeNames, and looks names
     * up as AttributeNames, so that callers using a plain QName also get the
     * protection against colliding hash codes. As the names equal the QNames
     * they're made from, the map behaves as a LinkedHashMap of QNames.
     */
    static final class AttributeMap extends LinkedHashMap {
        private static final long serialVersionUID = 1L;

        private static Object key(Object key) {
            return key instanceof QName ? AttributeName.of((QName) key) : key;
        }

        @Override
        public Object get(Object key) {
            return super.get(key(key));
        }

        @Override
        public Object getOrDefault(Object key, Object defaultValue) {
            return super.getOrDefault(key(key), defaultValue);
        }

        @Override
        public boolean containsKey(Object key) {
            return super.containsKey(key(key));
        }

        @Override
        public Object put(Object key, Object value) {
            return super.put(key(key), value);
        }

        // put a name that's already an AttributeName
        void putName(QName name, Object value) {
            super.put(name, value);
        }

        @Override
        public Object putIfAbsent(Object key, Object value) {
            return super.putIfAbsent(key(key), value);
        }

        @Override
        public void putAll(Map map) {
            for (Iterator itr = map.entrySet().iterator(); itr.hasNext();) {
                Map.Entry e = (Map.Entry) itr.next();
                put(e.getKey(), e.getValue());
            }
        }

        @Override
        public Object remove(Object key) {
            return super.remove(key(key));
        }
    }

    private Object[] namespacePrefixes() {
        Caches c = caches();
        if (c.namespacePrefixes == null || c.indexedNamespaces != namespaces
            || c.namespacePrefixes.length != namespaces.size()) {
            c.namespacePrefixes = namespaces.keySet().toArray();
            c.indexedNamespaces = namespaces;
        }
        return c.namespacePrefixes;
    }

    public Iterator getKeys() {
        return keys;
    }

    /**
     * Mark a key of the JSON object of this node as processed by the convention,
     * e.g. as an attribute or a namespace declaration, so that it isn't returned
     * by getKeys() as a child element. The JSON object itself isn't modified.
     */
    public void skipKey(String key) {
        if (key == null) {
            // no key of a JSON object is null
            return;
        }
        // usually only a few keys are skipped per object, so keep them compactly
        Object skipped = skippedKeys;
        if (skipped == null) {
            skippedKeys = key;
        } else if (skipped instanceof String) {
            skippedKeys = new String[] {(String) skipped, key};
        } else if (skipped instanceof String[]) {
            String[] pair = (String[]) skipped;
            ArrayList list = new ArrayList(4);
            list.add(pair[0]);
            list.add(pair[1]);
            list.add(key);
            skippedKeys = list;
        } else {
            ((ArrayList) skipped).add(key);
        }
    }

    private static int skippedKeyCount(Object skipped) {
        return skipped instanceof String ? 1
            : skipped instanceof String[] ? 2 : ((ArrayList) skipped).size();
    }

    private static Object skippedKey(Object skipped, int index) {
        return skipped instanceof String ? skipped
            : skipped instanceof String[] ? ((String[]) skipped)[index] : ((ArrayList) skipped).get(index);
    }

    // The keys of the object that weren't skipped, in the object's order. The
    // conventions skip keys in that order, and attributes usually come first,
    // so if the skipped keys are the first keys of the object, the object's
    // own iterator is returned once it's past them, rather than one that
    // checks every key.
    private static Iterator keysNotSkipped(JSONObject object, Object skipped) {
        int count = skippedKeyCount(skipped);
        Iterator itr = object.keys();
        int matched = 0;
        while (matched < count && itr.hasNext()
            && itr.next().equals(skippedKey(skipped, matched))) {
            matched++;
        }
        if (matched == count) {
            return itr;
        }
        if (count > SKIPPED_KEYS_LIST_LIMIT) {
            // contains() on a list is linear, so an object with many attributes
            // would make reading it quadratic
            skipped = new HashSet((ArrayList) skipped);
        }
        return new SkippingIterator(object.keys(), skipped);
    }

    private static final int SKIPPED_KEYS_LIST_LIMIT = 8;

    private static class SkippingIterator implements Iterator {
        private final Iterator delegate;
        // a String, a String[] of two or a collection, as in skippedKeys
        private final Object skipped;
        private Object next;
        private boolean hasNext;

        SkippingIterator(Iterator delegate, Object skipped) {
            this.delegate = delegate;
            this.skipped = skipped;
            advance();
        }

        private void advance() {
            hasNext = false;
            while (delegate.hasNext()) {
                Object candidate = delegate.next();
                if (!isSkipped(candidate)) {
                    next = candidate;
                    hasNext = true;
                    return;
                }
            }
        }

        private boolean isSkipped(Object key) {
            if (skipped instanceof String) {
                return skipped.equals(key);
            }
            if (skipped instanceof String[]) {
                String[] pair = (String[]) skipped;
                return pair[0].equals(key) || pair[1].equals(key);
            }
            return ((Collection) skipped).contains(key);
        }

        public boolean hasNext() {
            return hasNext;
        }

        public Object next() {
            if (!hasNext) {
                throw new NoSuchElementException();
            }
            Object result = next;
            advance();
            return result;
        }

        public void remove() {
            throw new UnsupportedOperationException();
        }
    }

    public QName getName() {
        return name;
    }

    public JSONObject getObject() {
        return object;
    }

    public void setObject(JSONObject object) {
        this.object = object;
    }

    public JSONArray getArray() {
        return array;
    }

    public void setArray(JSONArray array) {
        this.array = array;
    }

    public int getArrayIndex() {
        return arrayIndex;
    }

    public void setArrayIndex(int arrayIndex) {
        this.arrayIndex = arrayIndex;
    }

    public String getCurrentKey() {
        return currentKey;
    }

    public void setCurrentKey(String currentKey) {
        this.currentKey = currentKey;
    }
    
    public String toString() {
		if (this.name != null) {
			return this.name.toString();
		} else {
			return super.toString();
		}
	}
    
}
