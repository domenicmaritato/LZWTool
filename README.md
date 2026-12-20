# LZWTool

A Java implementation of the Lempel–Ziv–Welch (LZW) compression algorithm featuring variable-width codewords, customizable alphabets, and configurable dictionary management.

## Features

- LZW compression and decompression
- Configurable minimum and maximum codeword widths
- Custom alphabet initialization
- Dynamic dictionary expansion
- Freeze and reset dictionary policies
- Ternary search trie (TST) for sequence lookup
- Bit-level input and output
- Embedded compression metadata and end-of-file markers

## Technical Implementation

### Compression

The encoder uses a ternary search trie to identify previously encountered character sequences and assign them dictionary codes. Codeword widths increase dynamically as the dictionary grows, allowing the compressed output to use fewer bits when possible.

### Decompression

The decoder reconstructs the original input using an indexed lookup table. Dictionary entries are rebuilt during decompression without requiring the complete compression dictionary to be stored in the output file.

### Dictionary Management

Two policies control behavior when the dictionary reaches maximum capacity:

- **Freeze:** Stops adding new dictionary entries while preserving existing entries.
- **Reset:** Reinitializes the dictionary and resets the codeword width.

The compressed stream includes metadata and control markers to maintain synchronization between the encoder and decoder.

## Technologies & Concepts

- Java
- LZW compression
- Ternary search tries
- Dictionary-based encoding
- Bit manipulation
- Binary stream processing
- Variable-width codewords
- Command-line argument parsing

## Project Context

Developed as part of Algorithms and Data Structures coursework at the University of Pittsburgh. The project explores compression algorithms, efficient data representation, and custom data structures.
