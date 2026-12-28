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
package screept.gui.hints;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;

import com.formdev.flatlaf.util.UIScale;

import gui.commons.frameutils.frame.arch.ToolStyle;
import gui.commons.imagestudio.DialogFit;
import various.common.light.i18n.I18n;

/** Help, "Teach me something new": the features from the most useful one, with arrows to go back and forth, to try at once */
@SuppressWarnings("serial")
final class TeachDialog extends JDialog {

	private static final int TEXT_WIDTH = 380;

	private final HintEngine engine;
	private final HintCenter center;
	private final JPanel card = new JPanel(new BorderLayout()) {
		@Override
		protected void paintComponent(Graphics g) {
			HintView.paintSurface(this, g, 0, 0.55f);
		}
	};
	private final JButton open;
	private final JLabel position = ToolStyle.mutedLabel("");
	private final Dots dots = new Dots();
	private int index;

	TeachDialog(Window owner, HintEngine engine, HintCenter center) {
		super(owner, I18n.t("hints.menu"), ModalityType.MODELESS);
		this.engine = engine;
		this.center = center;
		open = HintView.pill(I18n.t("hints.try"), () -> {
			dispose();
			center.tryIt(Hint.ALL.get(index));
		});
		setDefaultCloseOperation(DISPOSE_ON_CLOSE);
		setContentPane(content());
		ToolStyle.bindKey(this, KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "close", this::dispose);
		ToolStyle.bindKey(this, KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, 0), "previous", () -> go(index - 1));
		ToolStyle.bindKey(this, KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0), "next", () -> go(index + 1));
		int tallest = 0; // same size for all: the buttons stay under the mouse
		for (int i = 0; i < Hint.ALL.size(); i++) {
			show(i);
			tallest = Math.max(tallest, card.getPreferredSize().height);
		}
		card.setPreferredSize(new Dimension(card.getPreferredSize().width, tallest));
		go(engine.firstUnknown());
		DialogFit.apply(this, owner);
	}

	private JPanel content() {
		JPanel content = new JPanel(new BorderLayout(0, UIScale.scale(12)));
		content.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(16), UIScale.scale(18), UIScale.scale(14), UIScale.scale(18)));
		content.add(ToolStyle.mutedLabel(I18n.fmt("hints.progress", engine.discovered(), engine.total())), BorderLayout.NORTH);
		card.setOpaque(false);
		card.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(20), UIScale.scale(20), UIScale.scale(18), UIScale.scale(20)));
		content.add(card, BorderLayout.CENTER);

		JPanel moves = new JPanel(new FlowLayout(FlowLayout.LEFT, UIScale.scale(6), 0));
		moves.add(HintView.arrow(false, I18n.t("hints.previous"), () -> go(index - 1)));
		moves.add(position);
		moves.add(HintView.arrow(true, I18n.t("hints.next"), () -> go(index + 1)));
		JPanel tryIt = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
		tryIt.add(open);
		JPanel row = new JPanel(new BorderLayout(UIScale.scale(12), 0));
		row.add(moves, BorderLayout.WEST);
		row.add(tryIt, BorderLayout.EAST);

		JCheckBox enabled = new JCheckBox(I18n.t("hints.option"), center.isEnabled());
		enabled.addActionListener(e -> center.setEnabled(enabled.isSelected()));
		JPanel south = new JPanel(new BorderLayout(0, UIScale.scale(10)));
		south.add(dots, BorderLayout.NORTH);
		south.add(row, BorderLayout.CENTER);
		south.add(enabled, BorderLayout.SOUTH);
		content.add(south, BorderLayout.SOUTH);
		return content;
	}

	/** After the last one it starts again */
	private void go(int to) {
		show(Math.floorMod(to, Hint.ALL.size()));
		center.read(Hint.ALL.get(index));
	}

	private void show(int at) {
		index = at;
		Hint hint = Hint.ALL.get(at);
		card.removeAll();
		card.add(new HintView(hint, TEXT_WIDTH, 1.5f), BorderLayout.NORTH);
		position.setText(I18n.fmt("hints.position", at + 1, Hint.ALL.size()));
		open.setEnabled(center.canTry(hint));
		open.setVisible(center.canTry(hint));
		card.revalidate();
		card.repaint();
		dots.repaint();
	}

	/** One for each feature: long the current one, full the ones already used. A click goes there */
	private final class Dots extends JComponent {
		Dots() {
			setPreferredSize(new Dimension(0, UIScale.scale(12)));
			ToolStyle.hand(this);
			addMouseListener(new MouseAdapter() {
				@Override
				public void mousePressed(MouseEvent e) {
					go(Math.max(0, Math.min(Hint.ALL.size() - 1, e.getX() * Hint.ALL.size() / Math.max(1, getWidth()))));
				}
			});
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = HintView.smooth(g0);
			float step = getWidth() / (float) Hint.ALL.size();
			int height = UIScale.scale(5);
			int gap = UIScale.scale(4);
			for (int i = 0; i < Hint.ALL.size(); i++) {
				Color accent = ToolStyle.blend(HintView.start(), HintView.end(), i / (float) Hint.ALL.size());
				boolean known = engine.uses(Hint.ALL.get(i).id) > 0;
				g.setColor(i == index ? accent : known ? ToolStyle.withAlpha(accent, 130) : ToolStyle.withAlpha(getForeground() == null ? Color.GRAY : getForeground(), 45));
				int tall = i == index ? height + UIScale.scale(3) : height;
				g.fillRoundRect(Math.round(i * step), (getHeight() - tall) / 2, Math.round(step) - gap, tall, tall, tall);
			}
			g.dispose();
		}
	}
}
