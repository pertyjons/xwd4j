package io.github.pertyjons.xwd4j.internal;

import io.github.pertyjons.xwd4j.ImageFormatException;
import io.github.pertyjons.xwd4j.PixmapFormat;
import io.github.pertyjons.xwd4j.XwdHeader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

/// Decodes the image data of an XWD file.
public final class XwdDecoder {
  private static final int BYTES_IN_24_BITS = 3;

  private final XwdHeader header;
  private final ByteBuffer data;
  private final boolean littleEndian;

  private XwdDecoder(XwdFile file) {
    header = file.header();
    data = ByteBuffer.wrap(file.data()).order(header.byteOrder());
    littleEndian = header.byteOrder().equals(ByteOrder.LITTLE_ENDIAN);
  }

  /// Decodes all pixels. The result is always opaque, because XWD does not say where alpha is.
  ///
  /// @param file the file to decode
  /// @return the decoded pixels
  /// @throws ImageFormatException if the colours cannot be determined
  public static Raster decode(XwdFile file) throws ImageFormatException {
    return new XwdDecoder(file).decode(PixelColors.of(file.header(), file.colors()));
  }

  private Raster decode(PixelColors colors) throws ImageFormatException {
    int width = header.size().width().value();
    int height = header.size().height().value();
    int[] pixels = new int[Math.toIntExact(header.size().pixelCount())];
    int[] row = new int[width];
    for (int y = 0; y < height; y++) {
      int start = y * header.bytesPerLine();
      if (header.pixmapFormat() == PixmapFormat.Z_PIXMAP && header.bitsPerPixel() != 1) {
        readPixels(start, row);
      } else {
        readPlanes(start, row);
      }
      colors.convert(row, y);
      System.arraycopy(row, 0, pixels, y * width, width);
    }
    return new Raster(header.size(), pixels);
  }

  private void readPixels(int start, int[] row) {
    switch (header.bitsPerPixel()) {
      case 32 -> {
        for (int x = 0; x < row.length; x++) {
          row[x] = data.getInt(start + x * Integer.BYTES);
        }
      }
      case 24 -> {
        for (int x = 0; x < row.length; x++) {
          int at = start + x * BYTES_IN_24_BITS;
          int first = Byte.toUnsignedInt(data.get(at));
          int middle = Byte.toUnsignedInt(data.get(at + 1));
          int last = Byte.toUnsignedInt(data.get(at + 2));
          int high = littleEndian ? last : first;
          int low = littleEndian ? first : last;
          row[x] = (high << Byte.SIZE | middle) << Byte.SIZE | low;
        }
      }
      case 16 -> {
        for (int x = 0; x < row.length; x++) {
          row[x] = Short.toUnsignedInt(data.getShort(start + x * Short.BYTES));
        }
      }
      default -> {
        int bits = header.bitsPerPixel();
        int perByte = Byte.SIZE / bits;
        for (int x = 0; x < row.length; x++) {
          int position = x % perByte;
          int shift = (littleEndian ? position : perByte - 1 - position) * bits;
          row[x] = data.get(start + x / perByte) >> shift & (1 << bits) - 1;
        }
      }
    }
  }

  /// Collects one bit per plane, most significant plane first.
  private void readPlanes(int start, int[] row) {
    int planes = header.pixmapFormat() == PixmapFormat.XY_PIXMAP ? header.depth() : 1;
    int planeLength = header.bytesPerLine() * header.size().height().value();
    boolean lowBitFirst = header.bitmapBitOrder().equals(ByteOrder.LITTLE_ENDIAN);
    // Bits are numbered within a unit. When its bytes are in the opposite order to its bits, the
    // byte that holds a bit is mirrored within the unit.
    int mirror = lowBitFirst == littleEndian ? 0 : header.bitmapUnit() / Byte.SIZE - 1;
    Arrays.fill(row, 0);
    for (int plane = 0; plane < planes; plane++) {
      int planeStart = start + plane * planeLength;
      for (int x = 0; x < row.length; x++) {
        int bit = x + header.xOffset();
        int value = data.get(planeStart + (bit / Byte.SIZE ^ mirror));
        int position = bit % Byte.SIZE;
        int shift = lowBitFirst ? position : Byte.SIZE - 1 - position;
        row[x] = row[x] << 1 | value >> shift & 1;
      }
    }
  }
}
