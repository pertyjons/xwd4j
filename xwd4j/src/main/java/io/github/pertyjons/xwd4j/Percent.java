package io.github.pertyjons.xwd4j;

/// A positive percentage, where 100 means unchanged.
///
/// @param value the percentage, finite and greater than 0
public record Percent(double value) {
  /// Rejects zero, negative and non-finite percentages.
  public Percent {
    if (!Double.isFinite(value) || value <= 0) {
      throw new IllegalArgumentException("Percent must be positive and finite, got " + value);
    }
  }

  /// Creates a percentage.
  ///
  /// @param value the percentage, for example 50 for half size
  /// @return the percentage
  public static Percent of(double value) {
    return new Percent(value);
  }
}
