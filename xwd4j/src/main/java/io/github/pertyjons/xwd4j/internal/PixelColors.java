package io.github.pertyjons.xwd4j.internal;

import io.github.pertyjons.xwd4j.ChannelMask;
import io.github.pertyjons.xwd4j.FormatError;
import io.github.pertyjons.xwd4j.ImageFormatException;
import io.github.pertyjons.xwd4j.RgbChannel;
import io.github.pertyjons.xwd4j.XwdColor;
import io.github.pertyjons.xwd4j.XwdHeader;
import java.util.List;
import java.util.function.ToIntFunction;

/// Turns XWD pixel values into opaque packed colours.
sealed interface PixelColors {
  /// The deepest colour map lookup, which keeps the tables small.
  int MAX_TABLE_BITS = 16;

  /// Replaces the pixel values in row number `y` with colours.
  void convert(int[] row, int y) throws ImageFormatException;

  /// Chooses the conversion that the header asks for.
  static PixelColors of(XwdHeader header, List<XwdColor> colors) throws ImageFormatException {
    int depth = header.depth();
    // Single bits have no channels, whatever visual the window had. XY_BITMAP always has depth 1.
    boolean bitmap = depth == 1;
    return switch (header.visualClass()) {
      case TRUE_COLOR -> bitmap ? grayRamp(depth) : Channels.of(header, List.of());
      case DIRECT_COLOR -> bitmap ? grayRamp(depth) : Channels.of(header, colors);
      case STATIC_GRAY, GRAY_SCALE -> colors.isEmpty() ? grayRamp(depth) : lookup(depth, colors);
      case STATIC_COLOR, PSEUDO_COLOR -> {
        if (colors.isEmpty() && !bitmap) {
          throw new ImageFormatException(FormatError.INVALID_COLORMAP, "The colour map is missing");
        }
        yield colors.isEmpty() ? grayRamp(depth) : lookup(depth, colors);
      }
    };
  }

  private static Lookup grayRamp(int depth) throws ImageFormatException {
    int[] table = table(depth);
    for (int i = 0; i < table.length; i++) {
      table[i] = Pixels.BLACK | Pixels.gray(Pixels.toLevel(i, table.length - 1));
    }
    return new Lookup(table);
  }

  private static Lookup lookup(int depth, List<XwdColor> colors) throws ImageFormatException {
    int[] table = table(depth);
    for (var color : colors) {
      if (color.pixel() >= 0 && color.pixel() < table.length) {
        table[color.pixel()] =
            Pixels.opaque(
                Pixels.toLevel(color.red(), Unsigned.MAX_CARD16),
                Pixels.toLevel(color.green(), Unsigned.MAX_CARD16),
                Pixels.toLevel(color.blue(), Unsigned.MAX_CARD16));
      }
    }
    return new Lookup(table);
  }

  private static int[] table(int depth) throws ImageFormatException {
    if (depth > MAX_TABLE_BITS) {
      throw new ImageFormatException(
          FormatError.UNSUPPORTED_FEATURE, "Colour map lookup with depth " + depth);
    }
    return new int[1 << depth];
  }

  /// One colour per pixel value. Missing colours are 0, which no opaque colour is.
  record Lookup(int[] table) implements PixelColors {
    @Override
    public void convert(int[] row, int y) throws ImageFormatException {
      for (int x = 0; x < row.length; x++) {
        int pixel = row[x] & table.length - 1;
        int color = table[pixel];
        if (color == 0) {
          throw new ImageFormatException(
              FormatError.INVALID_COLORMAP,
              "No colour for pixel value " + pixel + " at " + x + "," + y);
        }
        row[x] = color;
      }
    }
  }

  /// Separate red, green and blue fields in each pixel.
  record Channels(Channel red, Channel green, Channel blue) implements PixelColors {
    static Channels of(XwdHeader header, List<XwdColor> colors) throws ImageFormatException {
      if ((header.redMask().bits() | header.greenMask().bits() | header.blueMask().bits()) == 0) {
        throw new ImageFormatException(FormatError.INVALID_HEADER, "All channel masks are empty");
      }
      return new Channels(
          Channel.of(header.redMask(), colors, RgbChannel.RED, XwdColor::red),
          Channel.of(header.greenMask(), colors, RgbChannel.GREEN, XwdColor::green),
          Channel.of(header.blueMask(), colors, RgbChannel.BLUE, XwdColor::blue));
    }

    @Override
    public void convert(int[] row, int y) {
      for (int x = 0; x < row.length; x++) {
        int pixel = row[x];
        row[x] = Pixels.opaque(red.level(pixel), green.level(pixel), blue.level(pixel));
      }
    }
  }

  /// A precomputed 0-255 level for each value of a channel.
  record Channel(int mask, int shift, int[] levels) {
    static Channel of(
        ChannelMask mask,
        List<XwdColor> colors,
        RgbChannel channel,
        ToIntFunction<XwdColor> level) {
      // Use the top bits of unusually wide channels to keep the table small.
      int unused = Math.max(0, mask.width() - MAX_TABLE_BITS);
      int shift = mask.shift() + unused;
      int[] levels = new int[1 << mask.width() - unused];
      for (int i = 0; i < levels.length; i++) {
        levels[i] = Pixels.toLevel(i, levels.length - 1);
      }
      // A channel that is not stored in the pixel stays 0, whatever the colour map says.
      if (mask.bits() != 0) {
        for (var color : colors) {
          // No channels at all means a careless writer rather than an entry without a purpose.
          if (color.channels().isEmpty() || color.channels().contains(channel)) {
            levels[(color.pixel() & mask.bits()) >>> shift] =
                Pixels.toLevel(level.applyAsInt(color), Unsigned.MAX_CARD16);
          }
        }
      }
      return new Channel(mask.bits(), shift, levels);
    }

    int level(int pixel) {
      return levels[(pixel & mask) >>> shift];
    }
  }
}
