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
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What the user typed in the search field. As plain text it is a small search language made for logs: words separated by spaces
 * must all be in the line (in any order), "double quotes" keep a phrase together, and a minus in front of a word or phrase
 * excludes the lines that contain it ({@code error timeout -healthcheck "connection reset"}). As a regular expression the whole
 * text is the expression. Match case and whole word apply in both modes.
 *
 * @throws java.util.regex.PatternSyntaxException when the text is a regular expression that is not valid
 */
final class LogQuery {

	private final List<Pattern> required = new ArrayList<Pattern>();
	private final List<Pattern> excluded = new ArrayList<Pattern>();

	/** Plain-text terms as bytes, when every one is ASCII: such a query is matched on the raw bytes, without decoding the line */
	private ByteTerm[] requiredBytes;
	private ByteTerm[] excludedBytes;
	/** Fixed pieces that every line matching a regular expression must contain: cheap byte test run before the regex */
	private ByteTerm[] prefilter = new ByteTerm[0];
	/** For an expression made of alternatives ("ERROR|WARN"): one fixed piece per alternative, a matching line has at least one */
	private ByteTerm[] alternatives = new ByteTerm[0];

	/** Union of the required parts, to tint the matching text of a line (null when there is nothing to tint) */
	final Pattern highlight;

	/** What kind of search this is, for the speed statistics (see {@link SearchStats#KIND_TEXT}) */
	final int kind;

	final boolean matchCase;
	/** The regular expression as an automaton program (see {@link LineDfa}); null when java.util.regex must do it */
	final LineDfa.Program program;

	LogQuery(String text, boolean regex, boolean matchCase, boolean wholeWord) {
		int flags = matchCase ? 0 : Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
		List<ByteTerm> reqB = new ArrayList<ByteTerm>();
		List<ByteTerm> exB = new ArrayList<ByteTerm>();
		boolean ascii = !regex;
		this.matchCase = matchCase;
		LineDfa.Program compiled = null;
		if (regex) {
			if (!text.isEmpty()) {
				required.add(Pattern.compile(wrap(text, wholeWord), flags));
				prefilter = prefilterOf(text, matchCase);
				if (prefilter.length == 0) {
					alternatives = alternativesOf(text, matchCase);
				}
				compiled = LineDfa.compile(wrap(text, wholeWord), matchCase);
			}
		} else {
			List<String> wanted = new ArrayList<String>();
			List<String> unwanted = new ArrayList<String>();
			split(text, wanted, unwanted);
			List<String> terms = new ArrayList<String>(wanted);
			terms.addAll(unwanted);
			for (int i = 0; i < terms.size(); i++) {
				boolean exclude = i >= wanted.size();
				String literal = terms.get(i);
				Pattern pattern = Pattern.compile(wrap(Pattern.quote(literal), wholeWord), flags);
				(exclude ? excluded : required).add(pattern);
				ByteTerm bytes = ByteTerm.of(literal, matchCase, wholeWord);
				if (bytes == null) {
					ascii = false;
				} else {
					(exclude ? exB : reqB).add(bytes);
				}
			}
		}
		if (ascii) {
			requiredBytes = reqB.toArray(new ByteTerm[0]);
			excludedBytes = exB.toArray(new ByteTerm[0]);
		}
		// an expression that matches the empty text matches every line, also the empty ones: java.util.regex says so directly
		program = compiled != null && compiled.matchesEmpty() ? null : compiled;
		int base = regex ? SearchStats.KIND_REGEX : (required.size() > 1 || !excluded.isEmpty()) ? SearchStats.KIND_MULTI : SearchStats.KIND_TEXT;
		kind = base | (matchCase ? SearchStats.KIND_CASE : 0) | (wholeWord ? SearchStats.KIND_WORD : 0);
		if (required.isEmpty()) {
			highlight = null;
		} else {
			StringBuilder union = new StringBuilder();
			for (Pattern p : required) {
				union.append(union.length() > 0 ? "|" : "").append("(?:").append(p.pattern()).append(')');
			}
			highlight = Pattern.compile(union.toString(), flags);
		}
	}

	private static String wrap(String expression, boolean wholeWord) {
		return wholeWord ? "(?<!\\w)(?:" + expression + ")(?!\\w)" : expression;
	}

