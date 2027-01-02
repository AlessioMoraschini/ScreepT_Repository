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
package gui.texteditor.commons.format;

import static gui.texteditor.commons.format.CodeFormatter.repeat;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** One clause per line; select list, AND/OR and sub-queries indented; PL/SQL blocks (IF, LOOP, BEGIN, EXCEPTION) indented */
final class SqlFormatter {
	private static final Set<String> CLAUSES = new HashSet<String>(Arrays.asList("select", "from", "where", "having", "union",
			"intersect", "minus", "except", "values", "set", "returning", "limit", "offset", "into"));
	private static final Set<String> STATEMENTS = new HashSet<String>(Arrays.asList("insert", "update", "delete", "merge", "with",
			"create", "alter", "drop", "truncate", "grant", "revoke", "commit", "rollback"));
	private static final Set<String> JOINS = new HashSet<String>(Arrays.asList("join", "inner", "left", "right", "full", "cross", "natural"));
	private static final Pattern SPACED_BEFORE_PAREN = Pattern.compile(
			"(?i)(^|\\W)(in|exists|values|as|and|or|not|on|using|over|then|else|when|all|any|some|from|join|select|where|into|table)$");

	private final String indent;
	private final List<String> out = new ArrayList<String>();
	private final StringBuilder line = new StringBuilder();
	/** For each open parenthesis: level of the clauses of its sub-query, -1 for a plain one */
	private final Deque<Integer> parens = new ArrayDeque<Integer>();
	private int block;          // PL/SQL nesting
	private int level;          // indentation of the line being written
	private int caseDepth;      // CASE ... END expressions inside a query
	private boolean selectList;
	private boolean between;
	private boolean declareOpen;
	private boolean handlerOpen;

	private SqlFormatter(String indent) {
		this.indent = indent;
	}

	static List<String> format(String source, String indent) {
		SqlFormatter f = new SqlFormatter(indent);
		List<Token> tokens = tokenize(source);
		if (tokens == null) {
			return null;
		}
		for (int i = 0; i < tokens.size(); i++) {
			Token token = tokens.get(i);
			if (token.command) {
				f.flush();
				f.out.add(token.text);
			} else {
				f.add(token, i + 1 < tokens.size() ? tokens.get(i + 1).text.toLowerCase(Locale.ROOT) : "");
			}
		}
		f.flush();
		return f.out;
	}

	/** A word, a string, a comment, an operator; or a whole line for the program that runs the script */
	private static final class Token {
		final String text;
		/** No space before it in the source */
		final boolean attached;
		final boolean command;

		Token(String text, boolean attached, boolean command) {
			this.text = text;
			this.attached = attached;
			this.command = command;
		}
	}

	/** The line being written. Of a long one (thousands of values) only the two ends: it is read at every word */
	private String current() {
		int length = line.length();
		return (length < 1000 ? line.toString() : line.substring(0, 500) + " ... " + end(400)).trim();
	}

	private String end(int length) {
		return line.substring(Math.max(0, line.length() - length));
	}

