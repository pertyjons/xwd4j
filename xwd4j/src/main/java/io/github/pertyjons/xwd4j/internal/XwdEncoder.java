package io.github.pertyjons.xwd4j.internal;

import io.github.pertyjons.xwd4j.ChannelMask;
import io.github.pertyjons.xwd4j.PixmapFormat;
import io.github.pertyjons.xwd4j.VisualClass;
import io.github.pertyjons.xwd4j.WindowGeometry;
import io.github.pertyjons.xwd4j.WindowName;
import io.github.pertyjons.xwd4j.XwdHeader;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/// Writes images the way an X server on a PC does: 24-bit true colour in 32-bit little-endian
/// pixels.
public final class XwdEncoder {
  private static final int DEPTH = 24;
  private static final int BITS_PER_PIXEL = Integer.SIZE;
  private static final int BITS_PER_CHANNEL = 8;
  private static final int COLORMAP_ENTRIES = 256; // What X servers report for true colour.
  private static final ChannelMask RED_MASK = new ChannelMask(0xFF0000);
  private static final ChannelMask GREEN_MASK = new ChannelMask(0x00FF00);
  private static final ChannelMask BLUE_MASK = new ChannelMask(0x0000FF);

  private XwdEncoder() {}

  /// Writes one image. Alpha is ignored.
  ///
  /// @param image opaque pixels
  /// @param windowName name to store
  /// @param out the stream, which stays open
  /// @throws IOException if writing fails
  public static void encode(Raster image, WindowName windowName, OutputStream out)
      throws IOException {
    int width = image.width();
    int bytesPerLine = width * Integer.BYTES;
    var header =
        new XwdHeader(
            PixmapFormat.Z_PIXMAP,
            DEPTH,
            image.size(),
            0,
            ByteOrder.LITTLE_ENDIAN,
            BITS_PER_PIXEL,
            ByteOrder.LITTLE_ENDIAN,
            BITS_PER_PIXEL,
            BITS_PER_PIXEL,
            bytesPerLine,
            VisualClass.TRUE_COLOR,
            RED_MASK,
            GREEN_MASK,
            BLUE_MASK,
            BITS_PER_CHANNEL,
            COLORMAP_ENTRIES,
            new WindowGeometry(width, image.height(), 0, 0, 0));
    byte[] name = windowName.value().getBytes(StandardCharsets.UTF_8);
    out.write(XwdFile.preamble(header, Arrays.copyOf(name, name.length + 1), new byte[0]));
    var row = ByteBuffer.allocate(bytesPerLine).order(ByteOrder.LITTLE_ENDIAN);
    for (int y = 0; y < image.height(); y++) {
      for (int x = 0; x < width; x++) {
        row.putInt(x * Integer.BYTES, image.argb()[y * width + x] & Pixels.RGB_MASK);
      }
      out.write(row.array());
    }
  }
}