	/** Words and "phrases"; a minus in front of one, outside of the quotes, makes it unwanted (alone it is a word) */
	private static void split(String text, List<String> wanted, List<String> unwanted) {
		StringBuilder current = new StringBuilder();
		boolean quoted = false;
		boolean started = false;
		boolean minus = false;
		for (int i = 0; i <= text.length(); i++) {
			char c = i < text.length() ? text.charAt(i) : ' ';
			if (i == text.length() || Character.isWhitespace(c) && !quoted) {
				if (minus && current.length() == 0) {
					wanted.add("-");
				} else if (current.length() > 0) {
					(minus ? unwanted : wanted).add(current.toString());
				}
				current.setLength(0);
				started = false;
				minus = false;
				continue;
			}
			if (c == '"') {
				quoted = !quoted;
			} else if (c == '-' && !started) {
				minus = true;
			} else {
				current.append(c);
			}
			started = true;
		}
	}

	boolean isEmpty() {
		return required.isEmpty() && excluded.isEmpty();
	}

	/** True when the regular expression has fixed pieces that can be looked for on the raw bytes first */
	boolean hasPrefilter() {
		return prefilter.length > 0;
	}

	/** False means the line cannot match the regular expression (true means: run it) */
	boolean passesPrefilter(byte[] data, int from, int to) {
		for (ByteTerm term : prefilter) {
			if (!term.occursIn(data, from, to)) {
				return false;
			}
		}
		return true;
	}

	private static ByteTerm[] prefilterOf(String regex, boolean matchCase) {
		List<String> literals = requiredLiterals(regex);
		List<ByteTerm> terms = new ArrayList<ByteTerm>();
		for (String literal : literals) {
			ByteTerm term = ByteTerm.of(literal, matchCase, false);
			if (term != null && terms.size() < 3) {
				terms.add(term);
			}
		}
		return terms.toArray(new ByteTerm[0]);
	}

	/** One fixed piece for each top level alternative of the expression, or none when an alternative has no fixed piece */
	private static ByteTerm[] alternativesOf(String regex, boolean matchCase) {
		List<String> branches = new ArrayList<String>();
		int depth = 0;
		int from = 0;
		for (int i = 0; i < regex.length(); i++) {
			char c = regex.charAt(i);
			if (c == '\\') {
				i++;
			} else if (c == '[') {
				i = endOfClass(regex, i) - 1;
			} else if (c == '(') {
				depth++;
			} else if (c == ')') {
				depth--;
			} else if (c == '|' && depth == 0) {
				branches.add(regex.substring(from, i));
				from = i + 1;
			}
		}
		branches.add(regex.substring(from));
		if (branches.size() < 2 || branches.size() > 8) {
			return new ByteTerm[0];
		}
		ByteTerm[] terms = new ByteTerm[branches.size()];
		for (int i = 0; i < terms.length; i++) {
			List<String> literals = requiredLiterals(branches.get(i));
			terms[i] = literals.isEmpty() ? null : ByteTerm.of(literals.get(0), matchCase, false);
			if (terms[i] == null) {
				return new ByteTerm[0];
			}
		}
		return terms;
	}

	/**
	 * ASCII pieces (3+ characters, longest first) that any text matched by the regular expression must contain. Conservative: an
	 * alternation, a lookaround, a back reference, an optional group or a quoted block gives no pieces at all.
	 */
	static List<String> requiredLiterals(String re) {
		List<String> runs = new ArrayList<String>();
		StringBuilder run = new StringBuilder();
		int i = 0;
		int n = re.length();
		while (i < n) {
			char c = re.charAt(i);
			if (c == '|') {
				return new ArrayList<String>();
			}
			if (c == '\\') {
				if (i + 1 >= n) {
					return new ArrayList<String>();
				}
				char d = re.charAt(i + 1);
				if (Character.isDigit(d) || "QEkpPxuc".indexOf(d) >= 0) {
					return new ArrayList<String>();
				}
				if (Character.isLetter(d)) { // \d \w \s  ...: not a fixed character
					flush(runs, run);
					i = skipQuantifier(re, i + 2);
				} else {
					i = literal(re, i + 1, d, runs, run);
				}
			} else if (c == '[') {
				flush(runs, run);
				i = skipQuantifier(re, endOfClass(re, i));
			} else if (c == '(') {
				if (i + 1 < n && re.charAt(i + 1) == '?') {
					if (i + 2 < n && re.charAt(i + 2) == ':') {
						i += 3;
					} else {
						return new ArrayList<String>();
					}
				} else {
					i++;
				}
			} else if (c == ')') {
				i++;
				if (i < n && (re.charAt(i) == '?' || re.charAt(i) == '*' || re.charAt(i) == '{')) {
					return new ArrayList<String>();
				}
				flush(runs, run);
				i = skipQuantifier(re, i);
			} else if (c == '.' || c == '^' || c == '$') {
				flush(runs, run);
				i = skipQuantifier(re, i + 1);
			} else if (c == '*' || c == '?' || c == '{' || c == '+') {
				flush(runs, run);
				i = skipQuantifier(re, i);
			} else if (c >= 128) {
				flush(runs, run);
				i = skipQuantifier(re, i + 1);
			} else {
				i = literal(re, i, c, runs, run);
			}
		}
		flush(runs, run);
		java.util.Collections.sort(runs, new java.util.Comparator<String>() {
			@Override
			public int compare(String a, String b) {
				return b.length() - a.length();
			}
		});
		return runs;
	}

