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
package maingUI;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Insets;

import javax.swing.JComponent;
import javax.swing.JMenu;
import javax.swing.JMenuBar;

/**
 * Menu bar that keeps the icons on the right visible in a narrow window: the optional details are hidden when they do
 * not fit (and come back as soon as they do), then the menu names are shortened.
 */
public class ResponsiveMenuBar extends JMenuBar {

	private static final long serialVersionUID = 1L;

	private JComponent[] optional = {};
	private Component filler;

	/**
	 * @param filler component that takes the free space between the menus and the right side
	 * @param details hidden when there is no room, the first one is the last to go
	 */
	public void setOptional(Component filler, JComponent... details) {
		this.filler = filler;
		this.optional = details;
	}

	@Override
	public void doLayout() {
		Insets insets = getInsets();
		int available = getWidth() - insets.left - insets.right;
		int free = available;
		for (Component c : getComponents()) {
			if (c.isVisible() && c != filler && !isOptional(c)) {
				free -= c.getPreferredSize().width;
			}
		}
		for (JComponent detail : optional) {
			boolean fits = detail.getPreferredSize().width <= free;
			free -= fits ? detail.getPreferredSize().width : 0;
			if (detail.isVisible() != fits) {
				detail.setVisible(fits);
			}
		}
		super.doLayout();
		shortenMenus(insets, available);
	}

	/** The hidden details still count: where the bar is as wide as it asks (title bar), they can come back */
	@Override
	public Dimension getPreferredSize() {
		Dimension size = super.getPreferredSize();
		for (JComponent detail : optional) {
			if (!detail.isVisible()) {
				size.width += detail.getPreferredSize().width;
			}
		}
		return size;
	}

	@Override
	public Dimension getMinimumSize() {
		return new Dimension(0, super.getMinimumSize().height);
	}

	private void shortenMenus(Insets insets, int available) {
		int used = 0;
		int menus = 0;
		for (Component c : getComponents()) {
			if (c.isVisible() && c != filler) {
				used += c.getPreferredSize().width;
				menus += c instanceof JMenu ? c.getPreferredSize().width : 0;
			}
		}
		int over = used - available;
		if (over <= 0 || menus == 0) {
			return;
		}
		int x = insets.left;
		for (Component c : getComponents()) {
			if (!c.isVisible()) {
				continue;
			}
			int width = c == filler ? 0 : c.getPreferredSize().width;
			if (c instanceof JMenu) {
				width = Math.max(0, width - (int) Math.ceil((double) over * width / menus));
			}
			c.setBounds(x, c.getY(), width, c.getHeight());
			x += width;
		}
	}

	private boolean isOptional(Component c) {
		for (JComponent detail : optional) {
			if (detail == c) {
				return true;
			}
		}
		return false;
	}
}
