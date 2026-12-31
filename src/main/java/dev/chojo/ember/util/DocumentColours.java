/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util;

import org.jspecify.annotations.Nullable;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

import java.util.ArrayList;
import java.util.List;

/**
 * Carries the text colours and highlights of a document through Pandoc, whose readers drop them.
 *
 * <p>Coloured text is framed by marker characters no document uses, which reach Pandoc as part of the
 * text. The filter {@code templates/pandoc/import-colours.lua} turns them into what the editor writes for
 * a colour and a highlight. The text of a link keeps the look links have.
 */
abstract class DocumentColours {
    /** The styles of the document, by the keys the format gives them. */
    protected final TextLook.Styles styles = new TextLook.Styles();

    /** Whether a node carries no text and has no part in how the text around it looks. */
    protected abstract boolean isNeutral(Node node);

    /** Whether a node only groups text, so its children are looked at one by one. */
    protected abstract boolean isGroup(Node node);

    /** The look a group hands to what it holds. */
    protected abstract TextLook lookOfGroup(Element group, TextLook inherited);

    /** The look of a node that is text itself, or null where it is anything else. */
    protected abstract @Nullable TextLook lookOfText(Node node, TextLook inherited);

    /** The node that carries a marker beside a text of the document. */
    protected abstract Node marker(Node beside, String marker);

    /**
     * Marks the text inside an element. Neighbours of one look share one pair of markers, set around
     * whole formatted passages rather than inside them, so bold text stays bold in markdown.
     *
     * @param parent    the paragraph, or a group inside it
     * @param inherited the look of the element
     */
    protected final void mark(Element parent, TextLook inherited) {
        var run = new ArrayList<Node>();
        TextLook runLook = TextLook.PLAIN;
        for (Node child : childrenOf(parent)) {
            if (isNeutral(child)) continue;
            TextLook look = singleLook(child, inherited);
            if (look == null || !look.equals(runLook)) {
                frame(run, runLook);
                run.clear();
            }
            if (look != null) {
                run.add(child);
                runLook = look;
            } else if (isGroup(child)) {
                mark((Element) child, lookOfGroup((Element) child, inherited));
            }
        }
        frame(run, runLook);
    }

    /** The one look everything in a node is shown with, or null where it has several or holds more than text. */
    private @Nullable TextLook singleLook(Node node, TextLook inherited) {
        if (!isGroup(node)) {
            TextLook look = lookOfText(node, inherited);
            return look == null ? null : look.shown();
        }
        TextLook own = lookOfGroup((Element) node, inherited);
        for (Node child : childrenOf(node)) {
            if (!isNeutral(child) && !own.shown().equals(singleLook(child, own))) return null;
        }
        return own.shown();
    }

    private void frame(List<Node> run, TextLook look) {
        if (look.equals(TextLook.PLAIN)
                || run.stream().allMatch(node -> node.getTextContent().isBlank())) return;
        Node first = run.getFirst();
        Node last = run.getLast();
        Node parent = first.getParentNode();
        parent.insertBefore(marker(first, look.opening()), first);
        parent.insertBefore(marker(first, look.closing()), last.getNextSibling());
    }

    /** @return the children of a node, as they are before any is added */
    protected static List<Node> childrenOf(Node parent) {
        var children = new ArrayList<Node>();
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) children.add(node);
        return children;
    }

    /** @return the elements of a namespace and name anywhere in a document, as they are before any is changed */
    protected static List<Element> elements(Document document, String namespace, String name) {
        var found = document.getElementsByTagNameNS(namespace, name);
        var elements = new ArrayList<Element>(found.getLength());
        for (int i = 0; i < found.getLength(); i++) elements.add((Element) found.item(i));
        return elements;
    }
}
