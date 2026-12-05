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
package gui.texteditor.commons.dialogs;

import java.awt.GraphicsConfiguration;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.ComponentListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.beans.PropertyChangeListener;

import javax.swing.JDialog;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.ui.FlatRootPaneUI;
import com.formdev.flatlaf.ui.FlatTitlePane;

/**
 * Maximize button for a dialog whose title bar is drawn by FlatLaf ({@link DialogOpacity#makeCapable}): FlatLaf shows it only on frames.
 * Maximized, the dialog fills the usable area of its screen (taskbar excluded); restore, double click on the title or a move/resize
 * by hand give back the normal window. Without the FlatLaf title bar it does nothing.
 */
public final class DialogMaximize {

	private static final String ENABLED = "screept.dialogMaximizable";
	private static final String UI_LISTENER = "screept.dialogMaximizableUiListener";

	private DialogMaximize() {
	}

	/** Shows or hides the maximize button; hiding it while the dialog is maximized restores the dialog first */
	public static void setEnabled(JDialog dialog, boolean enabled) {
		JRootPane root = dialog.getRootPane();
		root.putClientProperty(ENABLED, enabled);
		install(root);
		TitlePane pane = titlePane(root);
		if (pane != null) {
			if (!enabled) {
				pane.restore();
			}
			pane.updateVisibility();
		}
	}

	public static boolean isMaximized(JDialog dialog) {
		TitlePane pane = titlePane(dialog.getRootPane());
		return pane != null && pane.maximized;
	}

	/** Maximizes or restores, as the button does (only when enabled) */
	public static void toggle(JDialog dialog) {
		TitlePane pane = titlePane(dialog.getRootPane());
		if (pane != null) {
			pane.toggle();
		}
	}

	private static void install(JRootPane root) {
		if (root.getClientProperty(UI_LISTENER) == null) {
			// a change of Look and Feel puts back the plain FlatLaf title bar: install this one again
			PropertyChangeListener listener = e -> {
				if (!(e.getNewValue() instanceof RootPaneUI)) {
					SwingUtilities.invokeLater(() -> {
						install(root);
						TitlePane pane = titlePane(root);
						if (pane != null) {
							pane.updateVisibility();
						}
					});
				}
			};
			root.putClientProperty(UI_LISTENER, listener);
			root.addPropertyChangeListener("UI", listener);
		}
		if (root.getUI() instanceof FlatRootPaneUI && !(root.getUI() instanceof RootPaneUI)) {
			root.setUI(new RootPaneUI());
		}
	}

	private static TitlePane titlePane(JRootPane root) {
		return root.getUI() instanceof RootPaneUI ? ((RootPaneUI) root.getUI()).pane() : null;
	}

	private static final class RootPaneUI extends FlatRootPaneUI {

		@Override
		protected FlatTitlePane createTitlePane() {
			return new TitlePane(rootPane);
		}

		TitlePane pane() {
			return titlePane instanceof TitlePane ? (TitlePane) titlePane : null;
		}
	}

	private static final class TitlePane extends FlatTitlePane {

		boolean maximized;
		private Rectangle normalBounds;
		private Rectangle fullBounds;
		private Window owner;
		/** A move or a resize by hand of the maximized window makes it a normal window again */
		private final ComponentListener boundsListener = new ComponentAdapter() {
			@Override
			public void componentResized(ComponentEvent e) {
				boundsChanged();
			}

			@Override
			public void componentMoved(ComponentEvent e) {
				boundsChanged();
			}
		};

		TitlePane(JRootPane root) {
			super(root);
			addMouseListener(new MouseAdapter() {
				@Override
				public void mouseClicked(MouseEvent e) {
					if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)
							&& SwingUtilities.getDeepestComponentAt(TitlePane.this, e.getX(), e.getY()) != iconLabel) {
						toggle();
					}
				}
			});
		}

		/** FlatLaf puts maximize and restore in the bar only for frames: here they go before close */
		@Override
		protected void createButtons() {
			super.createButtons();
			if (maximizeButton.getParent() == null) {
				buttonPanel.add(maximizeButton, 0);
				buttonPanel.add(restoreButton, 1);
			}
		}

		private boolean enabled() {
			return rootPane != null && Boolean.TRUE.equals(rootPane.getClientProperty(ENABLED)) && window instanceof JDialog
					&& ((JDialog) window).isResizable();
		}

		void toggle() {
			if (maximized) {
				restore();
			} else {
				maximize();
			}
		}

		@Override
		protected void updateVisibility() {
			super.updateVisibility();
			if (maximizeButton != null && restoreButton != null) {
				boolean on = enabled();
				maximizeButton.setVisible(on && !maximized);
				restoreButton.setVisible(on && maximized);
			}
		}

		@Override
		protected boolean isWindowMaximized() {
			return maximized;
		}

		@Override
		protected void maximize() {
			if (maximized || !enabled()) {
				return;
			}
			GraphicsConfiguration gc = window.getGraphicsConfiguration();
			Rectangle screen = gc.getBounds();
			Insets insets = window.getToolkit().getScreenInsets(gc);
			normalBounds = window.getBounds();
			fullBounds = new Rectangle(screen.x + insets.left, screen.y + insets.top, screen.width - insets.left - insets.right,
					screen.height - insets.top - insets.bottom);
			maximized = true;
			window.setBounds(fullBounds);
			window.validate();
			updateVisibility();
		}

		@Override
		protected void restore() {
			if (!maximized) {
				return;
			}
			maximized = false;
			if (window != null && normalBounds != null) {
				window.setBounds(normalBounds);
				window.validate();
			}
			updateVisibility();
		}

		private void boundsChanged() {
			if (maximized && window != null && !window.getBounds().equals(fullBounds)) {
				maximized = false;
				updateVisibility();
			}
		}

		@Override
		public void addNotify() {
			super.addNotify();
			if (owner != window) {
				if (owner != null) {
					owner.removeComponentListener(boundsListener);
				}
				owner = window;
				if (owner != null) {
					owner.addComponentListener(boundsListener);
				}
			}
			updateVisibility();
		}

		@Override
		public void removeNotify() {
			if (owner != null) {
				owner.removeComponentListener(boundsListener);
				owner = null;
			}
			super.removeNotify();
		}
	}
}
