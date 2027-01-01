"""Rename only the immutable pre-change Java source for independent comparison."""
from pathlib import Path
import sys
src=Path(sys.argv[1]).read_text()
out=Path(sys.argv[2]);out.mkdir(parents=True,exist_ok=True)
(out/"RoundVideoShapesBaseline.java").write_text(src.replace("RoundVideoShapes","RoundVideoShapesBaseline"))
(out/"Path.java").write_text("package android.graphics; public class Path {public void rewind(){}public void moveTo(float a,float b){}public void quadTo(float a,float b,float c,float d){} public void close(){}}")
