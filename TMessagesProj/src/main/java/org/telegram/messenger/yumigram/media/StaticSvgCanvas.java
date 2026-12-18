package org.telegram.messenger.yumigram.media;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Offline bounded bitmap for test fixtures; no dispatch, file handling or external resources. */
public final class StaticSvgCanvas {
    private StaticSvgCanvas() {}
    public static Bitmap render(byte[] raw, int width, int height) {
        if (width < 1 || height < 1 || width > 512 || height > 512) return null;
        StaticSvgPrimitives.Scene s=StaticSvgPrimitives.read(raw);
        if (s==null) return null;
        final Bitmap bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bitmap);
        final float scale=Math.min(width/s.width(),height/s.height());
        final float x=(width-s.width()*scale)/2, y=(height-s.height()*scale)/2;
        canvas.clipRect(x,y,x+s.width()*scale,y+s.height()*scale);
        canvas.translate(x,y);
        canvas.scale(scale,scale);
        canvas.translate(-s.x(),-s.y());
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        for (StaticSvgPrimitives.Item i:s.items()) {
            Path path=i.path().isEmpty() ? null : nativePath(i.path());
            if (i.fill()!=null && !"line".equals(i.kind())) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(i.fill());
                draw(canvas,paint,i,path);
            }
            if (i.stroke()!=null && i.strokeWidth()>0) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(i.strokeWidth());
                paint.setColor(i.stroke());
                draw(canvas,paint,i,path);
            }
        }
        return bitmap;
    }

    private static void draw(Canvas c,Paint p,StaticSvgPrimitives.Item i,Path path) {
        switch(i.kind()) {
            case "rect": c.drawRect(i.a(),i.b(),i.a()+i.c(),i.b()+i.d(),p); break;
            case "circle": c.drawCircle(i.a(),i.b(),i.c(),p); break;
            case "line": c.drawLine(i.a(),i.b(),i.c(),i.d(),p); break;
            case "path": c.drawPath(path,p); break;
            default: throw new AssertionError();
        }
    }

    private static Path nativePath(java.util.List<StaticSvgPath.Command> commands) {
        Path path=new Path();
        float x=0, y=0;
        for (StaticSvgPath.Command command:commands) {
            var a=command.coordinates();
            switch (command.command()) {
                case 'M': x=a.get(0); y=a.get(1); path.moveTo(x,y); break;
                case 'L': x=a.get(0); y=a.get(1); path.lineTo(x,y); break;
                case 'H': x=a.get(0); path.lineTo(x,y); break;
                case 'V': y=a.get(0); path.lineTo(x,y); break;
                case 'C': x=a.get(4); y=a.get(5); path.cubicTo(a.get(0),a.get(1),a.get(2),a.get(3),x,y); break;
                case 'Q': x=a.get(2); y=a.get(3); path.quadTo(a.get(0),a.get(1),x,y); break;
                case 'Z': path.close(); break;
                default: throw new AssertionError();
            }
        }
        return path;
    }
}
