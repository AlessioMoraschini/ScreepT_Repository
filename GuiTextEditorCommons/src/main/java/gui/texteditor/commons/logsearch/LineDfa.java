/**
 *
 * =========================================================================================
 *  Copyright (C) 2019-2026
 *
 *  AM-Design-Development - (Alessio Moraschini)
 * =========================================================================================
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file
 * except in compliance with the License. You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the
 * License is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND,
 * either express or implied. See the License for the specific language governing permissions
 * and limitations under the License.
 */
package gui.texteditor.commons.logsearch;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

/**
 * Tells whether a line contains a match of a regular expression with a deterministic automaton built while the text is read
 * (one table read per byte, no backtracking): the way the fastest grep tools do it, without any library. Only the regular part
 * of the java.util.regex syntax is handled (characters, escapes, classes, dot, groups, alternatives, greedy or lazy quantifiers);
 * anchors, word boundaries, look-arounds, back references, flags and possessive quantifiers give no program, and the caller uses
 * java.util.regex as before. Only ASCII text is matched here: a line with other bytes is reported so that the caller decodes it,
 * so the verdict is always the one of java.util.regex.
 */
final class LineDfa {

	/** Transition codes besides a state number: not built yet, non-ASCII byte, or (-3 - state) when the state accepts */
	static final int UNKNOWN = -1;
	static final int NON_ASCII = -2;
	private static final int ACCEPT_BASE = -3;

	private static final int MAX_NFA_STATES = 20000;
	private static final int MAX_STATES = 2048;

	private LineDfa() {
	}

	/** The expression as a non-deterministic automaton, shared by the threads (every thread builds its own {@link Dfa} on it) */
	static final class Program {
		private static final int CHAR = 0;
		private static final int SPLIT = 1;
		private static final int EMPTY = 2;
		private static final int MATCH = 3;

		private int[] type = new int[64];
		private int[] out1 = new int[64];
		private int[] out2 = new int[64];
		/** Bytes 0..63 and 64..127 accepted by a CHAR state */
		private long[] lo = new long[64];
		private long[] hi = new long[64];
		private int count;
		private int start;

		private int add(int kind, long l, long h, int a, int b) {
			if (count == type.length) {
				int size = count * 2;
				type = Arrays.copyOf(type, size);
				out1 = Arrays.copyOf(out1, size);
				out2 = Arrays.copyOf(out2, size);
				lo = Arrays.copyOf(lo, size);
				hi = Arrays.copyOf(hi, size);
			}
			if (count >= MAX_NFA_STATES) {
				throw new Unsupported();
			}
			type[count] = kind;
			lo[count] = l;
			hi[count] = h;
			out1[count] = a;
			out2[count] = b;
			return count++;
		}

		/** Sorted CHAR and MATCH states reachable from the given ones without reading a byte */
		int[] closure(int[] from, int n) {
			boolean[] seen = new boolean[count];
			int[] stack = new int[count];
			int top = 0;
			int[] result = new int[count];
			int size = 0;
			for (int i = 0; i < n; i++) {
				if (!seen[from[i]]) {
					seen[from[i]] = true;
					stack[top++] = from[i];
				}
			}
			while (top > 0) {
				int s = stack[--top];
				switch (type[s]) {
				case SPLIT:
					if (!seen[out2[s]]) {
						seen[out2[s]] = true;
						stack[top++] = out2[s];
					}
					// fall through: out1 too
				case EMPTY:
					if (!seen[out1[s]]) {
						seen[out1[s]] = true;
						stack[top++] = out1[s];
					}
					break;
				default:
					result[size++] = s;
				}
			}
			int[] sorted = Arrays.copyOf(result, size);
			Arrays.sort(sorted);
			return sorted;
		}

		boolean accepts(int[] set) {
			for (int s : set) {
				if (type[s] == MATCH) {
					return true;
				}
			}
			return false;
		}

		boolean matchesEmpty() {
			return accepts(closure(new int[] { start }, 1));
		}
	}

	/** Thrown while compiling when the expression needs something the automaton does not do */
	private static final class Unsupported extends RuntimeException {
		private static final long serialVersionUID = 1L;

