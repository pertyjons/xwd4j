package io.github.pertyjons.xwd4j.internal;

import io.github.pertyjons.xwd4j.FormatError;
import io.github.pertyjons.xwd4j.ImageFormatException;

/// Converts unfiltered PNG rows to packed colours.
final class PngRowDecoder {
  private static final int MAX_16_BIT = 0xFFFF;

  private final PngHeader header;

  /// Packed colours for indexed images, otherwise empty.
  private final int[] palette;

  /// The raw samples of the transparent colour, or empty if there is none.
  private final int[] transparent;

  PngRowDecoder(PngHeader header, int[] palette, int[] transparent) {
    this.header = header;
    this.palette = palette;
    this.transparent = transparent;
  }

  /// Writes `count` pixels to `out`, starting at `offset` with `step` between them.
  void decode(byte[] row, int count, int[] out, int offset, int step) throws ImageFormatException {
    switch (header.colorType()) {
      case GRAY -> gray(row, count, out, offset, step);
      case INDEXED -> indexed(row, count, out, offset, step);
      case RGB, GRAY_ALPHA, RGBA -> channels(row, count, out, offset, step);
    }
  }

  private void gray(byte[] row, int count, int[] out, int offset, int step) {
    int max = (1 << header.bitDepth()) - 1;
    int hidden = transparent.length == 0 ? -1 : transparent[0];
    for (int x = 0; x < count; x++) {
      int sample = sample(row, x);
      int level = Pixels.toLevel(sample, max);
      out[offset + x * step] = (sample == hidden ? 0 : Pixels.ALPHA_MASK) | Pixels.gray(level);
    }
  }

  private void indexed(byte[] row, int count, int[] out, int offset, int step)
      throws ImageFormatException {
    for (int x = 0; x < count; x++) {
      int index = sample(row, x);
      if (index >= palette.length) {
        throw new ImageFormatException(
            FormatError.INVALID_COLORMAP,
            "Column " + x + " uses colour " + index + " of a palette with " + palette.length);
      }
      out[offset + x * step] = palette[index];
    }
  }

  private void channels(byte[] row, int count, int[] out, int offset, int step) {
    int channels = header.colorType().channels();
    boolean color = header.colorType() != PngColorType.GRAY_ALPHA;
    boolean hasAlpha = header.colorType() != PngColorType.RGB;
    for (int x = 0; x < count; x++) {
      int first = x * channels;
      int red = level(row, first);
      int green = color ? level(row, first + 1) : red;
      int blue = color ? level(row, first + 2) : red;
      int alpha;
      if (hasAlpha) {
        alpha = level(row, first + channels - 1);
      } else {
        alpha = isTransparent(row, first) ? 0 : Pixels.MAX_LEVEL;
      }
      out[offset + x * step] = Pixels.pack(alpha, red, green, blue);
    }
  }

  private boolean isTransparent(byte[] row, int first) {
    return transparent.length > 0
        && sample(row, first) == transparent[0]
        && sample(row, first + 1) == transparent[1]
        && sample(row, first + 2) == transparent[2];
  }

  /// A sample of 8 or 16 bits as 8 bits.
  private int level(byte[] row, int index) {
    int sample = sample(row, index);
    return header.bitDepth() == Short.SIZE ? Pixels.toLevel(sample, MAX_16_BIT) : sample;
  }

  private int sample(byte[] row, int index) {
    int depth = header.bitDepth();
    return switch (depth) {
      case Short.SIZE ->
          Byte.toUnsignedInt(row[index * 2]) << Byte.SIZE | Byte.toUnsignedInt(row[index * 2 + 1]);
      case Byte.SIZE -> Byte.toUnsignedInt(row[index]);
      default -> {
        int perByte = Byte.SIZE / depth;
        int bit = index % perByte * depth;
        yield row[index / perByte] >> Byte.SIZE - depth - bit & (1 << depth) - 1;
      }
    };
  }
}
