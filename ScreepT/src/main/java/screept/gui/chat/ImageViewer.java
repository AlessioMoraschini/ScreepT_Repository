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

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;

import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.KeyStroke;

import various.common.light.i18n.I18n;

/** A picture of the chat at the size of the screen: wheel to zoom, drag to move, double click for 100%, Esc or the cross to close. */
final class ImageViewer extends JDialog {

	private static final long serialVersionUID = 1L;
	private static final int BAR = 44;

	private final transient BufferedImage image;
	private final String title;
	private final Runnable save;
	private double zoom;
	private double offsetX;
	private double offsetY;
	private boolean fitted = true;

	private ImageViewer(Window owner, String title, BufferedImage image, Runnable save) {
		super(owner);
		this.image = image;
		this.title = title;
		this.save = save;
		setUndecorated(true);
		setModalityType(ModalityType.MODELESS);
		GraphicsConfiguration gc = owner != null ? owner.getGraphicsConfiguration() : getGraphicsConfiguration();
		Rectangle screen = gc.getBounds();
		Insets in = Toolkit.getDefaultToolkit().getScreenInsets(gc);
		setBounds(screen.x + in.left, screen.y + in.top, screen.width - in.left - in.right, screen.height - in.top - in.bottom);
		setContentPane(new Canvas());
		getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
	}

	static void show(Window owner, String title, BufferedImage image, Runnable save) {
		ImageViewer v = new ImageViewer(owner, title, image, save);
		v.setVisible(true);
		v.toFront();
	}

	private final class Canvas extends JComponent {
		private static final long serialVersionUID = 1L;
		private int lastX;
		private int lastY;

		Canvas() {
			setBackground(new Color(8, 9, 11));
			MouseAdapter mouse = new MouseAdapter() {
				@Override
				public void mousePressed(MouseEvent e) {
					lastX = e.getX();
					lastY = e.getY();
				}

				@Override
				public void mouseClicked(MouseEvent e) {
					if (e.getClickCount() == 1 && e.getButton() == MouseEvent.BUTTON1) {
						if (e.getY() < BAR && e.getX() > getWidth() - BAR) {
							dispose();
						} else if (e.getY() < BAR && e.getX() > getWidth() - 2 * BAR && save != null) {
							save.run();
						} else if (!imageBounds().contains(e.getPoint()) && e.getY() >= BAR) {
							dispose();
						}
					} else if (e.getClickCount() == 2) {
						fitted = false;
						zoom = zoom == 1.0 ? fitZoom() : 1.0;
						offsetX = 0;
						offsetY = 0;
						repaint();
					}
				}

				@Override
				public void mouseDragged(MouseEvent e) {
					offsetX += e.getX() - lastX;
					offsetY += e.getY() - lastY;
					lastX = e.getX();
					lastY = e.getY();
					fitted = false;
					repaint();
				}

				@Override
				public void mouseWheelMoved(MouseWheelEvent e) {
					double before = currentZoom();
					double now = Math.max(0.05, Math.min(16.0, before * Math.pow(1.15, -e.getPreciseWheelRotation())));
					zoom = now;
					fitted = false;
					repaint();
				}
			};
			addMouseListener(mouse);
			addMouseMotionListener(mouse);
			addMouseWheelListener(mouse);
			setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
		}

		private double fitZoom() {
			return Math.min(1.0, Math.min((getWidth() - 40.0) / image.getWidth(), (getHeight() - BAR - 20.0) / image.getHeight()));
		}

		private double currentZoom() {
			if (fitted) {
				zoom = fitZoom();
			}
			return zoom;
		}

		private Rectangle imageBounds() {
			double z = currentZoom();
			int w = (int) Math.round(image.getWidth() * z);
			int h = (int) Math.round(image.getHeight() * z);
			return new Rectangle((int) Math.round((getWidth() - w) / 2.0 + offsetX), (int) Math.round(BAR / 2.0 + (getHeight() - h) / 2.0 + offsetY), w, h);
		}

		@Override
		protected void paintComponent(Graphics g) {
			Graphics2D g2 = (Graphics2D) g.create();
			ChatStyle.quality(g2);
			g2.setColor(getBackground());
			g2.fillRect(0, 0, getWidth(), getHeight());
			Rectangle r = imageBounds();
			g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, currentZoom() < 1 ? RenderingHints.VALUE_INTERPOLATION_BILINEAR : RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
			g2.drawImage(image, r.x, r.y, r.width, r.height, null);
			g2.setColor(new Color(0, 0, 0, 150));
			g2.fillRect(0, 0, getWidth(), BAR);
			g2.setColor(Color.WHITE);
			g2.setFont(ChatStyle.body().deriveFont(Font.BOLD));
			g2.drawString(title + "   " + image.getWidth() + " x " + image.getHeight() + "   " + Math.round(currentZoom() * 100) + "%", 16, BAR / 2 + 5);
			ChatStyle.glyph(g2, ChatStyle.Glyph.CLOSE, getWidth() - BAR + 10, 10, BAR - 20, Color.WHITE);
			if (save != null) {
				ChatStyle.glyph(g2, ChatStyle.Glyph.SAVE, getWidth() - 2 * BAR + 10, 10, BAR - 20, Color.WHITE);
				setToolTipText(I18n.t("chat.menu_save_image"));
			}
			g2.dispose();
		}

		@Override
		public Dimension getPreferredSize() {
			return new Dimension(800, 600);
		}
	}
}