		Unsupported() {
			super(null, null, false, false);
		}
	}

	/**
	 * @param regex the expression as given to {@link java.util.regex.Pattern} (already known to be valid)
	 * @param matchCase false when letters match in both cases (CASE_INSENSITIVE)
	 * @return the program, or null when java.util.regex must be used
	 */
	static Program compile(String regex, boolean matchCase) {
		try {
			Parser parser = new Parser(regex, matchCase);
			Node root = parser.alternation();
			if (parser.pos != regex.length()) {
				return null;
			}
			Program program = new Program();
			int match = program.add(Program.MATCH, 0, 0, -1, -1);
			int[] fragment = root.build(program);
			program.out1[fragment[1]] = match;
			program.start = fragment[0];
			return program;
		} catch (Unsupported | StackOverflowError e) {
			return null;
		}
	}

	// ------------------------------------------------------------------ syntax tree

	private abstract static class Node {
		/** Adds the states of this node; returns {start, end} where end is an EMPTY state whose out1 is still to be set */
		abstract int[] build(Program p);
	}

	private static final class CharNode extends Node {
		final long lo;
		final long hi;

		CharNode(long lo, long hi) {
			this.lo = lo;
			this.hi = hi;
		}

		@Override
		int[] build(Program p) {
			int end = p.add(Program.EMPTY, 0, 0, -1, -1);
			return new int[] { p.add(Program.CHAR, lo, hi, end, -1), end };
		}
	}

	private static final class SeqNode extends Node {
		final List<Node> items;

		SeqNode(List<Node> items) {
			this.items = items;
		}

		@Override
		int[] build(Program p) {
			if (items.isEmpty()) {
				int e = p.add(Program.EMPTY, 0, 0, -1, -1);
				return new int[] { e, e };
			}
			int[] first = items.get(0).build(p);
			int end = first[1];
			for (int i = 1; i < items.size(); i++) {
				int[] next = items.get(i).build(p);
				p.out1[end] = next[0];
				end = next[1];
			}
			return new int[] { first[0], end };
		}
	}

	private static final class AltNode extends Node {
		final List<Node> branches;

		AltNode(List<Node> branches) {
			this.branches = branches;
		}

		@Override
		int[] build(Program p) {
			int end = p.add(Program.EMPTY, 0, 0, -1, -1);
			int[] last = branches.get(branches.size() - 1).build(p);
			p.out1[last[1]] = end;
			int start = last[0];
			for (int i = branches.size() - 2; i >= 0; i--) {
				int[] b = branches.get(i).build(p);
				p.out1[b[1]] = end;
				start = p.add(Program.SPLIT, 0, 0, b[0], start);
			}
			return new int[] { start, end };
		}
	}

	private static final class RepNode extends Node {
		final Node body;
		final int min;
		/** -1: no upper bound */
		final int max;

		RepNode(Node body, int min, int max) {
			this.body = body;
			this.min = min;
			this.max = max;
		}

		@Override
		int[] build(Program p) {
			int start = p.add(Program.EMPTY, 0, 0, -1, -1);
			int end = start;
			for (int i = 0; i < min; i++) {
				int[] b = body.build(p);
				p.out1[end] = b[0];
				end = b[1];
			}
			if (max < 0) {
				// a loop: split between the body (that comes back to the split) and the way out
				int out = p.add(Program.EMPTY, 0, 0, -1, -1);
				int[] b = body.build(p);
				int split = p.add(Program.SPLIT, 0, 0, b[0], out);
				p.out1[end] = split;
				p.out1[b[1]] = split;
				return new int[] { start, out };
			}
			int out = p.add(Program.EMPTY, 0, 0, -1, -1);
			for (int i = min; i < max; i++) {
				int[] b = body.build(p);
				int split = p.add(Program.SPLIT, 0, 0, b[0], out);
				p.out1[end] = split;
				end = b[1];
			}
			p.out1[end] = out;
			return new int[] { start, out };
		}
	}

	// ------------------------------------------------------------------ parser

