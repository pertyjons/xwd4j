package io.github.pertyjons.xwd4j;

/// A colour channel that an XWD colour map entry can set.
public enum RgbChannel {
  /// The red channel, `DoRed` in X11.
  RED(1, "The red channel, DoRed in X11"),
  /// The green channel, `DoGreen` in X11.
  GREEN(2, "The green channel, DoGreen in X11"),
  /// The blue channel, `DoBlue` in X11.
  BLUE(4, "The blue channel, DoBlue in X11");

  private final int flag;
  private final String description;

  RgbChannel(int flag, String description) {
    this.flag = flag;
    this.description = description;
  }

  /// The bit that stands for this channel in the file.
  ///
  /// @return 1, 2 or 4
  public int flag() {
    return flag;
  }

  /// Explains the channel.
  ///
  /// @return a short text in English
  public String description() {
    return description;
  }
}
