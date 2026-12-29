package io.github.pertyjons.xwd4j;

import java.util.Arrays;
import java.util.Optional;

/// How X11 turns pixel values into colours.
public enum VisualClass {
  /// A fixed grey scale.
  STATIC_GRAY(0, "A fixed grey scale"),
  /// A changeable grey scale.
  GRAY_SCALE(1, "A changeable grey scale"),
  /// A fixed colour map.
  STATIC_COLOR(2, "A fixed colour map"),
  /// A changeable colour map.
  PSEUDO_COLOR(3, "A changeable colour map"),
  /// Red, green and blue stored in the pixel. Used by practically all modern displays.
  TRUE_COLOR(4, "Red, green and blue stored in the pixel, as on nearly all modern displays"),
  /// Red, green and blue stored in the pixel, each looked up in the colour map.
  DIRECT_COLOR(5, "Red, green and blue stored in the pixel, each looked up in the colour map");

  private final int code;
  private final String description;

  VisualClass(int code, String description) {
    this.code = code;
    this.description = description;
  }

  /// The value used in the file.
  ///
  /// @return the X11 constant
  public int code() {
    return code;
  }

  /// Explains the visual class in one sentence.
  ///
  /// @return an English description
  public String description() {
    return description;
  }

  /// Finds a visual class by its value in the file.
  ///
  /// @param code the X11 constant
  /// @return the visual class, or empty if the value is unknown
  public static Optional<VisualClass> fromCode(int code) {
    return Arrays.stream(values()).filter(visual -> visual.code == code).findFirst();
  }
}
