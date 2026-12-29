package io.github.pertyjons.xwd4j.internal;

import io.github.pertyjons.xwd4j.Dithering;
import java.util.Comparator;
import java.util.PriorityQueue;
import java.util.stream.IntStream;

/// Reduces the number of colours with the median cut algorithm.
public final class Quantizer {
  /// The error of a group with different colours when rounding has made it 0.
  private static final double SMALLEST_ERROR = 1e-9;

  private Quantizer() {}

  /// Reduces an image to at most `maxColors` colours. An image that already has so few colours is
  /// returned as is.
  ///
  /// @param source the pixels
  /// @param maxColors from 2 to 256
  /// @param dithering how to handle errors
  /// @return pixels with fewer colours
  public static Raster reduce(Raster source, int maxColors, Dithering dithering) {
    if (ColorTable.count(source.argb(), maxColors).size() <= maxColors) {
      return source;
    }
    // Fully transparent pixels look the same whatever their colour, so give them only one.
    int[] pixels = source.argb().clone();
    for (int i = 0; i < pixels.length; i++) {
      if (Pixels.alpha(pixels[i]) == 0) {
        pixels[i] = Pixels.TRANSPARENT;
      }
    }
    var colors = ColorTable.count(pixels, Integer.MAX_VALUE);
    if (colors.size() > maxColors) {
      var palette = new Palette(medianCut(colors, maxColors));
      switch (dithering) {
        case NONE -> {
          for (int i = 0; i < pixels.length; i++) {
            pixels[i] = palette.nearest(pixels[i]);
          }
        }
        case FLOYD_STEINBERG -> dither(pixels, source.width(), palette);
      }
    }
    return new Raster(source.size(), pixels);
  }

  private static void dither(int[] pixels, int width, Palette palette) {
    var errors = new ErrorDiffusion(width, Pixels.CHANNELS);
    for (int start = 0; start < pixels.length; start += width) {
      for (int x = 0; x < width; x++) {
        int color = pixels[start + x];
        if (color == Pixels.TRANSPARENT) {
          // Keep transparent areas clean.
          pixels[start + x] = palette.nearest(color);
          continue;
        }
        int wanted = 0;
        for (int c = 0; c < Pixels.CHANNELS; c++) {
          int level = component(color, c) + errors.at(x, c);
          wanted |= Math.clamp(level, 0, Pixels.MAX_LEVEL) << c * Byte.SIZE;
        }
        int chosen = palette.nearest(wanted);
        for (int c = 0; c < Pixels.CHANNELS; c++) {
          errors.spread(x, c, component(wanted, c) - component(chosen, c));
        }
        pixels[start + x] = chosen;
      }
      errors.nextRow();
    }
  }

  /// Channel 0 is blue, 1 green, 2 red and 3 alpha.
  private static int component(int color, int channel) {
    return color >>> channel * Byte.SIZE & Pixels.MAX_LEVEL;
  }

  /// Repeatedly splits the group of colours with the largest error at its median.
  private static int[] medianCut(ColorTable counts, int maxColors) {
    // Each entry has a colour in the upper half and its number of pixels in the lower half.
    long[] entries =
        IntStream.of(counts.colors())
            .mapToLong(color -> (long) color << Integer.SIZE | counts.get(color))
            .toArray();
    long[] scratch = new long[entries.length];
    var boxes =
        new PriorityQueue<Box>(
            Comparator.comparingDouble(Box::error).reversed().thenComparingInt(Box::from));
    boxes.add(Box.of(entries, 0, entries.length));
    while (boxes.size() < maxColors && boxes.element().error > 0) {
      var box = boxes.remove();
      int middle = box.split(entries, scratch);
      boxes.add(Box.of(entries, box.from, middle));
      boxes.add(Box.of(entries, middle, box.to));
    }
    return boxes.stream().mapToInt(box -> box.average(entries)).toArray();
  }

  private static int color(long entry) {
    return (int) (entry >>> Integer.SIZE);
  }

  private static int pixels(long entry) {
    return (int) entry;
  }

