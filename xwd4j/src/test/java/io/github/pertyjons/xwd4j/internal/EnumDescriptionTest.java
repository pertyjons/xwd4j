package io.github.pertyjons.xwd4j.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class EnumDescriptionTest {
  @Test
  void internalEnumsDescribeThemselves() {
    var descriptions =
        Stream.of(
                Arrays.stream(ChunkType.values()).map(ChunkType::description),
                Arrays.stream(PngColorType.values()).map(PngColorType::description),
                Arrays.stream(PngFilter.values()).map(PngFilter::description))
            .flatMap(texts -> texts)
            .toList();
    assertTrue(descriptions.stream().noneMatch(String::isBlank));
    assertEquals(descriptions.size(), descriptions.stream().distinct().count());
  }
}
