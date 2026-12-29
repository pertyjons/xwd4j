package io.github.pertyjons.xwd4j.internal;

import io.github.pertyjons.xwd4j.ImageSize;
import io.github.pertyjons.xwd4j.Resampling;
import java.util.Arrays;

/// Changes the dimensions of an image, one axis at a time.
public final class Resizer {
  /// The rows to keep after blending them horizontally. Neighbouring target rows share at most two.
  private static final int CACHED_ROWS = 2;

  /// How much smaller the intermediate image must be to make up for swapping the axes.
  private static final int SWAP_GAIN = 4;

  private Resizer() {}

  /// Resizes an image.
  ///
  /// @param source the pixels
  /// @param target new dimensions
  /// @param resampling how to compute new pixels
  /// @return the resized pixels
  public static Raster resize(Raster source, ImageSize target, Resampling resampling) {
    return switch (resampling) {
      case NEAREST -> nearest(source, target);
      case AUTO, BILINEAR, AREA -> {
        // Rows are blended first. Swap the axes when that would give a much larger intermediate
        // image, as when a tall image becomes a wide one.
        long rowsFirst = (long) target.width().value() * source.height();
        long columnsFirst = (long) target.height().value() * source.width();
        yield columnsFirst < rowsFirst / SWAP_GAIN
            ? blend(source.transpose(), transpose(target), resampling).transpose()
            : blend(source, target, resampling);
      }
    };
  }

  private static ImageSize transpose(ImageSize size) {
    return ImageSize.of(size.height().value(), size.width().value());
  }

  private static Raster nearest(Raster source, ImageSize target) {
    int width = target.width().value();
    int height = target.height().value();
    int[] columns = new int[width];
    for (int x = 0; x < width; x++) {
      columns[x] = nearest(x, source.width(), width);
    }
    int[] out = new int[Math.toIntExact(target.pixelCount())];
    for (int y = 0; y < height; y++) {
      int from = nearest(y, source.height(), height) * source.width();
      for (int x = 0; x < width; x++) {
        out[y * width + x] = source.argb()[from + columns[x]];
      }
    }
    return new Raster(target, out);
  }

  /// The source pixel under the centre of a target pixel.
  private static int nearest(int position, int sourceLength, int targetLength) {
    return (int) ((2L * position + 1) * sourceLength / (2L * targetLength));
  }

  /// Which source pixels contribute to each target pixel along one axis, and how much.
  ///
  /// @param first the first source pixel for each target pixel
  /// @param weights the weights of that pixel and the ones after it
  /// @param total the sum of the weights for each target pixel
  private record Axis(int[] first, double[][] weights, double total) {
    static Axis of(int source, int target, Resampling resampling) {
      return switch (resampling) {
        case AREA -> area(source, target);
        case BILINEAR, NEAREST -> bilinear(source, target);
        case AUTO -> target < source ? area(source, target) : bilinear(source, target);
      };
    }

    /// Weighs each source pixel by its overlap with the target pixel, in units of 1/target of a
    /// source pixel. All weights are then whole numbers, and sums of them in a `double` are exact.
    private static Axis area(int source, int target) {
      int[] first = new int[target];
      double[][] weights = new double[target][];
      for (int i = 0; i < target; i++) {
        long start = (long) i * source;
        long end = start + source;
        int from = (int) (start / target);
        int to = (int) Math.ceilDiv(end, (long) target);
        double[] overlaps = new double[to - from];
        for (int p = from; p < to; p++) {
          overlaps[p - from] =
              Math.min(end, (p + 1L) * target) - Math.max(start, (long) p * target);
        }
        first[i] = from;
        weights[i] = overlaps;
      }
      return new Axis(first, weights, source);
    }

    /// Weighs the two source pixels whose centres are nearest to the centre of the target pixel.
    private static Axis bilinear(int source, int target) {
      int[] first = new int[target];
      double[][] weights = new double[target][];
      double ratio = (double) source / target;
      for (int i = 0; i < target; i++) {
        double center = Math.clamp((i + 0.5) * ratio - 0.5, 0, source - 1);
        int from = Math.min((int) center, Math.max(0, source - 2));
        double second = center - from;
        first[i] = from;
        weights[i] = source == 1 ? new double[] {1} : new double[] {1 - second, second};
      }
      return new Axis(first, weights, 1);
    }
  }

  private static Raster blend(Raster source, ImageSize target, Resampling resampling) {
    int width = target.width().value();
    int height = target.height().value();
    var columns = Axis.of(source.width(), width, resampling);
    var rows = Axis.of(source.height(), height, resampling);
    double total = columns.total * rows.total;
    int[] out = new int[Math.toIntExact(target.pixelCount())];
    double[][] cache = new double[CACHED_ROWS][width * Pixels.CHANNELS];
    int[] cached = new int[CACHED_ROWS];
    Arrays.fill(cached, -1);
    double[] sum = new double[width * Pixels.CHANNELS];
    for (int y = 0; y < height; y++) {
      Arrays.fill(sum, 0);
      double[] weights = rows.weights[y];
      for (int i = 0; i < weights.length; i++) {
        int sourceRow = rows.first[y] + i;
        int slot = sourceRow % CACHED_ROWS;
        if (cached[slot] != sourceRow) {
          blendRow(source, sourceRow, columns, cache[slot]);
          cached[slot] = sourceRow;
        }
        double[] row = cache[slot];
        double weight = weights[i];
        for (int k = 0; k < sum.length; k++) {
          sum[k] += row[k] * weight;
        }
      }
      for (int x = 0; x < width; x++) {
        out[y * width + x] = pack(sum, x * Pixels.CHANNELS, total);
      }
    }
    return new Raster(target, out);
  }

  /// Colours are weighted by alpha, so transparent pixels do not bleed their colour into edges.
  private static void blendRow(Raster source, int y, Axis columns, double[] out) {
    int start = y * source.width();
    for (int x = 0; x < columns.first.length; x++) {
      double alpha = 0;
      double red = 0;
      double green = 0;
      double blue = 0;
      double[] weights = columns.weights[x];
      for (int i = 0; i < weights.length; i++) {
        int color = source.argb()[start + columns.first[x] + i];
        double weight = weights[i] * Pixels.alpha(color);
        alpha += weight;
        red += weight * Pixels.red(color);
        green += weight * Pixels.green(color);
        blue += weight * Pixels.blue(color);
      }
      int at = x * Pixels.CHANNELS;
      out[at] = alpha;
      out[at + 1] = red;
      out[at + 2] = green;
      out[at + 3] = blue;
    }
  }

  private static int pack(double[] sum, int at, double total) {
    double alpha = sum[at];
    int roundedAlpha = round(alpha / total);
    if (roundedAlpha == 0) {
      return Pixels.TRANSPARENT;
    }
    return Pixels.pack(
        roundedAlpha,
        round(sum[at + 1] / alpha),
        round(sum[at + 2] / alpha),
        round(sum[at + 3] / alpha));
  }

  private static int round(double level) {
    return Math.min(Pixels.MAX_LEVEL, (int) (level + 0.5));
  }
}
