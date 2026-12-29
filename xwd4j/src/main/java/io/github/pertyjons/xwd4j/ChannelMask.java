package io.github.pertyjons.xwd4j;

/// The bits of an XWD pixel that hold one colour channel.
///
/// @param bits a single run of one bits, or 0 if the channel is not stored in the pixel
public record ChannelMask(int bits) {
  /// Rejects masks with gaps, which X11 does not allow.
  public ChannelMask {
    int run = bits >>> Integer.numberOfTrailingZeros(bits);
    if (bits != 0 && (run & run + 1) != 0) {
      throw new IllegalArgumentException("Channel mask has gaps: 0x" + Integer.toHexString(bits));
    }
  }

  /// The position of the lowest bit.
  ///
  /// @return from 0 to 31, or 0 for an empty mask
  public int shift() {
    return bits == 0 ? 0 : Integer.numberOfTrailingZeros(bits);
  }

  /// The number of bits in the channel.
  ///
  /// @return from 0 to 32
  public int width() {
    return Integer.bitCount(bits);
  }

  /// Formats the mask in hexadecimal.
  @Override
  public String toString() {
    return "0x%08X".formatted(bits);
  }
}
