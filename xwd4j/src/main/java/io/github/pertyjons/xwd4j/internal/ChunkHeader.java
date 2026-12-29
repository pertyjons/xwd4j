package io.github.pertyjons.xwd4j.internal;

/// The start of a PNG chunk.
///
/// @param type classification used for decoding
/// @param name four-letter name in the file
/// @param length number of data bytes that follow
record ChunkHeader(ChunkType type, String name, int length) {}
