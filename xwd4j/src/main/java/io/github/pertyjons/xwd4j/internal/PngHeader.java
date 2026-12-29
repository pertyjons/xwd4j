package io.github.pertyjons.xwd4j.internal;

import io.github.pertyjons.xwd4j.FormatError;
import io.github.pertyjons.xwd4j.ImageFormatException;
import io.github.pertyjons.xwd4j.ImageSize;
import io.github.pertyjons.xwd4j.PixelLimit;
import java.nio.ByteBuffer;

/// The contents of an IHDR chunk.
record PngHeader(ImageSize size, PngColorType colorType, int bitDepth, boolean interlaced) {
  static final int LENGTH = 13;

  /// The number of bytes for each colour in a PLTE chunk.
  static final int PALETTE_ENTRY_LENGTH = 3;

  static PngHeader parse(byte[] data, PixelLimit limit) throws ImageFormatException {
    if (data.length != LENGTH) {
      throw new ImageFormatException(
          FormatError.INVALID_CHUNK, "IHDR must be " + LENGTH + " bytes, got " + data.length);
    }
    var buffer = ByteBuffer.wrap(data); // PNG is big-endian, which is also the buffer default.
    int width = buffer.getInt();
    int height = buffer.getInt();
    int bitDepth = Byte.toUnsignedInt(buffer.get());
    int colorCode = Byte.toUnsignedInt(buffer.get());
    int compression = Byte.toUnsignedInt(buffer.get());
    int filter = Byte.toUnsignedInt(buffer.get());
    int interlace = Byte.toUnsignedInt(buffer.get());
    var size = Dimensions.check(width, height, limit);
    var colorType =
        PngColorType.fromCode(colorCode)
            .orElseThrow(() -> invalid("Unknown colour type " + colorCode));
    if (!colorType.allows(bitDepth)) {
      throw invalid(
          "Colour type %s (%s) does not allow bit depth %d"
              .formatted(colorType, colorType.description(), bitDepth));
    }
    if (compression != 0 || filter != 0 || interlace > 1) {
      throw invalid(
          "Unknown compression %d, filter %d or interlace %d method, expected 0, 0 and 0-1"
              .formatted(compression, filter, interlace));
    }
    return new PngHeader(size, colorType, bitDepth, interlace == 1);
  }

  byte[] toBytes() {
    return ByteBuffer.allocate(LENGTH)
        .putInt(size.width().value())
        .putInt(size.height().value())
        .put((byte) bitDepth)
        .put((byte) colorType.code())
        .put((byte) 0) // Compression method.
        .put((byte) 0) // Filter method.
        .put((byte) (interlaced ? 1 : 0))
        .array();
  }

  int bitsPerPixel() {
    return bitDepth * colorType.channels();
  }

  /// The distance in bytes to the corresponding byte of the previous pixel, used by filters.
  int filterDistance() {
    return Math.max(1, bitsPerPixel() / Byte.SIZE);
  }

  /// The number of bytes in an unfiltered row.
  int rowBytes(int width) {
    return Math.ceilDiv(Math.multiplyExact(width, bitsPerPixel()), Byte.SIZE);
  }

  private static ImageFormatException invalid(String detail) {
    return new ImageFormatException(FormatError.INVALID_HEADER, detail);
  }
}