	private void add(Token token, String next) {
		String tok = token.text;
		String low = tok.toLowerCase(Locale.ROOT);
		String current = current().toLowerCase(Locale.ROOT);
		if (tok.startsWith("--") || tok.startsWith("/*")) {
			if (tok.startsWith("--") && !current.isEmpty()) {
				line.append(' ').append(tok);
				flush();
			} else {
				flush();
				out.add(repeat(indent, Math.max(0, level)) + tok);
			}
			return;
		}

		// ---- before the token: where it starts
		if (caseDepth == 0 && plsqlWord(low, current)) {
			// handled inside
		} else if (startsClause(low, next, current)) {
			flush();
			level = clauseLevel();
			if (low.equals("select")) {
				selectList = true;
			} else if (!low.equals("into")) {
				selectList = false;
			}
		} else if ((low.equals("and") || low.equals("or")) && !between && innermostIsQuery() && !current.equals("create")) {
			flush();
			level = clauseLevel() + 1;
		}

		// ---- the token
		if (line.length() > 0 && needsSpace(tok) && !(token.attached && staysAttached(tok))) {
			line.append(' ');
		}
		line.append(tok);

		// ---- after the token
		if (caseDepth == 0 && block > 0 && (low.equals("else") || low.equals("exception"))) {
			flush();
			level = block;
		} else if (low.equals("between")) {
			between = true;
		} else if (low.equals("and")) {
			between = false;
		} else if (low.equals("case")) {
			if (!current.matches(".*\\bend")) {
				caseDepth++;
			}
		} else if (low.equals("end") && caseDepth > 0) {
			caseDepth--;
		} else if (tok.equals("(")) {
			boolean subquery = next.equals("select") || next.equals("with");
			parens.push(subquery ? level + 1 : -1);
			if (subquery) {
				flush();
				level = parens.peek();
			}
		} else if (tok.equals(")")) {
			int closed = parens.isEmpty() ? -1 : parens.pop();
			if (closed >= 0) {
				line.setLength(line.length() - 1);
				flush();
				level = closed - 1;
				line.append(')');
			}
		} else if (tok.equals(",") && selectList && innermostIsQuery()) {
			flush();
			level = clauseLevel() + 1;
		} else if (tok.equals(";")) {
			flush();
			level = block;
			selectList = false;
		} else if (caseDepth == 0 && opensBlock(low, current)) {
			flush();
			block++;
			level = block;
		}
	}

	/** PL/SQL words that close or split a block; true when the token was placed here */
	private boolean plsqlWord(String low, String current) {
		switch (low) {
		case "begin":
			flush();
			if (declareOpen) {
				block--;
				declareOpen = false;
			}
			level = block;
			return true;
		case "exception":
			flush();
			level = block - 1;
			return true;
		case "else":
			flush();
			level = block - 1;
			return true;
		case "elsif":
			flush();
			block--;
			level = block;
			return true;
		case "when":
			if (block == 0 || !current.isEmpty()) {
				return false;
			}
			flush();
			if (handlerOpen) {
				block--;
				handlerOpen = false;
			}
			level = block;
			return true;
		case "end":
			if (!current.isEmpty() && !current.endsWith(";")) {
				return false;
			}
			flush();
			if (handlerOpen) {
				block--;
				handlerOpen = false;
			}
			block = Math.max(0, block - 1);
			level = block;
			return true;
		default:
			return false;
		}
	}

	private boolean opensBlock(String low, String current) {
		switch (low) {
		case "begin":
			return true;
		case "declare":
			declareOpen = true;
			return true;
		case "is": case "as":
			if ((current + " " + low).matches("(?s)(create\\b.*\\b)?(procedure|function|package|trigger)\\b.*(is|as)") && parens.isEmpty()) {
				declareOpen = true;
				return true;
			}
			return false;
		case "loop":
			return !current.startsWith("end");
		case "then":
			if (current.startsWith("when")) {
				handlerOpen = true;
				return true;
			}
			return current.startsWith("if") || current.startsWith("elsif");
		default:
			return false;
		}
	}

	private boolean startsClause(String low, String next, String current) {
		if (STATEMENTS.contains(low) && parens.isEmpty() && (current.isEmpty() || current.endsWith(";"))) {
			return true;
		}
		if (low.equals("into") && current.matches("(insert|merge)( all)?")) {
			return false; // INSERT INTO stays together
		}
		if (low.equals("set") && !innermostIsQuery()) {
			return false;
		}
		if (CLAUSES.contains(low) || (low.equals("order") || low.equals("group")) && next.equals("by")) {
			return !(low.equals("select") && current.endsWith("("));
		}
		if (JOINS.contains(low)) {
			return !current.matches(".*\\b(inner|left|right|full|cross|natural|outer)$");
		}
		return false;
	}

	private boolean innermostIsQuery() {
		return parens.isEmpty() || parens.peek() >= 0;
	}

	private int clauseLevel() {
		for (int p : parens) {
			if (p >= 0) {
				return p;
			}
		}
		return block;
	}