  /// A range of the entries.
  ///
  /// @param channel the channel that varies the most
  /// @param error total squared deviation in that channel. 0 means that all colours are equal.
  private record Box(int from, int to, int channel, double error) {
    static Box of(long[] entries, int from, int to) {
      int widest = 0;
      double largest = -1;
      for (int c = 0; c < Pixels.CHANNELS; c++) {
        long count = 0;
        long sum = 0;
        long squares = 0;
        int low = Pixels.MAX_LEVEL;
        int high = 0;
        for (int i = from; i < to; i++) {
          long pixels = pixels(entries[i]);
          int value = component(color(entries[i]), c);
          count += pixels;
          sum += pixels * value;
          squares += pixels * value * value;
          low = Math.min(low, value);
          high = Math.max(high, value);
        }
        // Rounding must not make a box with different colours look finished.
        double error =
            low == high ? 0 : Math.max(SMALLEST_ERROR, squares - (double) sum * sum / count);
        if (error > largest) {
          widest = c;
          largest = error;
        }
      }
      return new Box(from, to, widest, largest);
    }

    /// Orders the range by the widest channel and returns the start of the upper half. Both halves
    /// get at least one colour.
    int split(long[] entries, long[] scratch) {
      long[] pixels = new long[Pixels.LEVELS];
      int[] starts = new int[Pixels.LEVELS + 1];
      long total = 0;
      for (int i = from; i < to; i++) {
        int value = component(color(entries[i]), channel);
        int count = pixels(entries[i]);
        pixels[value] += count;
        starts[value + 1]++;
        total += count;
      }
      int highest = Pixels.MAX_LEVEL;
      while (starts[highest + 1] == 0) {
        highest--;
      }
      int cut = 0;
      for (long below = pixels[0]; below * 2 < total; below += pixels[cut]) {
        cut++;
      }
      if (cut == highest) {
        do {
          cut--;
        } while (starts[cut + 1] == 0);
      }
      for (int value = 0; value < Pixels.LEVELS; value++) {
        starts[value + 1] += starts[value];
      }
      int middle = from + starts[cut + 1];
      for (int i = from; i < to; i++) {
        scratch[from + starts[component(color(entries[i]), channel)]++] = entries[i];
      }
      System.arraycopy(scratch, from, entries, from, to - from);
      return middle;
    }

    /// The mean colour, where opaque pixels count for more than transparent ones.
    int average(long[] entries) {
      long count = 0;
      long opacity = 0;
      long red = 0;
      long green = 0;
      long blue = 0;
      for (int i = from; i < to; i++) {
        int color = color(entries[i]);
        long pixels = pixels(entries[i]);
        long weight = pixels * Pixels.alpha(color);
        count += pixels;
        opacity += weight;
        red += weight * Pixels.red(color);
        green += weight * Pixels.green(color);
        blue += weight * Pixels.blue(color);
      }
      int alpha = mean(opacity, count);
      if (alpha == 0) {
        // Transparent pixels are always 0, so a leftover colour here would push them elsewhere.
        return Pixels.TRANSPARENT;
      }
      return Pixels.pack(alpha, mean(red, opacity), mean(green, opacity), mean(blue, opacity));
    }

    /// Divides a sum by its total weight, rounding to nearest.
    private static int mean(long sum, long weight) {
      return (int) ((sum + weight / 2) / weight);
    }
  }

  /// Finds the closest colour, remembering recent answers.
  private static final class Palette {
    private static final int CACHE_BITS = 16;

    private final int[] colors;
    private final int[] keys = new int[1 << CACHE_BITS];
    private final int[] answers = new int[1 << CACHE_BITS];
    private final boolean[] known = new boolean[1 << CACHE_BITS];

    Palette(int[] colors) {
      this.colors = colors;
    }

    int nearest(int color) {
      int slot = color * ColorTable.HASH_MULTIPLIER >>> Integer.SIZE - CACHE_BITS;
      if (!known[slot] || keys[slot] != color) {
        keys[slot] = color;
        answers[slot] = search(color);
        known[slot] = true;
      }
      return answers[slot];
    }

    private int search(int color) {
      int best = 0;
      int bestDistance = Integer.MAX_VALUE;
      for (int candidate : colors) {
        // Green usually differs the most, so checking it first rules out most candidates early.
        int green = Pixels.green(color) - Pixels.green(candidate);
        int distance = green * green;
        if (distance >= bestDistance) {
          continue;
        }
        int red = Pixels.red(color) - Pixels.red(candidate);
        int blue = Pixels.blue(color) - Pixels.blue(candidate);
        int alpha = Pixels.alpha(color) - Pixels.alpha(candidate);
        distance += red * red + blue * blue + alpha * alpha;
        if (distance < bestDistance) {
          best = candidate;
          bestDistance = distance;
        }
      }
      return best;
    }
  }
}
