package io.github.pertyjons.xwd4j;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/// Compares the decoders with what ImageMagick reads. See `generate-fixtures.sh`.
class FixtureTest {
  private static Path directory() throws URISyntaxException {
    return Path.of(FixtureTest.class.getResource("/fixtures").toURI());
  }

  static List<Path> images() throws IOException, URISyntaxException {
    try (Stream<Path> files = Files.list(directory())) {
      return files.filter(file -> !file.toString().endsWith(".rgba")).sorted().toList();
    }
  }

  @Test
  void findsTheFixtures() throws Exception {
    assertEquals(35, images().size());
  }

  /// Files written by `xwd` itself, from an X server that showed only a small test image.
  @Test
  void readsRealDumps() throws Exception {
    var pixels = directory().resolve("real-window.xwd");
    var planes = directory().resolve("real-window-xy.xwd");
    var dump = Xwd.readDump(pixels, PixelLimit.DEFAULT);
    assertEquals(new WindowName("xwd4j-test"), dump.windowName());
    assertEquals(ImageSize.of(44, 28), dump.header().size());
    assertEquals(256, dump.colors().size());
    assertEquals(dump.toImage(), Xwd.read(planes));

    for (var file : List.of(pixels, planes)) {
      var out = new ByteArrayOutputStream();
      Xwd.write(Xwd.readDump(file, PixelLimit.DEFAULT), out);
      assertArrayEquals(Files.readAllBytes(file), out.toByteArray());
    }
  }

  @ParameterizedTest
  @MethodSource("images")
  void matchesImageMagick(Path file) throws Exception {
    var name = file.getFileName().toString();
    var image = name.endsWith(".png") ? Png.read(file) : Xwd.read(file);
    var rgba =
        ByteBuffer.wrap(Files.readAllBytes(file.resolveSibling(name.replace('.', '-') + ".rgba")));
    int[] expected =
        IntStream.range(0, rgba.capacity() / 4)
            .map(i -> Integer.rotateRight(rgba.getInt(i * 4), 8))
            .toArray();

    int[] actual = image.toArgbArray();
    assertEquals(expected.length, actual.length);
    var differences =
        IntStream.range(0, actual.length)
            .filter(i -> expected[i] != actual[i])
            .mapToObj(i -> "%d: expected %08X, got %08X".formatted(i, expected[i], actual[i]))
            .toList();
    assertTrue(differences.isEmpty(), () -> name + " " + differences);
  }
}
