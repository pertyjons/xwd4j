package io.github.pertyjons.xwd4j;

/// A zlib compression level for PNG files. The level never affects image quality.
///
/// @param value from 0 (no compression) to 9 (smallest file)
public record CompressionLevel(int value) {
  private static final int MAX = 9;

  /// Fast compression with larger files.
  public static final CompressionLevel FASTEST = new CompressionLevel(1);

  /// The usual balance between speed and size.
  public static final CompressionLevel DEFAULT = new CompressionLevel(6);

  /// The smallest files, written more slowly.
  public static final CompressionLevel SMALLEST = new CompressionLevel(MAX);

  /// Rejects levels that zlib does not have.
  public CompressionLevel {
    if (value < 0 || value > MAX) {
      throw new IllegalArgumentException("Compression level must be 0-" + MAX + ", got " + value);
    }
  }
}
