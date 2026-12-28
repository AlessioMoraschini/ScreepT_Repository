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
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Point;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;

import com.formdev.flatlaf.util.UIScale;

import gui.commons.frameutils.frame.arch.ToolStyle;
import various.common.light.i18n.I18n;

/** The hint in the corner of the window, with the arrows to go through the others. No control takes the focus from the text */
@SuppressWarnings("serial")
final class HintCard extends JPanel {

	private static final int TEXT_WIDTH = 250;
	private static final int SHADOW = 6;

	private final List<Hint> hints;
	private final Predicate<Hint> canTry;
	/** Told of every hint that comes on screen after the first */
	private final Consumer<Hint> onMove;
	private final JPanel content = new JPanel(new BorderLayout());
	private final JLabel position = ToolStyle.mutedLabel("");
	private final JButton open;
	private int index;

	HintCard(List<Hint> hints, Predicate<Hint> canTry, Consumer<Hint> tryIt, Consumer<Hint> onMove, Runnable close, Runnable noMore) {
		super(new BorderLayout(0, UIScale.scale(12)));
		this.hints = hints;
		this.canTry = canTry;
		this.onMove = onMove;
		setOpaque(false);
		int inset = UIScale.scale(SHADOW);
		setBorder(BorderFactory.createEmptyBorder(inset + UIScale.scale(12), inset + UIScale.scale(16), inset + UIScale.scale(12), inset + UIScale.scale(14)));

		JPanel head = clear(new BorderLayout(8, 0));
		JLabel caption = new JLabel(I18n.t("hints.did_you_know"));
		caption.setFont(ToolStyle.font(-1, Font.BOLD));
		caption.setForeground(ToolStyle.muted());
		JButton cross = flat("\u00d7", close);
		cross.setFont(ToolStyle.font(4, Font.PLAIN));
		cross.setToolTipText(I18n.t("hints.close"));
		head.add(caption, BorderLayout.CENTER);
		head.add(cross, BorderLayout.EAST);
		add(head, BorderLayout.NORTH);
		content.setOpaque(false);
		add(content, BorderLayout.CENTER);

		JPanel actions = clear(new BorderLayout(UIScale.scale(10), 0));
		JPanel moves = clear(new FlowLayout(FlowLayout.LEFT, UIScale.scale(4), 0));
		position.setFont(ToolStyle.font(-1, Font.PLAIN));
		moves.add(unfocusable(HintView.arrow(false, I18n.t("hints.previous"), () -> move(-1))));
		moves.add(position);
		moves.add(unfocusable(HintView.arrow(true, I18n.t("hints.next"), () -> move(1))));
		actions.add(moves, BorderLayout.WEST);
		JPanel right = clear(new FlowLayout(FlowLayout.RIGHT, UIScale.scale(4), 0));
		JButton stop = flat(I18n.t("hints.no_more"), noMore);
		stop.setToolTipText(I18n.t("hints.no_more_tip"));
		right.add(stop);
		open = unfocusable(HintView.pill(I18n.t("hints.try"), () -> tryIt.accept(current())));
		right.add(open);
		actions.add(right, BorderLayout.EAST);
		add(actions, BorderLayout.SOUTH);
		update();
	}

	Hint current() {
		return hints.get(index);
	}

	/** After the last one it starts again. The arrows stay under the mouse: the card is anchored to the bottom */
	void move(int step) {
		index = Math.floorMod(index + step, hints.size());
		update();
		onMove.accept(current());
	}

	private void update() {
		content.removeAll();
		content.add(new HintView(current(), TEXT_WIDTH, 0), BorderLayout.CENTER);
		position.setText(I18n.fmt("hints.position", index + 1, hints.size()));
		open.setVisible(canTry.test(current()));
		revalidate();
		repaint();
	}

	private static JPanel clear(java.awt.LayoutManager layout) {
		JPanel panel = new JPanel(layout);
		panel.setOpaque(false);
		return panel;
	}

	private static JButton unfocusable(JButton button) {
		button.setFocusable(false);
		return button;
	}

	static JButton flat(String text, Runnable action) {
		JButton button = new JButton(text);
		button.setContentAreaFilled(false);
		button.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));
		button.setForeground(ToolStyle.muted());
		button.setFont(ToolStyle.font(-1, Font.PLAIN));
		button.setFocusable(false);
		button.addActionListener(e -> action.run());
		return ToolStyle.hand(button);
	}

	@Override
	protected void paintComponent(Graphics g) {
		HintView.paintSurface(this, g, UIScale.scale(SHADOW), 0.9f);
	}

	/** True when the point of the layered pane is on the card */
	boolean isAt(Point point) {
		return point != null && getBounds().contains(point);
	}
}
