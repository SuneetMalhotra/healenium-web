package com.epam.healenium.service;

import com.epam.healenium.treecomparing.JsoupHTMLParser;
import com.epam.healenium.treecomparing.Node;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class HealedElementComparatorTest {

    @Test
    public void reportsKindButtonTypeAndName() {
        assertDifferences("<button type=button>", "<a href='/next'>", "kind 'button' -> 'link'");
        assertDifferences("<input type=checkbox>", "<input type=text>", "kind 'checkbox' -> 'textbox'");
        assertDifferences("<button>", "<button type=button>", "type 'submit' -> 'button'");
        assertDifferences("<input name=phone type=tel>", "<input name=email type=email>", "name 'phone' -> 'email'");
    }

    @Test
    public void ignoresIdClassAndOneSidedName() {
        assertDifferences("<button id=confirm class=btn type=submit>", "<button id=order class=btn-primary>");
        assertDifferences("<button type=submit>", "<input type=submit>");
        assertDifferences("<input name=email>", "<input type=email>");
    }

    @Test
    public void doesNotCompareTextLinkTargetOrValue() {
        assertDifferences("<button>Delete</button>", "<button>Archive</button>");
        assertDifferences("<a href='/export/csv'>", "<a href='/export/pdf'>");
        assertDifferences("<input type=radio name=plan value=basic>", "<input type=radio name=plan value=pro>");
    }

    private static void assertDifferences(String stored, String healed, String... expected) {
        assertEquals(Arrays.asList(expected), HealedElementComparator.findDifferences(element(stored), element(healed)));
    }

    private static Node element(String html) {
        Node node = new JsoupHTMLParser().parse(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)));
        while (!node.getChildren().isEmpty()) {
            node = node.getChildren().get(node.getChildren().size() - 1);
        }
        return node;
    }
}
