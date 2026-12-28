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

import java.net.InetAddress;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingWorker;
import javax.swing.Timer;

import net.miginfocom.swing.MigLayout;
import screept.crypter.link.LinkNet;
import various.common.light.i18n.I18n;

/** In the settings of the chat: starts a relay on this PC, in a terminal of its own, and says when there is one */
final class RelayRow extends JPanel {

	private static final long serialVersionUID = 1L;
	private static final int WIDTH = 420;

	private final JButton start = ChatParts.button("chat.relay_start", this::startRelay);
	private final JLabel state = ChatParts.hint("", WIDTH);
	private final Timer look = new Timer(1500, e -> look());
	private boolean failed;

	RelayRow() {
		super(new MigLayout("insets 0, hidemode 3, wrap 1", "[grow, fill]"));
		setOpaque(false);
		start.setName("relayStart");
		add(start, "growx 0");
		add(state);
		update(false);
	}

	/** Only while it is on screen */
	@Override
	public void addNotify() {
		super.addNotify();
		look();
		look.start();
	}

	@Override
	public void removeNotify() {
		look.stop();
		super.removeNotify();
	}

	private void startRelay() {
		start.setEnabled(false); // a second click would only open a window that closes at once
		new SwingWorker<Boolean, Void>() {
			@Override
			protected Boolean doInBackground() {
				return RelayWindow.open(I18n.fmt("chat.relay_window", RelayWindow.PORT, address()));
			}

			@Override
			protected void done() {
				try {
					failed = !get();
				} catch (Exception e) {
					failed = true;
				}
				final Timer again = new Timer(4000, e -> start.setEnabled(true)); // the time to start
				again.setRepeats(false);
				again.start();
			}
		}.execute();
	}

	private void look() {
		new SwingWorker<Boolean, Void>() {
			@Override
			protected Boolean doInBackground() {
				return RelayWindow.isRunning();
			}

			@Override
			protected void done() {
				try {
					update(get());
				} catch (Exception e) {
					update(false);
				}
			}
		}.execute();
	}

	void update(boolean running) {
		start.setVisible(!running);
		String text = running ? I18n.fmt("chat.relay_running", RelayWindow.PORT, address()) : I18n.t(failed ? "chat.relay_failed" : "chat.relay_note");
		state.setText(ChatParts.wrap(text, WIDTH));
	}

	private static String address() {
		String mine = LinkNet.primaryAddress();
		return (mine.isEmpty() ? InetAddress.getLoopbackAddress().getHostAddress() : mine) + ":" + RelayWindow.PORT;
	}
}
