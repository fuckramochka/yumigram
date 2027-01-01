from pathlib import Path
import sys
s=Path(sys.argv[1]).read_text()
start=s.index("            for (int row = 0; row < h; row++) {",s.index("private static JavaI420Buffer toI420("))
end=s.index("            return buffer;",start)
loop=s[start:end]
Path(sys.argv[2]).write_text("package org.telegram.ui.Components.voip;import java.nio.ByteBuffer;final class AvatarI420Legacy{\n"
+"static void convert(int[] argb,int w,int h,ByteBuffer y,ByteBuffer u,ByteBuffer v,int strideY,int strideU,int strideV){\n"
+loop+"}\n}")

# The actual caller must preserve the Bitmap/JavaI420Buffer construction,
# buffer ownership, slices, strides, and all other code except the bridge import.
actual=Path(sys.argv[3]).read_text()
expected=(s[:start]+"""            AvatarI420Kernel.convert(argb, w, h, y, u, v, strideY, strideU, strideV,
                    BuildConfig.YUMI_CORE_QA_EXPERIMENT);
"""+s[end:]).replace("import org.telegram.messenger.BuildVars;", "import org.telegram.messenger.BuildVars;\nimport org.telegram.messenger.BuildConfig;")
assert actual==expected, "RtmpStreamPipContent changed outside exact conversion dispatch"