	private static final class Parser {
		private final String re;
		private final boolean matchCase;
		int pos;

		Parser(String re, boolean matchCase) {
			this.re = re;
			this.matchCase = matchCase;
		}

		private boolean more() {
			return pos < re.length();
		}

		private char peek() {
			return re.charAt(pos);
		}

		Node alternation() {
			List<Node> branches = new ArrayList<Node>();
			branches.add(sequence());
			while (more() && peek() == '|') {
				pos++;
				branches.add(sequence());
			}
			return branches.size() == 1 ? branches.get(0) : new AltNode(branches);
		}

		private Node sequence() {
			List<Node> items = new ArrayList<Node>();
			while (more() && peek() != '|' && peek() != ')') {
				items.add(repeat());
			}
			return new SeqNode(items);
		}

		private Node repeat() {
			Node node = atom();
			while (more()) {
				char c = peek();
				int min;
				int max;
				if (c == '*') {
					min = 0;
					max = -1;
					pos++;
				} else if (c == '+') {
					min = 1;
					max = -1;
					pos++;
				} else if (c == '?') {
					min = 0;
					max = 1;
					pos++;
				} else if (c == '{') {
					pos++;
					min = number();
					max = min;
					if (more() && peek() == ',') {
						pos++;
						max = more() && peek() == '}' ? -1 : number();
					}
					if (!more() || peek() != '}' || (max >= 0 && max < min) || min > 1000 || max > 1000) {
						throw new Unsupported();
					}
					pos++;
				} else {
					break;
				}
				if (more() && peek() == '?') {
					pos++; // lazy: the same lines match
				} else if (more() && peek() == '+') {
					throw new Unsupported(); // possessive: can change which lines match
				}
				node = new RepNode(node, min, max);
			}
			return node;
		}

		private int number() {
			int start = pos;
			while (more() && peek() >= '0' && peek() <= '9') {
				pos++;
			}
			if (pos == start || pos - start > 4) {
				throw new Unsupported();
			}
			return Integer.parseInt(re.substring(start, pos));
		}

		private Node atom() {
			char c = peek();
			switch (c) {
			case '(':
				pos++;
				if (more() && peek() == '?') {
					if (pos + 1 < re.length() && re.charAt(pos + 1) == ':') {
						pos += 2;
					} else {
						throw new Unsupported(); // look-around, flags, named or atomic group
					}
				}
				Node inner = alternation();
				if (!more() || peek() != ')') {
					throw new Unsupported();
				}
				pos++;
				return inner;
			case '[':
				long[] cls = charClass();
				return new CharNode(cls[0], cls[1]);
			case '.':
				pos++;
				long[] dot = range(0, 127);
				clear(dot, '\n');
				clear(dot, '\r');
				return new CharNode(dot[0], dot[1]);
			case '\\':
				pos++;
				long[] set = fold(escape());
				return new CharNode(set[0], set[1]);
			case '^':
			case '$':
			case ')':
			case '|':
			case '*':
			case '+':
			case '?':
			case '{':
				throw new Unsupported();
			default:
				if (c >= 128) {
					throw new Unsupported();
				}
				pos++;
				long[] one = fold(single(c));
				return new CharNode(one[0], one[1]);
			}
		}

		/** After a backslash: a class (\d, \w, \s and their opposites) or a single character; not folded */
		private long[] escape() {
			if (!more()) {
				throw new Unsupported();
			}
			char c = re.charAt(pos++);
			long[] set = new long[2];
			switch (c) {
			case 'd':
				return range(set, '0', '9');
			case 'D':
				return not(range(set, '0', '9'));
			case 'w':
				return word();
			case 'W':
				return not(word());
			case 's':
				return space();
			case 'S':
				return not(space());
			case 't':
				return single('\t');
			case 'n':
				return single('\n');
			case 'r':
				return single('\r');
			case 'f':
				return single('\f');
			case 'e':
				return single((char) 27);
			case 'a':
				return single((char) 7);
			case 'x':
				if (pos + 2 > re.length()) {
					throw new Unsupported();
				}
				int value;
				try {
					value = Integer.parseInt(re.substring(pos, pos + 2), 16);
				} catch (NumberFormatException e) {
					throw new Unsupported();
				}
				if (value >= 128) {
					throw new Unsupported();
				}
				pos += 2;
				return single((char) value);
			default:
				if (c < 128 && !Character.isLetterOrDigit(c)) {
					return single(c); // an escaped symbol stands for itself
				}
				throw new Unsupported(); // anchors, quoting, properties, back references...: java.util.regex does it
			}
		}

