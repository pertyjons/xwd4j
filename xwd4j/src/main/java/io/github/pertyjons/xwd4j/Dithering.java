package io.github.pertyjons.xwd4j;

/// How rounding errors are handled when an image gets fewer colours.
public enum Dithering {
  /// Uses the closest colour for each pixel. Flat areas stay flat.
  NONE("Uses the closest colour for each pixel, so flat areas stay flat"),
  /// Spreads each error to neighbouring pixels. Better for photos and gradients.
  FLOYD_STEINBERG("Spreads each error to neighbouring pixels, which suits photos and gradients");

  private final String description;

  Dithering(String description) {
    this.description = description;
  }

  /// Explains the method in one sentence.
  ///
  /// @return an English description
  public String description() {
    return description;
  }
}
