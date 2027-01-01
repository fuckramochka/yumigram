package org.telegram.messenger.yumigram.media;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.xml.sax.SAXException;
import org.telegram.messenger.BuildConfig;

/** Explicit absolute commands only; all coordinates/control points are capped. */
public final class StaticSvgPath {
    private static final Pattern TOKEN=Pattern.compile("[MLHVCQZ]|[+-]?(?:[0-9]{1,5}(?:\\.[0-9]{1,5})?|\\.[0-9]{1,5})");
    private static final Pattern GAP=Pattern.compile("[ \\t\\r\\n]*(?:,[ \\t\\r\\n]*)?");
    public record Command(char command,List<Float> coordinates) {}
    private StaticSvgPath() {}

    public static List<Command> read(String points) throws SAXException {
        return read(points, BuildConfig.YUMI_CORE_QA_EXPERIMENT);
    }

    // Explicit package-private selector for qualification. Invalid, unlinked
    // or incompatible native replies use the unchanged Java grammar/exception.
    static List<Command> read(String points, boolean useRust) throws SAXException {
        if (useRust) {
            List<Command> result = StaticSvgPathNative.tryRead(points);
            if (result != null) return result;
        }
        return readLegacy(points);
    }

    static List<Command> readLegacy(String points) throws SAXException {
        if (points.length()==0 || points.length()>4096) throw new SAXException();
        var matcher=TOKEN.matcher(points);
        List<String> tokens=new ArrayList<>();
        int end=0;
        while(matcher.find()) {
            String token=matcher.group(), gap=points.substring(end,matcher.start());
            boolean command=Character.isLetter(token.charAt(0));
            String previous=tokens.isEmpty() ? null : tokens.get(tokens.size()-1);
            boolean numericPair=!command && previous!=null && !Character.isLetter(previous.charAt(0));
            if (!GAP.matcher(gap).matches() || gap.indexOf(',')>=0 && !numericPair
                    || numericPair && gap.isEmpty()) throw new SAXException();
            tokens.add(token);
            end=matcher.end();
        }
        if (!points.substring(end).trim().isEmpty()) throw new SAXException();
        List<Command> commands=new ArrayList<>();
        boolean open=false, drawn=false;
        for(int at=0; at<tokens.size();) {
            String type=tokens.get(at++);
            if (type.length()!=1 || !Character.isLetter(type.charAt(0)) || commands.size()==128) throw new SAXException();
            char c=type.charAt(0);
            if (c!='M' && !open) throw new SAXException();
            int arity=switch(c) {case 'M','L'->2; case 'H','V'->1; case 'C'->6; case 'Q'->4; case 'Z'->0; default->-1;};
            if (arity<0 || at+arity>tokens.size()) throw new SAXException();
            List<Float> coordinates=new ArrayList<>();
            for(int i=0;i<arity;i++) {
                String num=tokens.get(at++);
                if (Character.isLetter(num.charAt(0))) throw new SAXException();
                float f=Float.parseFloat(num);
                if (!Float.isFinite(f) || Math.abs(f)>4096) throw new SAXException();
                coordinates.add(f);
            }
            open=c!='Z';
            drawn |= c!='M' && c!='Z';
            commands.add(new Command(c,List.copyOf(coordinates)));
        }
        if (!drawn) throw new SAXException();
        return List.copyOf(commands);
    }
}