	/** A fixed character at index: kept when always present, ends the run when a quantifier makes it optional; returns the next index */
	private static int literal(String re, int index, char c, List<String> runs, StringBuilder run) {
		int next = index + 1;
		char q = next < re.length() ? re.charAt(next) : ' ';
		if (q == '*' || q == '?' || q == '{') {
			flush(runs, run);
			return skipQuantifier(re, next);
		}
		run.append(c);
		if (q == '+') {
			flush(runs, run);
			return skipQuantifier(re, next);
		}
		return next;
	}

	private static void flush(List<String> runs, StringBuilder run) {
		if (run.length() >= 3 && !runs.contains(run.toString())) {
			runs.add(run.toString());
		}
		run.setLength(0);
	}

	/** Index after the class that starts at from: a bracket right after the opening one is a character ("[]a]"), and classes can be nested */
	private static int endOfClass(String re, int from) {
		int n = re.length();
		int i = from + 1;
		if (i < n && re.charAt(i) == '^') {
			i++;
		}
		if (i < n && re.charAt(i) == ']') {
			i++;
		}
		while (i < n && re.charAt(i) != ']') {
			char c = re.charAt(i);
			i = c == '\\' ? i + 2 : c == '[' ? endOfClass(re, i) : i + 1;
		}
		return Math.min(n, i + 1);
	}

	/** Skips a quantifier (and its lazy or possessive mark) that starts at index, if there is one */
	private static int skipQuantifier(String re, int index) {
		int i = index;
		int n = re.length();
		if (i < n && (re.charAt(i) == '*' || re.charAt(i) == '+' || re.charAt(i) == '?')) {
			i++;
		} else if (i < n && re.charAt(i) == '{') {
			int close = re.indexOf('}', i);
			i = close < 0 ? n : close + 1;
		} else {
			return i;
		}
		if (i < n && (re.charAt(i) == '?' || re.charAt(i) == '+')) {
			i++;
		}
		return i;
	}

	/**
	 * A literal that every matching line contains, as bytes (lower case when the case does not matter), to find the candidate
	 * lines on a whole piece of the file at once: the longest required word, or the longest fixed piece of the regular expression.
	 * Null when there is none (only excluded words, or an expression without fixed pieces).
	 */
	byte[] anchor() {
		ByteTerm best = null;
		if (requiredBytes != null) {
			for (ByteTerm term : requiredBytes) {
				if (best == null || term.pattern.length > best.pattern.length) {
					best = term;
				}
			}
		} else if (prefilter.length > 0) {
			best = prefilter[0];
		}
		return best == null ? null : best.pattern;
	}

	/** Literals of which every matching line contains at least one: the {@link #anchor()}, or one per alternative; null when none */
	byte[][] anchors() {
		byte[] one = anchor();
		if (one != null) {
			return new byte[][] { one };
		}
		if (alternatives.length == 0) {
			return null;
		}
		byte[][] all = new byte[alternatives.length][];
		for (int i = 0; i < all.length; i++) {
			all[i] = alternatives[i].pattern;
		}
		return all;
	}

	/** True when finding the {@link #anchor()} in a line is already the whole verdict (one word, nothing excluded, not whole word) */
	boolean anchorDecides() {
		return requiredBytes != null && requiredBytes.length == 1 && excludedBytes.length == 0 && !requiredBytes[0].wholeWord;
	}

	/** True when {@link #testBytes} can be used (plain text made of ASCII characters) */
	boolean bytesCapable() {
		return requiredBytes != null;
	}

