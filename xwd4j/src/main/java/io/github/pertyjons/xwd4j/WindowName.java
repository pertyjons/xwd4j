package io.github.pertyjons.xwd4j;

import static java.util.Objects.requireNonNull;

/// The name of the dumped window.
///
/// @param value the name, possibly empty and without NUL characters
public record WindowName(String value) {
  /// No name.
  public static final WindowName EMPTY = new WindowName("");

  /// Rejects NUL characters, which end the name in the file.
  public WindowName {
    requireNonNull(value, "value");
    if (value.indexOf('\0') >= 0) {
      throw new IllegalArgumentException("Window name contains a NUL character");
    }
  }
}
