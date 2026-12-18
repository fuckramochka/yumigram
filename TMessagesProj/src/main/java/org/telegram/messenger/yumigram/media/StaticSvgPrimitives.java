package org.telegram.messenger.yumigram.media;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;

public final class StaticSvgPrimitives {
    private static final Set<String> PAINT = Set.of("fill", "stroke", "stroke-width");
    public record Item(String kind, float a, float b, float c, float d, Integer fill, Integer stroke, float strokeWidth, List<StaticSvgPath.Command> path) {}
    public record Scene(float x, float y, float width, float height, List<Item> items) {}
    private StaticSvgPrimitives() {}

    public static Scene read(byte[] raw) {
        if (raw == null || raw.length > StaticSvgGate.MAX_BYTES) return null;
        byte[] bytes = raw.clone();
        if (!StaticSvgGate.allows(bytes)) return null;
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(true);
            f.setExpandEntityReferences(false);
            f.setFeature("http://xml.org/sax/features/external-general-entities", false);
            f.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            var builder = f.newDocumentBuilder();
            builder.setEntityResolver((id, system) -> { throw new SAXException(); });
            builder.setErrorHandler(new org.xml.sax.helpers.DefaultHandler() {
                @Override public void error(org.xml.sax.SAXParseException e) throws SAXException { throw e; }
                @Override public void fatalError(org.xml.sax.SAXParseException e) throws SAXException { throw e; }
            });
            Element root = builder.parse(new ByteArrayInputStream(bytes)).getDocumentElement();
            attributes(root, Set.of("xmlns", "viewBox", "width", "height"), false);
            float x = 0, y = 0, w, h;
            if (root.hasAttribute("viewBox")) {
                if (root.hasAttribute("width") || root.hasAttribute("height")) return null;
                String[] p = root.getAttribute("viewBox").trim().split("[ ,]+");
                x=Float.parseFloat(p[0]); y=Float.parseFloat(p[1]); w=Float.parseFloat(p[2]); h=Float.parseFloat(p[3]);
            } else {
                w=number(root,"width",0); h=number(root,"height",0);
            }
            if (w < 1 || h < 1 || w > 4096 || h > 4096) return null;
            List<Item> items = new ArrayList<>();
            visit(root, items);
            return items.isEmpty() || items.stream().mapToInt(i -> i.path().size()).sum() > 320
                    ? null : new Scene(x,y,w,h,List.copyOf(items));
        } catch (Exception rejected) {
            return null;
        }
    }

    private static void visit(Element parent, List<Item> items) throws SAXException {
        for (Node n=parent.getFirstChild(); n!=null; n=n.getNextSibling()) {
            if (!(n instanceof Element)) continue;
            Element e=(Element)n;
            String kind=e.getLocalName();
            if ("g".equals(kind)) {
                attributes(e,Set.of(),false);
                visit(e,items);
                continue;
            }
            float a,b,c,d;
            List<StaticSvgPath.Command> path=List.of();
            switch (kind) {
                case "rect":
                    attributes(e,Set.of("x","y","width","height"),true);
                    a=number(e,"x",0); b=number(e,"y",0); c=number(e,"width",0); d=number(e,"height",0);
                    if (c <= 0 || d <= 0) throw new SAXException();
                    break;
                case "circle":
                    attributes(e,Set.of("cx","cy","r"),true);
                    a=number(e,"cx",0); b=number(e,"cy",0); c=number(e,"r",0); d=0;
                    if (c <= 0) throw new SAXException();
                    break;
                case "line":
                    attributes(e,Set.of("x1","y1","x2","y2"),true);
                    a=number(e,"x1",0); b=number(e,"y1",0); c=number(e,"x2",0); d=number(e,"y2",0);
                    break;
                case "path":
                    attributes(e,Set.of("d"),true);
                    a=b=c=d=0;
                    path=StaticSvgPath.read(e.getAttribute("d"));
                    break;
                default:
                    throw new SAXException();
            }
            for (Node child=e.getFirstChild(); child!=null; child=child.getNextSibling()) {
                if (child instanceof Element) throw new SAXException();
            }
            Integer fill = color(e,"fill",0xff000000), stroke = color(e,"stroke",null);
            float sw = number(e,"stroke-width",1);
            if (sw < 0 || sw > 256) throw new SAXException();
            items.add(new Item(kind,a,b,c,d,fill,stroke,sw,path));
        }
    }

    private static void attributes(Element e, Set<String> specific, boolean paint) throws SAXException {
        var attributes=e.getAttributes();
        for (int i=0; i<attributes.getLength(); i++) {
            String name=attributes.item(i).getNodeName();
            if (!specific.contains(name) && !(paint && PAINT.contains(name))) throw new SAXException();
        }
    }

    private static float number(Element e, String n, float fallback) {
        return e.hasAttribute(n) ? Float.parseFloat(e.getAttribute(n)) : fallback;
    }

    private static Integer color(Element e, String n, Integer fallback) {
        if (!e.hasAttribute(n)) return fallback;
        String c=e.getAttribute(n);
        if ("none".equals(c)) return null;
        if ("black".equals(c)) return 0xff000000;
        if ("white".equals(c)) return 0xffffffff;
        if (c.length()==4) c="#"+c.charAt(1)+c.charAt(1)+c.charAt(2)+c.charAt(2)+c.charAt(3)+c.charAt(3);
        return 0xff000000 | Integer.parseInt(c.substring(1),16);
    }
}