	/** Same verdict as {@link #test}, on the raw bytes of the line (UTF-8 or ASCII); only when {@link #bytesCapable()} */
	boolean testBytes(byte[] data, int from, int to) {
		for (ByteTerm term : requiredBytes) {
			if (!term.occursIn(data, from, to)) {
				return false;
			}
		}
		for (ByteTerm term : excludedBytes) {
			if (term.occursIn(data, from, to)) {
				return false;
			}
		}
		return true;
	}

	/** Matchers that are reused from one line to the next (one instance per thread) */
	Tester tester() {
		return new Tester();
	}

	final class Tester {
		private final Matcher[] requiredMatchers = matchers(required);
		private final Matcher[] excludedMatchers = matchers(excluded);

		private Matcher[] matchers(List<Pattern> patterns) {
			Matcher[] result = new Matcher[patterns.size()];
			for (int i = 0; i < result.length; i++) {
				result[i] = patterns.get(i).matcher("");
			}
			return result;
		}

		boolean test(CharSequence line) {
			for (Matcher m : requiredMatchers) {
				if (!m.reset(line).find()) {
					return false;
				}
			}
			for (Matcher m : excludedMatchers) {
				if (m.reset(line).find()) {
					return false;
				}
			}
			return true;
		}
	}

	/** A literal searched in bytes with the Horspool algorithm; letters fold to lower case when the match is not case sensitive */
	private static final class ByteTerm {
		private final byte[] pattern;
		private final int[] skip = new int[256];
		/** Shift for the raw (not yet folded) byte under the last position of the pattern: one table read per step instead of two */
		private final int[] skipRaw = new int[256];
		private final byte[] fold = new byte[256];
		private final boolean wholeWord;

		private ByteTerm(byte[] pattern, byte[] fold, boolean wholeWord) {
			this.pattern = pattern;
			this.wholeWord = wholeWord;
			System.arraycopy(fold, 0, this.fold, 0, 256);
			int m = pattern.length;
			java.util.Arrays.fill(skip, m);
			for (int k = 0; k < m - 1; k++) {
				skip[pattern[k] & 0xFF] = m - 1 - k;
			}
			for (int b = 0; b < 256; b++) {
				skipRaw[b] = skip[this.fold[b] & 0xFF];
			}
		}

		/** Null when the literal is empty or has a non-ASCII character */
		static ByteTerm of(String literal, boolean matchCase, boolean wholeWord) {
			if (literal.isEmpty()) {
				return null;
			}
			byte[] fold = new byte[256];
			for (int i = 0; i < 256; i++) {
				fold[i] = (byte) (!matchCase && i >= 'A' && i <= 'Z' ? i + 32 : i);
			}
			byte[] bytes = new byte[literal.length()];
			for (int i = 0; i < bytes.length; i++) {
				char c = literal.charAt(i);
				if (c >= 128) {
					return null;
				}
				bytes[i] = fold[c];
			}
			return new ByteTerm(bytes, fold, wholeWord);
		}

		private static boolean isWord(byte b) {
			return (b >= 'a' && b <= 'z') || (b >= 'A' && b <= 'Z') || (b >= '0' && b <= '9') || b == '_';
		}

		boolean occursIn(byte[] data, int from, int to) {
			final byte[] p = pattern;
			final int m = p.length;
			final byte[] f = fold;
			final int[] shift = skipRaw;
			final byte last = p[m - 1];
			int i = from + m - 1;
			while (i < to) {
				while (i < to && f[data[i] & 0xFF] != last) { // not the last character of the pattern: jump
					i += shift[data[i] & 0xFF];
				}
				if (i >= to) {
					return false;
				}
				int k = m - 1;
				int j = i;
				while (k >= 0 && f[data[j] & 0xFF] == p[k]) {
					j--;
					k--;
				}
				if (k < 0) {
					int start = j + 1;
					int end = start + m;
					if (!wholeWord || ((start == from || !isWord(data[start - 1])) && (end == to || !isWord(data[end])))) {
						return true;
					}
					i++;
				} else {
					i += shift[data[i] & 0xFF];
				}
			}
			return false;
		}
	}

	boolean test(CharSequence line) {
		Matcher matcher = null;
		for (Pattern p : required) {
			matcher = matcher == null ? p.matcher(line) : matcher.reset(line).usePattern(p);
			if (!matcher.find()) {
				return false;
			}
		}
		for (Pattern p : excluded) {
			matcher = matcher == null ? p.matcher(line) : matcher.reset(line).usePattern(p);
			if (matcher.find()) {
				return false;
			}
		}
		return true;
	}
}
