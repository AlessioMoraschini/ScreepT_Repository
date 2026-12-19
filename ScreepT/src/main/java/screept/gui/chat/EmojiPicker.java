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
package screept.gui.chat;

import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Font;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;

/**
 * A grid of emoji to click. Typing them with the system panel does not always reach a Java text field, so the chat has its own
 * way in. The code points are listed in hex, so the source does not depend on its encoding.
 */
final class EmojiPicker extends JPopupMenu {

	private static final long serialVersionUID = 1L;
	private static final int COLUMNS = 8;

	private static final String CODES = "1F600 1F603 1F604 1F601 1F606 1F605 1F602 1F923 1F642 1F643 1F609 1F60A 1F607 1F970 1F60D 1F929 "
			+ "1F618 1F617 1F61A 1F619 1F60B 1F61B 1F61C 1F92A 1F61D 1F917 1F92D 1F914 1F928 1F610 1F611 1F636 1F644 1F60F 1F612 1F62C "
			+ "1F60C 1F614 1F62A 1F634 1F637 1F912 1F915 1F922 1F92E 1F975 1F976 1F635 1F92F 1F973 1F60E 1F913 1F615 1F61F 1F641 1F62E "
			+ "1F632 1F633 1F97A 1F626 1F628 1F630 1F625 1F622 1F62D 1F631 1F616 1F623 1F61E 1F613 1F629 1F62B 1F971 1F624 1F621 1F620 "
			+ "1F92C 1F608 1F480 1F4A9 1F921 1F47B 1F47D 1F916 1F44D 1F44E 1F44C 270C 1F91E 1F91F 1F918 1F919 1F44B 1F64F 1F44F 1F64C "
			+ "1F4AA 1F91D 270D 1F440 2764 1F9E1 1F49B 1F49A 1F499 1F49C 1F5A4 1F90D 1F494 1F495 1F496 1F497 1F525 2728 2B50 1F31F "
			+ "1F4AB 1F389 1F38A 1F381 1F3C6 26BD 1F3B5 1F3B8 1F941 1F3A7 1F355 1F354 1F35F 1F37A 1F377 2615 1F382 1F308 2600 1F319 "
			+ "26A1 2744 1F339 1F431 1F436 1F43B 1F98A 1F43C 1F427 1F422 1F680 2708 1F697 1F3E0 1F4A1 1F511 1F512 1F4CE 1F4F7 1F4BB "
			+ "1F4F1 2705 274C 2753 2757 1F4AF";

	EmojiPicker(final Consumer<String> chosen) {
		JPanel grid = new JPanel(new GridLayout(0, COLUMNS, 2, 2));
		grid.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
		for (String hex : CODES.split(" ")) {
			final String emoji = new String(Character.toChars(Integer.parseInt(hex, 16)));
			JButton b = new JButton(emoji);
			b.setFont(ChatStyle.body().deriveFont(Font.PLAIN, 20f));
			b.setFocusable(false);
			b.setBorderPainted(false);
			b.setContentAreaFilled(false);
			b.setMargin(new java.awt.Insets(2, 2, 2, 2));
			b.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
			b.addActionListener(e -> {
				setVisible(false);
				chosen.accept(emoji);
			});
			b.addMouseListener(new java.awt.event.MouseAdapter() {
				@Override
				public void mouseEntered(java.awt.event.MouseEvent e) {
					b.setContentAreaFilled(true);
				}

				@Override
				public void mouseExited(java.awt.event.MouseEvent e) {
					b.setContentAreaFilled(false);
				}
			});
			grid.add(b);
		}
		JScrollPane scroll = new JScrollPane(grid, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.getVerticalScrollBar().setUnitIncrement(24);
		scroll.setPreferredSize(new Dimension(COLUMNS * 40 + 28, 240));
		add((JComponent) scroll);
	}
}
