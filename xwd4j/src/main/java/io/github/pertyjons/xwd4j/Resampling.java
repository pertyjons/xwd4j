package io.github.pertyjons.xwd4j;

/// How pixels are computed when an image changes size.
public enum Resampling {
  /// [#AREA] along each axis that shrinks and [#BILINEAR] along each axis that grows.
  AUTO("Uses AREA along each axis that shrinks and BILINEAR along each axis that grows"),
  /// Copies the nearest pixel. Keeps hard edges and adds no new colours.
  NEAREST("Copies the nearest pixel, which keeps hard edges and adds no new colours"),
  /// Blends the two nearest pixels along each axis. Smooth when enlarging.
  BILINEAR("Blends the two nearest pixels along each axis, which is smooth when enlarging"),
  /// Averages all covered pixels. Keeps text readable when shrinking.
  AREA("Averages all covered pixels, which keeps text readable when shrinking");

  private final String description;

  Resampling(String description) {
    this.description = description;
  }

  /// Explains the method in one sentence.
  ///
  /// @return an English description
  public String description() {
    return description;
  }
}
