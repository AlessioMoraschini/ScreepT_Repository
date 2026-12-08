/**
 *
 * =========================================================================================
 *  Copyright (C) 2019-2020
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
package gui.texteditor.commons.dialogs;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Window;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import javax.swing.BorderFactory;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;
import javax.swing.text.BadLocationException;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rtextarea.SearchContext;

import gui.commons.imagestudio.DialogFit;
import various.common.light.i18n.I18n;

/** "Find all": lists every match of the search in a separate window, double click (or Enter) selects it in the text */
public final class FindAllResults {

	private static final int MAX_MATCHES = 5000;
	private static final int MAX_LABEL = 160;

	private FindAllResults() {
	}

	/** One match: where it is and the line it is on */
	static final class Hit {
		final int start;
		final int end;
		final String label;

		Hit(int start, int end, String label) {
			this.start = start;
			this.end = end;
			this.label = label;
		}

		@Override
		public String toString() {
			return label;
		}
	}

	/** Pattern equivalent to the search options, or null when the text is empty or not a valid regular expression */
	static Pattern toPattern(SearchContext context) {
		String text = context.getSearchFor();
		if (text == null || text.isEmpty()) {
			return null;
		}
		String body = context.isRegularExpression() ? text : Pattern.quote(text);
		if (context.getWholeWord()) {
			body = "\\b(?:" + body + ")\\b";
		}
		try {
			return Pattern.compile(body, context.getMatchCase() ? 0 : Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
		} catch (PatternSyntaxException e) {
			return null;
		}
	}

	static List<Hit> collect(RSyntaxTextArea area, Pattern pattern) {
		List<Hit> hits = new ArrayList<Hit>();
		String text = area.getText();
		Matcher m = pattern.matcher(text);
		while (m.find() && hits.size() < MAX_MATCHES) {
			if (m.end() == m.start()) {
				continue; // empty match (e.g. regex "x*"): nothing to show
			}
			try {
				int line = area.getLineOfOffset(m.start());
				int lineStart = area.getLineStartOffset(line);
				int lineEnd = Math.min(area.getLineEndOffset(line), text.length());
				String content = text.substring(lineStart, lineEnd).trim().replace('\t', ' ');
				if (content.length() > MAX_LABEL) {
					content = content.substring(0, MAX_LABEL) + "...";
				}
				hits.add(new Hit(m.start(), m.end(), (line + 1) + "  " + content));
			} catch (BadLocationException e) {
				// offset outside the text: cannot happen on the text just read
			}
		}
		return hits;
	}

	public static void show(Window owner, final RSyntaxTextArea area, SearchContext context) {
		final JDialog dialog = new JDialog(owner, "", JDialog.ModalityType.MODELESS);
		dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

		Pattern pattern = toPattern(context);
		List<Hit> hits = pattern == null ? new ArrayList<Hit>() : collect(area, pattern);
		String title = pattern == null ? I18n.t("find.all_invalid") : I18n.fmt("find.all_title", hits.size(), context.getSearchFor());
		dialog.setTitle(title);

		final JList<Hit> list = new JList<Hit>(hits.toArray(new Hit[0]));
		list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		list.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
		list.setVisibleRowCount(14);
		if (!hits.isEmpty()) {
			list.setSelectedIndex(0);
		}

		final Runnable jump = () -> {
			Hit hit = list.getSelectedValue();
			if (hit == null) {
				return;
			}
			if (hit.end <= area.getDocument().getLength()) {
				area.select(hit.start, hit.end);
				area.requestFocusInWindow();
			}
		};
		list.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				if (e.getClickCount() == 2) {
					jump.run();
				}
			}
		});
		list.addKeyListener(new KeyAdapter() {
			@Override
			public void keyPressed(KeyEvent e) {
				if (e.getKeyCode() == KeyEvent.VK_ENTER) {
					jump.run();
				} else if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
					dialog.dispose();
				}
			}
		});

		JPanel content = new JPanel(new BorderLayout(0, 6));
		content.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
		if (hits.isEmpty()) {
			content.add(new JLabel(I18n.t(pattern == null ? "find.all_invalid" : "find.all_none")), BorderLayout.CENTER);
		} else {
			JScrollPane scroll = new JScrollPane(list);
			scroll.setPreferredSize(new Dimension(620, 300));
			content.add(scroll, BorderLayout.CENTER);
			if (hits.size() >= MAX_MATCHES) {
				content.add(new JLabel(I18n.fmt("find.all_limit", MAX_MATCHES)), BorderLayout.SOUTH);
			}
		}
		dialog.setContentPane(content);
		DialogFit.apply(dialog, owner);
		dialog.setVisible(true);
		list.requestFocusInWindow();
	}
}
