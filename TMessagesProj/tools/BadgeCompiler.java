import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;

/** Compile the small, deliberately restricted path-only subset used by Yumigram. */
class BadgeCompiler {
    public static void main(String[] args) throws Exception {
        var parser = DocumentBuilderFactory.newInstance();
        parser.setFeature(javax.xml.XMLConstants.FEATURE_SECURE_PROCESSING, true);
        parser.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        parser.setFeature("http://xml.org/sax/features/external-general-entities", false);
        parser.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        parser.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        parser.setXIncludeAware(false);
        parser.setExpandEntityReferences(false);
        StringBuilder source = new StringBuilder("""
                package com.exteragram.messenger.badges;
                import com.exteragram.messenger.badges.YumiBadgeDrawable.Part;
                final class BadgePaths {
                    static final Part[][] MARKS = {
                """);
        for (String name : new String[]{"frame", "layers", "pixel"}) {
            var svg = Path.of(args[0], "yumi-" + name + ".svg");
            var root = parser.newDocumentBuilder().parse(svg.toFile()).getDocumentElement();
            var nodes = root.getElementsByTagName("*");
            var ids = new HashSet<String>();
            if (!root.getNodeName().equals("svg") || !root.getAttribute("viewBox").equals("0 0 24 24")
                    || nodes.getLength() == 0)
                throw new IllegalArgumentException(name);
            source.append("        {\n");
            for (int i = 0; i < nodes.getLength(); i++) {
                var path = (Element) nodes.item(i);
                String id = path.getAttribute("id"), d = path.getAttribute("d");
                boolean stroke = path.hasAttribute("stroke");
                String color = path.getAttribute(stroke ? "stroke" : "fill");
                if (!path.getNodeName().equals("path") || !ids.add(id) || !id.matches("[a-z-]+")
                        || !d.matches("M[0-9., QLVHvhZ-]+") || !color.matches("#[0-9a-f]{6}"))
                    throw new IllegalArgumentException(name + "/" + id);
                float width = stroke ? Float.parseFloat(path.getAttribute("stroke-width")) : 0;
                if (!Float.isFinite(width) || stroke && (width <= 0 || width > 12))
                    throw new IllegalArgumentException(id + "/stroke-width");
                int start = Integer.parseInt(path.getAttribute("data-start"));
                int duration = Integer.parseInt(path.getAttribute("data-duration"));
                int dx = Integer.parseInt(path.getAttribute("data-x"));
                int dy = Integer.parseInt(path.getAttribute("data-y"));
                int angle = Integer.parseInt(path.getAttribute("data-angle"));
                if (start < 0 || start > 1000 || duration <= 0 || duration > 1000
                        || (long) start + duration > 1000
                        || dx < -24 || dx > 24 || dy < -24 || dy > 24
                        || angle < -360 || angle > 360)
                    throw new IllegalArgumentException(id + "/animation");
                source.append("            new Part(\"").append(d).append("\", 0xff")
                        .append(color.substring(1)).append(", ").append(width).append("f");
                source.append(", ").append(start).append(", ").append(duration)
                        .append(", ").append(dx).append(", ").append(dy).append(", ").append(angle);
                source.append("), // ").append(id).append("\n");
            }
            source.append("        },\n");
        }
        Path output = Path.of(args[1], "com/exteragram/messenger/badges/BadgePaths.java");
        Files.createDirectories(output.getParent());
        Files.writeString(output, source.append("    };\n}\n"));
    }
}
