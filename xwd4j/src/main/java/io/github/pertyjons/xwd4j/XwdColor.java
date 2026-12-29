package io.github.pertyjons.xwd4j;

import io.github.pertyjons.xwd4j.internal.Unsigned;
import java.util.Set;

/// An entry in an XWD colour map.
///
/// @param pixel the pixel value it describes, as an unsigned 32-bit value in an `int`
/// @param red red from 0 to 65535
/// @param green green from 0 to 65535
/// @param blue blue from 0 to 65535
/// @param channels the channels that the entry sets. Some programs leave this empty and mean all.
public record XwdColor(int pixel, int red, int green, int blue, Set<RgbChannel> channels) {
  /// Rejects values that do not fit the file format, and copies the set.
  public XwdColor {
    if (((red | green | blue) & ~Unsigned.MAX_CARD16) != 0) {
      throw new IllegalArgumentException("Colour channels must be 0-65535");
    }
    channels = Set.copyOf(channels);
  }
}
