package io.github.pertyjons.xwd4j.internal;

import io.github.pertyjons.xwd4j.Dithering;

/// Colour transformations that keep the dimensions.
public final class Colors {
  // Rec. 709 luminance weights.
  private static final int RED_WEIGHT = 2126;
  private static final int GREEN_WEIGHT = 7152;
  private static final int BLUE_WEIGHT = 722;
  private static final int TOTAL_WEIGHT = RED_WEIGHT + GREEN_WEIGHT + BLUE_WEIGHT;

  private Colors() {}

  /// Replaces colours with their luminance and keeps alpha.
  ///
  /// @param source the pixels
  /// @return grey pixels
  public static Raster grayscale(Raster source) {
    int[] out = new int[source.argb().length];
    for (int i = 0; i < out.length; i++) {
      int color = source.argb()[i];
      out[i] = color & Pixels.ALPHA_MASK | Pixels.gray(luminance(color));
    }
    return new Raster(source.size(), out);
  }

  /// Places an opaque colour behind the image.
  ///
  /// @param source the pixels
  /// @param background packed opaque colour
  /// @return opaque pixels
  public static Raster flatten(Raster source, int background) {
    int[] out = new int[source.argb().length];
    for (int i = 0; i < out.length; i++) {
      int color = source.argb()[i];
      int alpha = Pixels.alpha(color);
      out[i] =
          Pixels.opaque(
              mix(Pixels.red(color), Pixels.red(background), alpha),
              mix(Pixels.green(color), Pixels.green(background), alpha),
              mix(Pixels.blue(color), Pixels.blue(background), alpha));
    }
    return new Raster(source.size(), out);
  }

  private static int mix(int front, int back, int alpha) {
    return (front * alpha + back * (Pixels.MAX_LEVEL - alpha) + Pixels.MAX_LEVEL / 2)
        / Pixels.MAX_LEVEL;
  }

  /// Converts opaque pixels to pure black and white.
  ///
  /// @param source opaque pixels
  /// @param threshold lowest luminance that becomes white
  /// @param dithering how to handle errors
  /// @return black and white pixels
  public static Raster bitmap(Raster source, int threshold, Dithering dithering) {
    int[] out = new int[source.argb().length];
    switch (dithering) {
      case NONE -> {
        for (int i = 0; i < out.length; i++) {
          out[i] = luminance(source.argb()[i]) >= threshold ? Pixels.WHITE : Pixels.BLACK;
        }
      }
      case FLOYD_STEINBERG -> {
        int width = source.width();
        var errors = new ErrorDiffusion(width, 1);
        for (int y = 0; y < source.height(); y++) {
          for (int x = 0; x < width; x++) {
            int at = y * width + x;
            int level = luminance(source.argb()[at]) + errors.at(x, 0);
            int wanted = Math.clamp(level, 0, Pixels.MAX_LEVEL);
            boolean white = wanted >= threshold;
            out[at] = white ? Pixels.WHITE : Pixels.BLACK;
            errors.spread(x, 0, wanted - (white ? Pixels.MAX_LEVEL : 0));
          }
          errors.nextRow();
        }
      }
    }
    return new Raster(source.size(), out);
  }

  /// Rec. 709 luminance of the stored values. Grey stays exactly the same.
  private static int luminance(int color) {
    return (Pixels.red(color) * RED_WEIGHT
            + Pixels.green(color) * GREEN_WEIGHT
            + Pixels.blue(color) * BLUE_WEIGHT
            + TOTAL_WEIGHT / 2)
        / TOTAL_WEIGHT;
  }
}
