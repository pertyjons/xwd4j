package io.github.pertyjons.xwd4j.internal;

import java.util.Arrays;

/// Floyd-Steinberg error buffers for one or more channels, in sixteenths.
final class ErrorDiffusion {
  // Shares of each error, in sixteenths.
  private static final int RIGHT = 7;
  private static final int BELOW_LEFT = 3;
  private static final int BELOW = 5;
  private static final int BELOW_RIGHT = 1;
  private static final int TOTAL_BITS = 4;
  private static final int HALF = 1 << TOTAL_BITS - 1;

  private final int channels;
  private int[] current;
  private int[] next;

  ErrorDiffusion(int width, int channels) {
    this.channels = channels;
    // One extra pixel on each side removes the need for edge checks.
    current = new int[(width + 2) * channels];
    next = new int[current.length];
  }

  /// The error to add to a channel, rounded.
  int at(int x, int channel) {
    return current[(x + 1) * channels + channel] + HALF >> TOTAL_BITS;
  }

  /// Shares an error between the pixels to the right and below.
  void spread(int x, int channel, int error) {
    int at = (x + 1) * channels + channel;
    current[at + channels] += error * RIGHT;
    next[at - channels] += error * BELOW_LEFT;
    next[at] += error * BELOW;
    next[at + channels] += error * BELOW_RIGHT;
  }

  void nextRow() {
    int[] swap = current;
    current = next;
    next = swap;
    Arrays.fill(next, 0);
  }
}