		private long[] charClass() {
			pos++; // [
			boolean negated = false;
			if (more() && peek() == '^') {
				negated = true;
				pos++;
			}
			if (more() && peek() == ']') {
				throw new Unsupported();
			}
			long[] set = new long[2];
			while (true) {
				if (!more()) {
					throw new Unsupported();
				}
				char c = peek();
				if (c == ']') {
					pos++;
					break;
				}
				if (c == '[' || (c == '&' && pos + 1 < re.length() && re.charAt(pos + 1) == '&')) {
					throw new Unsupported(); // union or intersection
				}
				int first;
				if (c == '\\') {
					pos++;
					int before = pos;
					long[] e = escape();
					if (Long.bitCount(e[0]) + Long.bitCount(e[1]) != 1 || "dDwWsS".indexOf(re.charAt(before)) >= 0) {
						set[0] |= e[0];
						set[1] |= e[1];
						continue; // a class: never the start of a range
					}
					first = e[0] != 0 ? Long.numberOfTrailingZeros(e[0]) : 64 + Long.numberOfTrailingZeros(e[1]);
				} else {
					if (c >= 128) {
						throw new Unsupported();
					}
					pos++;
					first = c;
				}
				if (more() && peek() == '-' && pos + 1 < re.length() && re.charAt(pos + 1) != ']') {
					pos++;
					char d = peek();
					int last;
					if (d == '\\') {
						pos++;
						int before = pos;
						long[] e = escape();
						if (Long.bitCount(e[0]) + Long.bitCount(e[1]) != 1 || "dDwWsS".indexOf(re.charAt(before)) >= 0) {
							throw new Unsupported();
						}
						last = e[0] != 0 ? Long.numberOfTrailingZeros(e[0]) : 64 + Long.numberOfTrailingZeros(e[1]);
					} else {
						if (d >= 128 || d == '[') {
							throw new Unsupported();
						}
						pos++;
						last = d;
					}
					if (last < first) {
						throw new Unsupported();
					}
					range(set, first, last);
				} else {
					set(set, first);
				}
			}
			fold(set);
			return negated ? not(set) : set;
		}

		/** Letters in both cases when the case does not matter (in place) */
		private long[] fold(long[] set) {
			if (!matchCase) {
				for (int c = 'a'; c <= 'z'; c++) {
					if (has(set, c) || has(set, c - 32)) {
						set(set, c);
						set(set, c - 32);
					}
				}
			}
			return set;
		}

		private static long[] single(char c) {
			long[] set = new long[2];
			set(set, c);
			return set;
		}

		private static long[] word() {
			long[] set = new long[2];
			range(set, 'a', 'z');
			range(set, 'A', 'Z');
			range(set, '0', '9');
			set(set, '_');
			return set;
		}

		private static long[] space() {
			long[] set = new long[2];
			set(set, ' ');
			range(set, 9, 13);
			return set;
		}
	}

	private static long[] range(int from, int to) {
		return range(new long[2], from, to);
	}

	private static long[] range(long[] set, int from, int to) {
		for (int c = from; c <= to; c++) {
			set(set, c);
		}
		return set;
	}

	/** Complement within ASCII */
	private static long[] not(long[] set) {
		set[0] = ~set[0];
		set[1] = ~set[1];
		return set;
	}

	private static void set(long[] set, int c) {
		if (c < 64) {
			set[0] |= 1L << c;
		} else if (c < 128) {
			set[1] |= 1L << (c - 64);
		}
	}

