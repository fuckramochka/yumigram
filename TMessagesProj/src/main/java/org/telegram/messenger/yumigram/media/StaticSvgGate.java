package org.telegram.messenger.yumigram.media;

import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import javax.xml.parsers.SAXParserFactory;
import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/** Deliberately small static SVG subset; renderer must receive the same validated bytes. */
public final class StaticSvgGate {
    public static final int MAX_BYTES = 96 * 1024;
    private static final String NS = "http://www.w3.org/2000/svg";
    private static final Set<String> SHAPES = Set.of("g","path","rect","circle","ellipse","line","polygon","polyline");
    private static final Set<String> NUMBER = Set.of("width","height","x","y","x1","y1","x2","y2","cx","cy","r","rx","ry","stroke-width","opacity","fill-opacity","stroke-opacity");
    private static final Set<String> PAINT = Set.of("fill","stroke");
    private StaticSvgGate() {}

    public static boolean allows(byte[] bytes) {
        if (bytes == null || bytes.length == 0 || bytes.length > MAX_BYTES) return false;
        try {
            String xml = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes)).toString();
            if (xml.startsWith("\ufeff")) xml = xml.substring(1);
            String trimmed = xml.replaceFirst("^[ \t\r\n]+", "");
            if (trimmed.startsWith("<?xml ") && trimmed.indexOf("?>") > 0) {
                int end = trimmed.indexOf("?>");
                if (!trimmed.substring(0, end + 2).matches("<\\?xml version=['\"]1\\.0['\"](?: encoding=['\"](?:UTF-8|utf-8)['\"])?\\?>")) return false;
                xml = trimmed.substring(end + 2);
            }
            if (xml.contains("<!") || xml.contains("<?") || xml.indexOf('&') >= 0 || xml.indexOf(0) >= 0) return false;
            SAXParserFactory factory = SAXParserFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            var reader = factory.newSAXParser().getXMLReader();
            Handler handler = new Handler();
            reader.setEntityResolver((id, system) -> { throw new SAXException(); });
            reader.setContentHandler(handler);
            reader.setErrorHandler(handler);
            reader.parse(new InputSource(new StringReader(xml)));
            return handler.elements > 1;
        } catch (Exception denied) {
            return false;
        }
    }

    private static final class Handler extends DefaultHandler {
        int depth, elements, cost;
        @Override public void startPrefixMapping(String prefix, String uri) throws SAXException {
            if (!prefix.isEmpty() || !NS.equals(uri) || depth != 0 || elements != 0) throw new SAXException();
        }
        @Override public void startElement(String uri, String local, String name, Attributes a) throws SAXException {
            if (++depth > 12 || ++elements > 200 || !NS.equals(uri) || !name.equals(local)
                    || (depth == 1 ? !"svg".equals(local) : !SHAPES.contains(local))
                    || a.getLength() > 16) throw new SAXException();
            for (int i = 0; i < a.getLength(); i++) {
                String n = a.getLocalName(i), v = a.getValue(i);
                if (!a.getURI(i).isEmpty() || v.length() > 4096 || (cost += v.length()) > 18000) throw new SAXException();
                if (NUMBER.contains(n)) {
                    if (!v.matches("[+-]?[0-9]{1,5}(?:\\.[0-9]{1,5})?")) throw new SAXException();
                    final double num = Double.parseDouble(v);
                    if (Math.abs(num) > 4096 || (("width".equals(n)||"height".equals(n)) && num <= 0)) throw new SAXException();
                } else if (PAINT.contains(n)) {
                    if (!v.matches("none|black|white|#[0-9a-fA-F]{3}|#[0-9a-fA-F]{6}")) throw new SAXException();
                } else if ("d".equals(n) && "path".equals(local)) {
                    if (!v.matches("[MmLlHhVvCcSsQqTtZz0-9.,+\\- \\t\\r\\n]+")) throw new SAXException();
                    checkNumericRuns(v);
                } else if ("points".equals(n) && ("polygon".equals(local) || "polyline".equals(local))) {
                    if (!v.matches("[0-9.,+\\- \\t\\r\\n]+")) throw new SAXException();
                    checkNumericRuns(v);
                } else if ("viewBox".equals(n) && depth == 1) {
                    String[] parts = v.trim().split("[ ,]+");
                    if (parts.length != 4) throw new SAXException();
                    for (int j = 0; j < 4; j++) {
                        if (!parts[j].matches("[+-]?[0-9]{1,5}(?:\\.[0-9]{1,5})?")) throw new SAXException();
                        double num = Double.parseDouble(parts[j]);
                        if (Math.abs(num) > 4096 || (j >= 2 && num <= 0)) throw new SAXException();
                    }
                } else throw new SAXException();
            }
        }
        @Override public void endElement(String uri, String local, String name) { depth--; }
        @Override public void characters(char[] c, int start, int length) throws SAXException {
            for (int i=start;i<start+length;i++) if (c[i]!=' ' && c[i]!='\n' && c[i]!='\r' && c[i]!='\t') throw new SAXException();
        }
        private static void checkNumericRuns(String value) throws SAXException {
            var matcher = java.util.regex.Pattern.compile("[0-9.]+").matcher(value);
            int tokens = 0;
            while (matcher.find()) {
                String n = matcher.group();
                if (++tokens > 512 || n.length() > 11 || !n.matches("[0-9]{1,5}(?:\\.[0-9]{1,5})?|\\.[0-9]{1,5}")
                        || Double.parseDouble(n) > 4096) throw new SAXException();
            }
        }
    }
}