	private boolean needsSpace(String tok) {
		char last = line.charAt(line.length() - 1);
		if (tok.equals("(") && SPACED_BEFORE_PAREN.matcher(end(20)).find()) {
			return true; // "in (", "values (", "exists (": a keyword, not a function call
		}
		return !(tok.equals(",") || tok.equals(")") || tok.equals(";") || tok.equals(".") || last == '(' || last == '.'
				|| tok.equals("(") && (Character.isLetterOrDigit(last) || last == '_'));
	}

	private void flush() {
		String text = line.toString().trim();
		if (!text.isEmpty()) {
			out.add(repeat(indent, Math.max(0, level)) + text);
		}
		line.setLength(0);
	}

	/** Where a space that was not there could change the meaning: t.c%type, &variable, a::text, N'x', [name], table@link, label, -1 */
	private boolean staysAttached(String tok) {
		char last = line.charAt(line.length() - 1);
		char first = tok.charAt(0);
		String end = end(200);
		String operator = end.replaceAll("^.*?([^\\w\\s()'\",;.$#]*)$", "$1");
		return "%&@[]{}?!~\\".indexOf(first) >= 0 || "%&@[{:~\\$#".indexOf(last) >= 0 || tok.equals("::") || tok.equals(">>") || operator.equals("<<")
				|| first == '\'' && (Character.isLetter(last) || last == '_') || last == '\'' && Character.isLetter(first) && Character.isLetter(last)
				|| (last == '-' || last == '+') && end.matches("(?is).*(^|[(,=<>*/|+-]|\\b(select|return|then|else|when|and|or|between|in|by|values))\\s*[-+]$");
	}

	private static final Pattern NUMBER = Pattern.compile("\\d+(?:\\.\\d+)?[eE][+-]?\\d+[fFdD]?");
	private static final Pattern DECIMALS = Pattern.compile("\\.\\d+(?:[eE][+-]?\\d+)?[fFdD]?");
	/** 'it\'s' of MySQL: elsewhere the backslash is a character like the others, and nothing follows the end of a string so near */
	private static final Pattern ESCAPED_QUOTE = Pattern.compile("(?<!\\\\)\\\\'[\\p{L}\\d]");
	private static final Pattern DOLLAR_QUOTE = Pattern.compile("\\$\\w*\\$");
	/** Lines for SQL*Plus and similar programs: they end where the line ends */
	private static final Pattern COMMAND = Pattern.compile("(?i)\\s*(?:/|go|(?:rem|remark|prompt|spool|show|define|undefine|whenever|column|col|accept|connect|conn|"
			+ "host|pause|clear|ttitle|btitle|variable|var|execute|exec|delimiter|\\\\\\w+|@@?)(?:\\s.*|(?<=@)\\S.*)?|@@?\\S.*|exit|quit|set\\s+\\w+(?:\\s+[^=\\s]+)*)\\s*;?\\s*");
	private static final String OPERATORS = "<>=!|+-*/%^&~#?";

