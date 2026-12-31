package com.epam.healenium.service;

import com.epam.healenium.treecomparing.Node;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Compares the kind of element, button type and name: they usually stay the same when a page is only restyled.
 * Id, classes, visible text and link targets are not compared, so an empty result does not prove a correct heal.
 * A name present on one side only is ignored. Adding or removing role, type or href can still change the kind.
 */
public final class HealedElementComparator {

    private static final List<String> BUTTON_TYPES = Arrays.asList("submit", "button", "reset", "image");
    private static final List<String> NON_TEXT_TYPES = Arrays.asList("checkbox", "radio", "range", "hidden", "file", "color");

    /**
     * @param stored element saved on the last successful run
     * @param healed element chosen by healing
     * @return differences in readable form, empty if none
     */
    public static List<String> findDifferences(Node stored, Node healed) {
        List<String> differences = new ArrayList<>();
        String kind = kind(stored);
        compare(differences, "kind", kind, kind(healed));
        if (differences.isEmpty() && "button".equals(kind)) {
            compare(differences, "type", type(stored), type(healed));
        }
        compare(differences, "name", attribute(stored, "name"), attribute(healed, "name"));
        return differences;
    }

    private static void compare(List<String> differences, String label, String stored, String healed) {
        if (stored != null && healed != null && !stored.equals(healed)) {
            differences.add(String.format("%s '%s' -> '%s'", label, stored, healed));
        }
    }

    private static String kind(Node node) {
        String role = attribute(node, "role");
        if (role != null) {
            return role.split("\\s+")[0].toLowerCase(Locale.ROOT);
        }
        switch (node.getTag()) {
            case "a":
                return attribute(node, "href") == null ? "a" : "link";
            case "select":
                return "combobox";
            case "textarea":
                return "textbox";
            case "input":
                String type = type(node);
                return BUTTON_TYPES.contains(type) ? "button" : NON_TEXT_TYPES.contains(type) ? type : "textbox";
            default:
                return node.getTag();
        }
    }

    private static String type(Node node) {
        String type = attribute(node, "type");
        if (type == null) {
            return "button".equals(node.getTag()) ? "submit" : null;
        }
        return type.toLowerCase(Locale.ROOT);
    }

    private static String attribute(Node node, String name) {
        String value = node.getOtherAttributes().get(name);
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }
}
