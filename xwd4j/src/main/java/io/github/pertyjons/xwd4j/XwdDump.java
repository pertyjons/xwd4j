package io.github.pertyjons.xwd4j;

import io.github.pertyjons.xwd4j.internal.XwdDecoder;
import io.github.pertyjons.xwd4j.internal.XwdFile;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/// A complete XWD file, including its header, window name and colour map. Use it when the image
/// alone is not enough. Writing it with [Xwd#write(XwdDump, java.nio.file.Path)] gives the same
/// bytes that were read.
///
/// Dumps are immutable. Two dumps are equal only if they are the same object.
public final class XwdDump {
  private final XwdFile file;

  XwdDump(XwdFile file) {
    this.file = file;
  }

  XwdFile file() {
    return file;
  }

  /// The file header.
  ///
  /// @return the header
  public XwdHeader header() {
    return file.header();
  }

  /// The name of the dumped window, decoded as UTF-8 or else as ISO 8859-1.
  ///
  /// @return the name, possibly empty
  public WindowName windowName() {
    byte[] bytes = file.name();
    int length = 0;
    while (length < bytes.length && bytes[length] != 0) {
      length++;
    }
    try {
      var decoded = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes, 0, length));
      return new WindowName(decoded.toString());
    } catch (CharacterCodingException _) {
      return new WindowName(new String(bytes, 0, length, StandardCharsets.ISO_8859_1));
    }
  }

  /// The colour map. True colour files often have one that the image does not use.
  ///
  /// @return an unmodifiable list, possibly empty
  public List<XwdColor> colors() {
    return file.colors();
  }

  /// Decodes the pixels. The image is always opaque, because XWD does not record alpha.
  ///
  /// @return the image
  /// @throws ImageFormatException if the colours cannot be determined
  public Image toImage() throws ImageFormatException {
    return Image.wrap(XwdDecoder.decode(file));
  }

  /// Describes the dump without its pixels.
  @Override
  public String toString() {
    return "XwdDump[" + header().size() + ", " + windowName() + "]";
  }
}
