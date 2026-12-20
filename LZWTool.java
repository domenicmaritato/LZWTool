import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class LZWTool {

	public static void main(String[] args) throws IOException {

		String alphabetPath = null;
		String policy = "freeze";
		String mode = null;
		int maxBits = 16;
		int minBits = 9;

		for (int i = 0; i < args.length; i++) {
			switch (args[i]) {
				case "--mode": {
					mode = args[++i];
					break;
				}
				case "--minW": {
					minBits = Integer.parseInt(args[++i]);
					break;
				}
				case "--maxW": {
					maxBits = Integer.parseInt(args[++i]);
					break;
				}
				case "--policy": {
					policy = args[++i];
					break;
				}
				case "--alphabet": {
					alphabetPath = args[++i];
					break;
				}
				default: {
					System.err.println("Unknown argument: " + args[i]);
					System.exit(2);
				}
			}
		}

		if ("expand".equals(mode)) {
			decodeStream();
		} else {
			List<String> syms = readSymbolFile(alphabetPath);
			encodeStream(syms, minBits, maxBits, policy);
		}
	}

	static List<String> readSymbolFile(String path) throws IOException {

		List<String> syms = new ArrayList<>();
		LinkedHashSet<String> dupeCheck = new LinkedHashSet<>();

		// Use BufferedReader instead of Scanner so that U+0085 (NEL) and other
		// Unicode line-separator chars are not consumed as line terminators.
		// BufferedReader.readLine() only splits on \n, \r, and \r\n.
		BufferedReader br = new BufferedReader(
				new InputStreamReader(new FileInputStream(path), StandardCharsets.UTF_8));
		String ln;
		while ((ln = br.readLine()) != null) {
			if (ln.isEmpty()) {
				continue;
			}
			String ch = String.valueOf(ln.charAt(0)); // take first char of each line
			if (dupeCheck.add(ch)) {
				syms.add(ch);
			}
		}
		br.close();

		if (dupeCheck.add(String.valueOf((char) 10))) {
			syms.add(String.valueOf((char) 10));
		}

		if (dupeCheck.add(String.valueOf((char) 13))) {
			syms.add(String.valueOf((char) 13));
		}

		return syms;
	}

	private static void encodeStream(List<String> syms, int minBits, int maxBits, String tablePolicy) {

		BinaryStdOut.write(minBits - 1, 4);
		BinaryStdOut.write(maxBits - 1, 4);

		if (tablePolicy.equals("reset")) {
			BinaryStdOut.write(1, 1);
		} else {
			BinaryStdOut.write(0, 1);
		}

		// Write symCount as 8 bits; 256 symbols wraps to 0 (& 0xFF), decoder treats 0 as 256.
		BinaryStdOut.write(syms.size() & 0xFF, 8);

		for (String s : syms) {
			BinaryStdOut.write((byte) s.charAt(0));
		}

		TSTmod<Integer> dict = new TSTmod<>();
		for (int i = 0; i < syms.size(); i++) {
			dict.put(new StringBuilder(syms.get(i)), i);
		}

		// syms.size() = EOF marker (last code written, tells decoder to stop)
		// syms.size()+1 = reset marker (written before wiping the table)
		// syms.size()+2 = first real dictionary entry
		int eofCode = syms.size();
		int resetCode = syms.size() + 1;
		int freeSlot = syms.size() + 2;
		int curWidth = minBits;
		int widthCap = 1 << curWidth;

		// bump width until both sentinel codes fit in curWidth bits
		while (widthCap <= resetCode && curWidth < maxBits) {
			curWidth++;
			widthCap = 1 << curWidth;
		}

		StringBuilder match = new StringBuilder();

		while (!BinaryStdIn.isEmpty()) {
			char incoming = (char) (BinaryStdIn.readByte() & 0xFF);
			StringBuilder longer = new StringBuilder(match).append(incoming);

			if (dict.contains(longer)) {
				match = longer;
				continue;
			}

			// if match is empty or the char isn't in the alphabet, skip it
			if (match.length() == 0 || dict.get(match) == null) {
				match = new StringBuilder().append(incoming);
				continue;
			}

			BinaryStdOut.write(dict.get(match), curWidth);

			if (freeSlot < (1 << maxBits)) {
				dict.put(longer, freeSlot++);

				if (freeSlot > widthCap && curWidth < maxBits) {
					curWidth++;
					widthCap = 1 << curWidth;
				}
			} else {
				if (tablePolicy.equals("reset")) {
					BinaryStdOut.write(resetCode, curWidth); // tell decoder to reset too

					dict = new TSTmod<>();
					for (int i = 0; i < syms.size(); i++) {
						dict.put(new StringBuilder(syms.get(i)), i);
					}

					freeSlot = syms.size() + 2;
					curWidth = minBits;
					widthCap = 1 << curWidth;

					// bump width again after reset so sentinels still fit
					while (widthCap <= resetCode && curWidth < maxBits) {
						curWidth++;
						widthCap = 1 << curWidth;
					}
				}
			}

			match = new StringBuilder().append(incoming);
		}

		if (match.length() > 0 && dict.get(match) != null) {
			BinaryStdOut.write(dict.get(match), curWidth);
		}

		BinaryStdOut.write(eofCode, curWidth); // marks end of stream for decoder

		BinaryStdOut.close();
	}

	private static void decodeStream() {

		int minBits = BinaryStdIn.readInt(4) + 1;
		int maxBits = BinaryStdIn.readInt(4) + 1;

		BinaryStdIn.readInt(1); // policy bit - not needed, resets come through as resetCode

		int symCount = BinaryStdIn.readInt(8);
		// 256 symbols wraps to 0 in 8 bits; treat 0 as 256
		if (symCount == 0) symCount = 256;

		List<String> syms = new ArrayList<>();

		for (int i = 0; i < symCount; i++) {
			syms.add(String.valueOf((char) (BinaryStdIn.readByte() & 0xFF)));
		}

		String[] lookupTable = new String[1 << maxBits];

		for (int i = 0; i < syms.size(); i++) {
			lookupTable[i] = syms.get(i);
		}

		int eofCode = syms.size();
		int resetCode = syms.size() + 1;
		int curWidth = minBits;
		int freeSlot = syms.size() + 2;
		int widthCap = 1 << curWidth;

		// bump width until both sentinel codes fit in curWidth bits
		while (widthCap <= resetCode && curWidth < maxBits) {
			curWidth++;
			widthCap = 1 << curWidth;
		}

		// read first code separately - no table entry gets added for it
		int codeword = BinaryStdIn.readInt(curWidth);
		if (codeword == eofCode) {
			BinaryStdOut.close();
			return;
		}
		String decoded = lookupTable[codeword];
		BinaryStdOut.write(decoded);

		while (!BinaryStdIn.isEmpty()) {

			String lastDecoded = decoded;
			codeword = BinaryStdIn.readInt(curWidth);

			if (codeword == eofCode) {
				break;
			}

			if (codeword == resetCode) {
				lookupTable = new String[1 << maxBits];
				for (int i = 0; i < syms.size(); i++) {
					lookupTable[i] = syms.get(i);
				}

				freeSlot = syms.size() + 2;
				curWidth = minBits;
				widthCap = 1 << curWidth;

				// bump width again after reset so sentinels still fit
				while (widthCap <= resetCode && curWidth < maxBits) {
					curWidth++;
					widthCap = 1 << curWidth;
				}

				// treat the first code after reset like the initial read above:
				// output it but don't add a table entry
				if (BinaryStdIn.isEmpty()) {
					break;
				}
				codeword = BinaryStdIn.readInt(curWidth);
				if (codeword == eofCode) {
					break;
				}
				decoded = lookupTable[codeword];
				BinaryStdOut.write(decoded);
				continue;
			}

			if (codeword == freeSlot) {
				decoded = lastDecoded + lastDecoded.charAt(0);
			} else {
				decoded = lookupTable[codeword];
			}

			BinaryStdOut.write(decoded);

			if (freeSlot < (1 << maxBits)) {
				lookupTable[freeSlot] = lastDecoded + decoded.charAt(0);
				freeSlot++;

				if (freeSlot == widthCap && curWidth < maxBits) {
					curWidth++;
					widthCap = 1 << curWidth;
				}
			}
		}

		BinaryStdOut.close();
	}
}
