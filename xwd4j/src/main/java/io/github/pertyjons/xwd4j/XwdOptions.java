package io.github.pertyjons.xwd4j;

import static java.util.Objects.requireNonNull;

import java.nio.charset.StandardCharsets;
import java.util.Objects;

/// Immutable settings for writing XWD files. Start from [#DEFAULT] and change what you need:
///
/// {@snippet file="ConvertExample.java" region="options"}
public final class XwdOptions {
  /// The longest window name, 4096 bytes in UTF-8.
  public static final int MAX_NAME_BYTES = 4096;

  /// No window name and a black background.
  public static final XwdOptions DEFAULT = new XwdOptions(WindowName.EMPTY, Argb.BLACK);

  private final WindowName windowName;
  private final Argb background;

  private XwdOptions(WindowName windowName, Argb background) {
    this.windowName = windowName;
    this.background = background;
  }

  /// Changes the window name.
  ///
  /// @param windowName name stored in the file
  /// @return changed settings
  /// @throws IllegalArgumentException if the name is longer than [#MAX_NAME_BYTES]
  public XwdOptions withWindowName(WindowName windowName) {
    int length = windowName.value().getBytes(StandardCharsets.UTF_8).length;
    if (length > MAX_NAME_BYTES) {
      throw new IllegalArgumentException(
          "Window name is " + length + " bytes, expected at most " + MAX_NAME_BYTES);
    }
    return new XwdOptions(windowName, background);
  }

  /// Changes the colour placed behind transparent pixels, since XWD has no alpha.
  ///
  /// @param background opaque colour
  /// @return changed settings
  /// @throws IllegalArgumentException if the colour is not opaque
  public XwdOptions withBackground(Argb background) {
    requireNonNull(background, "background");
    if (!background.isOpaque()) {
      throw new IllegalArgumentException("Background must be opaque, got " + background);
    }
    return new XwdOptions(windowName, background);
  }

  /// The window name.
  ///
  /// @return name stored in the file
  public WindowName windowName() {
    return windowName;
  }

  /// The colour placed behind transparent pixels.
  ///
  /// @return opaque colour
  public Argb background() {
    return background;
  }

  /// Compares all settings.
  @Override
  public boolean equals(Object other) {
    return other instanceof XwdOptions options
        && windowName.equals(options.windowName)
        && background.equals(options.background);
  }

  /// A hash of all settings.
  @Override
  public int hashCode() {
    return Objects.hash(windowName, background);
  }

  /// Lists all settings.
  @Override
  public String toString() {
    return "XwdOptions[" + windowName + ", background=" + background + "]";
  }
}