	private static void clear(long[] set, int c) {
		if (c < 64) {
			set[0] &= ~(1L << c);
		} else {
			set[1] &= ~(1L << (c - 64));
		}
	}

	private static boolean has(long[] set, int c) {
		return c < 64 ? (set[0] & (1L << c)) != 0 : c < 128 && (set[1] & (1L << (c - 64))) != 0;
	}

	// ------------------------------------------------------------------ the automaton of one thread

	/**
	 * Deterministic states built on demand: a state is the set of program states alive after the bytes read so far, plus the
	 * start (a match may begin at any byte). A line feed goes back to the start. Not thread safe: one per thread.
	 */
	static final class Dfa {
		private final Program program;
		private final int[] startSet;
		/** 256 entries per state; {@link #UNKNOWN} until built */
		int[] table;
		private int[][] sets;
		private final HashMap<Key, Integer> ids = new HashMap<Key, Integer>();
		private int count;
		final int start;
		/** Too many states (an expression with a huge automaton): the caller goes back to java.util.regex (states never renumber) */
		boolean gaveUp;

		Dfa(Program program) {
			this.program = program;
			this.startSet = program.closure(new int[] { program.start }, 1);
			table = new int[16 * 256];
			sets = new int[16][];
			start = state(startSet);
		}

		private int state(int[] set) {
			Key key = new Key(set);
			Integer id = ids.get(key);
			if (id != null) {
				return id;
			}
			if (count == sets.length) {
				int size = count * 2;
				sets = Arrays.copyOf(sets, size);
				table = Arrays.copyOf(table, size * 256);
			}
			int s = count++;
			sets[s] = set;
			ids.put(key, s);
			int base = s << 8;
			Arrays.fill(table, base, base + 128, UNKNOWN);
			Arrays.fill(table, base + 128, base + 256, NON_ASCII);
			table[base + '\n'] = 0; // a line feed goes back to the start, always state 0
			return s;
		}

		/** Builds (once) the transition of state {@code s} on ASCII byte {@code b}; returns the table code ({@link #gaveUp}: check it) */
		int step(int s, int b) {
			if (count >= MAX_STATES) {
				gaveUp = true;
				return UNKNOWN;
			}
			int[] from = sets[s];
			int[] next = new int[from.length + startSet.length];
			int n = 0;
			for (int st : from) {
				if (program.type[st] == Program.CHAR && (b < 64 ? (program.lo[st] & (1L << b)) != 0 : (program.hi[st] & (1L << (b - 64))) != 0)) {
					next[n++] = program.out1[st];
				}
			}
			for (int st : startSet) {
				next[n++] = st;
			}
			int[] set = program.closure(next, n);
			int target = state(set);
			int code = program.accepts(set) ? ACCEPT_BASE - target : target;
			table[(s << 8) | b] = code;
			return code;
		}

		/** The state a code leads to (also for an accepting code) */
		static int target(int code) {
			return code >= 0 ? code : ACCEPT_BASE - code;
		}

		static boolean accepting(int code) {
			return code <= ACCEPT_BASE;
		}

		/**
		 * Whether {@code d[from, to)} (one line, no line feed) contains a match: 1 yes, 0 no, -1 not decided here (non-ASCII byte or
		 * too many states: use java.util.regex)
		 */
		int matchLine(byte[] d, int from, int to) {
			int s = start;
			for (int i = from; i < to; i++) {
				int b = d[i] & 0xFF;
				int code = table[(s << 8) | b];
				if (code == UNKNOWN) {
					code = step(s, b);
					if (gaveUp) {
						return -1;
					}
				}
				if (code >= 0) {
					s = code;
				} else if (code == NON_ASCII) {
					return -1;
				} else {
					return 1;
				}
			}
			return 0;
		}
	}

	private static final class Key {
		private final int[] set;
		private final int hash;

		Key(int[] set) {
			this.set = set;
			this.hash = Arrays.hashCode(set);
		}

		@Override
		public int hashCode() {
			return hash;
		}

		@Override
		public boolean equals(Object o) {
			return o instanceof Key && Arrays.equals(set, ((Key) o).set);
		}
	}
}
