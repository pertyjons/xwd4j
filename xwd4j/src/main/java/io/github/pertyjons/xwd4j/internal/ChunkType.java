package io.github.pertyjons.xwd4j.internal;

/// The PNG chunks that affect decoding. All others are either skipped or rejected.
enum ChunkType {
  IHDR("image header"),
  PLTE("palette"),
  TRNS("transparency"),
  IDAT("image data"),
  IEND("end of image"),
  OTHER_ANCILLARY("optional metadata"),
  OTHER_CRITICAL("unknown critical chunk");

  private final String description;

  ChunkType(String description) {
    this.description = description;
  }

  String description() {
    return description;
  }

  static ChunkType fromName(String name) {
    return switch (name) {
      case "IHDR" -> IHDR;
      case "PLTE" -> PLTE;
      case "tRNS" -> TRNS;
      case "IDAT" -> IDAT;
      case "IEND" -> IEND;
      default -> Character.isLowerCase(name.charAt(0)) ? OTHER_ANCILLARY : OTHER_CRITICAL;
    };
  }
}