	/** Null when a string, a comment or a name between quotes is never closed: nobody can say what is text and what is not */
	private static List<Token> tokenize(String s) {
		List<Token> tokens = new ArrayList<Token>();
		int i = 0;
		boolean attached = false;
		boolean statementStart = true;
		boolean lineStart = true;
		boolean backslashes = ESCAPED_QUOTE.matcher(s).find();
		while (i < s.length()) {
			char c = s.charAt(i);
			if (Character.isWhitespace(c)) {
				lineStart |= c == '\n';
				attached = false;
				i++;
				continue;
			}
			if (lineStart) {
				int eol = s.indexOf('\n', i);
				String whole = s.substring(i, eol < 0 ? s.length() : eol);
				boolean alone = whole.trim().equals("/") || whole.trim().equalsIgnoreCase("go");
				if ((alone || statementStart) && COMMAND.matcher(whole).matches() && (whole.replaceAll("[^']", "").length() % 2 == 0
						|| whole.trim().matches("(?i)(prompt|rem|remark)\\b.*"))) {
					tokens.add(new Token(whole.trim(), false, true));
					i += whole.length();
					statementStart = true;
					continue;
				}
			}
			lineStart = false;
			int end;
			boolean comment = false;
			if (s.startsWith("--", i)) {
				end = s.indexOf('\n', i);
				end = end < 0 ? s.length() : end;
				comment = true;
			} else if (s.startsWith("/*", i)) {
				end = s.indexOf("*/", i + 2) + 2;
				if (end < 2) {
					return null;
				}
				comment = true;
			} else if (oracleQuote(s, i) > 0) {
				int open = oracleQuote(s, i);
				char opening = s.charAt(open);
				int pair = "[{(<".indexOf(opening);
				end = s.indexOf((pair >= 0 ? "]})>".charAt(pair) : opening) + "'", open + 1) + 2;
				if (end < 2) {
					return null;
				}
			} else if (c == '\'' || c == '"' || c == '`') {
				end = i + 1;
				while (end < s.length() && !(s.charAt(end) == c && !(end + 1 < s.length() && s.charAt(end + 1) == c))) {
					end += s.charAt(end) == c || backslashes && c != '`' && s.charAt(end) == '\\' ? 2 : 1; // a doubled quote stays in the string
				}
				if (end >= s.length()) {
					return null;
				}
				end++;
			} else if (c == '[' && i + 1 < s.length() && (Character.isLetter(s.charAt(i + 1)) || s.charAt(i + 1) == '_') && s.indexOf(']', i) > 0
					&& s.substring(i, s.indexOf(']', i)).indexOf('\n') < 0) {
				end = s.indexOf(']', i) + 1; // a name of SQL Server
			} else if (Character.isDigit(c) && startsAt(NUMBER, s, i) > 0) {
				end = startsAt(NUMBER, s, i);
			} else if (c == '.' && (i == 0 || " \t\n(,+-*/=<>|".indexOf(s.charAt(i - 1)) >= 0) && startsAt(DECIMALS, s, i) > 0) {
				end = startsAt(DECIMALS, s, i);
			} else if (c == '$' && startsAt(DOLLAR_QUOTE, s, i) > 0) {
				end = startsAt(DOLLAR_QUOTE, s, i);
			} else if (Character.isLetterOrDigit(c) || c == '_' || c == '$' || c == '#' || c == '@'
					|| c == ':' && !s.startsWith("::", i) && i + 1 < s.length() && Character.isLetter(s.charAt(i + 1))) {
				end = i + 1;
				while (end < s.length() && (Character.isLetterOrDigit(s.charAt(end)) || "_$#".indexOf(s.charAt(end)) >= 0
						|| c == '@' && s.charAt(end) == '@')) {
					end++;
				}
			} else if (s.startsWith("::", i) || s.startsWith(":=", i)) {
				end = i + 2;
			} else if (c == '&') {
				end = i + (s.startsWith("&&", i) ? 2 : 1);
			} else if (OPERATORS.indexOf(c) >= 0) {
				end = i + 1;
				while (end < s.length() && OPERATORS.indexOf(s.charAt(end)) >= 0 && "&".indexOf(s.charAt(end)) < 0 && !s.startsWith("--", end)
						&& !s.startsWith("/*", end) && !(end > i && "+-".indexOf(s.charAt(end)) >= 0 && s.charAt(end - 1) != '-' && s.charAt(end - 1) != '|'
								&& !s.startsWith("->", end))) {
					end++;
				}
			} else {
				end = i + 1;
			}
			tokens.add(new Token(s.substring(i, end), attached, false));
			statementStart = comment ? statementStart : c == ';';
			attached = true;
			i = end;
		}
		return tokens;
	}

	/** Position of the opening mark of q'[...]' or nq'[...]', 0 when there is none */
	private static int oracleQuote(String s, int i) {
		if (i > 0 && (Character.isLetterOrDigit(s.charAt(i - 1)) || s.charAt(i - 1) == '_')) {
			return 0;
		}
		int q = s.regionMatches(true, i, "nq'", 0, 3) ? i + 3 : s.regionMatches(true, i, "q'", 0, 2) ? i + 2 : 0;
		return q > 0 && q < s.length() && !Character.isWhitespace(s.charAt(q)) ? q : 0;
	}

	private static int startsAt(Pattern pattern, String s, int i) {
		java.util.regex.Matcher m = pattern.matcher(s).region(i, s.length());
		return m.lookingAt() ? m.end() : 0;
	}
}
