import io.github.pertyjons.xwd4j.Argb;
import io.github.pertyjons.xwd4j.ColorCount;
import io.github.pertyjons.xwd4j.CompressionLevel;
import io.github.pertyjons.xwd4j.Image;
import io.github.pertyjons.xwd4j.ImageFormatException;
import io.github.pertyjons.xwd4j.Percent;
import io.github.pertyjons.xwd4j.Png;
import io.github.pertyjons.xwd4j.PngBase64;
import io.github.pertyjons.xwd4j.PngOptions;
import io.github.pertyjons.xwd4j.WindowName;
import io.github.pertyjons.xwd4j.Xwd;
import io.github.pertyjons.xwd4j.XwdOptions;
import io.github.pertyjons.xwd4j.XwdToPng;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

final class ConvertExample {
  private ConvertExample() {}

  static void convert() throws IOException {
    // @start region="convert"
    XwdToPng.convert(Path.of("screen.xwd"), Path.of("screen.png"));

    // Half the size in shades of grey.
    XwdToPng.convert(
        Path.of("screen.xwd"),
        Path.of("small.png"),
        image -> image.scale(Percent.of(50)).grayscale());
    // @end
  }

  static void chain() throws IOException {
    // @start region="chain"
    Image image = Xwd.read(Path.of("screen.xwd"));
    Image small = image.scale(Percent.of(50)).grayscale().reduceColors(ColorCount.of(16));
    Png.write(small, Path.of("small.png"));
    // @end
  }

  static void base64() throws IOException {
    // @start region="base64"
    String text = PngBase64.encode(Xwd.read(Path.of("screen.xwd")));
    Image image = PngBase64.decode(text);

    String html = "<img alt='Screenshot' src='" + PngBase64.toDataUri(image) + "'>";
    // @end
    Files.writeString(Path.of("screen.html"), html);
  }

  static void options(Image image) throws IOException {
    // @start region="options"
    var png = PngOptions.DEFAULT.withCompression(CompressionLevel.SMALLEST);
    Png.write(image, Path.of("small.png"), png);

    var xwd =
        XwdOptions.DEFAULT
            .withWindowName(new WindowName("Terminal"))
            .withBackground(Argb.WHITE);
    Xwd.write(image, Path.of("terminal.xwd"), xwd);
    // @end
  }

  static String errors(Path file) throws IOException {
    // @start region="errors"
    try {
      return "Size: " + Xwd.read(file).size();
    } catch (ImageFormatException e) {
      return switch (e.error()) {
        case NOT_RECOGNIZED -> "This is not an XWD file";
        case UNSUPPORTED_VERSION, UNSUPPORTED_FEATURE -> "This kind of file is not supported";
        case TOO_LARGE -> "The image is too large";
        case TRUNCATED -> "The file is incomplete";
        default -> "The file is damaged: " + e.getMessage(); // Also covers errors added later.
      };
    }
    // @end
  }
}
