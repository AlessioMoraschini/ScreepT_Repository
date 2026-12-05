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
		List<String> tokens = tokenize(source);
		for (int i = 0; i < tokens.size(); i++) {
			f.add(tokens.get(i), i + 1 < tokens.size() ? tokens.get(i + 1).toLowerCase(Locale.ROOT) : "");
		}
		f.flush();
		return f.out;
	}

	private void add(String tok, String next) {
		String low = tok.toLowerCase(Locale.ROOT);
		String current = line.toString().trim().toLowerCase(Locale.ROOT);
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
		} else if ((low.equals("and") || low.equals("or")) && !between && innermostIsQuery()) {
			flush();
			level = clauseLevel() + 1;
		}

		// ---- the token
		if (line.length() > 0 && needsSpace(tok)) {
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
			if (current.matches("(create\\b.*\\b)?(procedure|function|package|trigger)\\b.*(is|as)") && parens.isEmpty()) {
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
		if (tok.equals("(") && SPACED_BEFORE_PAREN.matcher(line).find()) {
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

	static List<String> tokenize(String s) {
		List<String> tokens = new ArrayList<String>();
		int i = 0;
		while (i < s.length()) {
			char c = s.charAt(i);
			int end;
			if (Character.isWhitespace(c)) {
				i++;
				continue;
			} else if (s.startsWith("--", i)) {
				end = s.indexOf('\n', i);
				end = end < 0 ? s.length() : end;
			} else if (s.startsWith("/*", i)) {
				end = s.indexOf("*/", i + 2);
				end = end < 0 ? s.length() : end + 2;
			} else if (c == '\'' || c == '"' || c == '`') {
				end = i + 1;
				while (end < s.length() && !(s.charAt(end) == c && !(end + 1 < s.length() && s.charAt(end + 1) == c))) {
					end += s.charAt(end) == c ? 2 : 1; // a doubled quote stays in the string
				}
				end = Math.min(s.length(), end + 1);
			} else if (Character.isLetterOrDigit(c) || c == '_' || c == '$' || c == '#' || c == '@'
					|| c == ':' && i + 1 < s.length() && Character.isLetter(s.charAt(i + 1))) {
				end = i + 1;
				while (end < s.length() && (Character.isLetterOrDigit(s.charAt(end)) || "_$#".indexOf(s.charAt(end)) >= 0)) {
					end++;
				}
			} else {
				String two = i + 1 < s.length() ? s.substring(i, i + 2) : "";
				end = Arrays.asList("<=", ">=", "<>", "!=", "||", ":=", "=>").contains(two) ? i + 2 : i + 1;
			}
			tokens.add(s.substring(i, end).trim());
			i = end;
		}
		return tokens;
	}
}
