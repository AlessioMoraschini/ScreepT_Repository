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

import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.net.InetAddress;
import java.util.function.Supplier;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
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
	private final Address near = new Address("chat.relay_near", "relayNear");
	private final Address far = new Address("chat.relay_far", "relayFar");
	private final Timer look = new Timer(1500, e -> look());
	private final Supplier<String> publicHost;
	private final boolean askRouter;
	private volatile String host;
	private volatile long askedAt;
	private boolean failed;

	/** An address ready to be given to who will use the relay */
	private static final class Address extends JPanel {
		private static final long serialVersionUID = 1L;
		private final JTextField text = new JTextField(20);
		private final JButton[] copy = new JButton[1];

		Address(String label, String name) {
			super(new MigLayout("insets 0", "[90!][grow, fill][]"));
			setOpaque(false);
			text.setEditable(false);
			text.setName(name);
			copy[0] = ChatParts.button("chat.relay_copy", () -> {
				Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text.getText()), null);
				copy[0].setText(I18n.t("chat.invite_copied"));
			});
			add(new JLabel(I18n.t(label)));
			add(text);
			add(copy[0]);
		}

		/** @param address null = not known */
		void show(boolean running, String address) {
			setVisible(running && address != null);
			if (address != null && !address.equals(text.getText())) {
				text.setText(address);
				copy[0].setText(I18n.t("chat.relay_copy"));
			}
		}
	}

	/**
	 * @param publicHost the address of this home on the internet, or null; it may take a while
	 * @param askRouter  the user lets ScreepT open ports on the router (UPnP)
	 */
	RelayRow(Supplier<String> publicHost, boolean askRouter) {
		super(new MigLayout("insets 0, hidemode 3, wrap 1", "[grow, fill]"));
		this.publicHost = publicHost;
		this.askRouter = askRouter;
		setOpaque(false);
		start.setName("relayStart");
		add(start, "growx 0");
		add(near);
		add(far);
		add(state);
		update(false, null);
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
				String outside = outside();
				return RelayWindow.open(I18n.fmt("chat.relay_window", inside(), outside == null ? I18n.fmt("chat.relay_far_unknown", RelayWindow.PORT) : outside, RelayWindow.PORT),
						askRouter ? I18n.t("chat.relay_opened") : null);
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
			private String outside;

			@Override
			protected Boolean doInBackground() {
				boolean running = RelayWindow.isRunning();
				outside = running ? outside() : null;
				return running;
			}

			@Override
			protected void done() {
				try {
					update(get(), outside);
				} catch (Exception e) {
					update(false, null);
				}
			}
		}.execute();
	}

	/** @param outside the address for who is not on this network, null when it is not known */
	void update(boolean running, String outside) {
		start.setVisible(!running);
		near.show(running, inside());
		far.show(running, outside);
		String text = !running ? I18n.t(failed ? "chat.relay_failed" : "chat.relay_note") : I18n.t("chat.relay_running") + "\n"
				+ (outside == null ? I18n.fmt("chat.relay_far_unknown", RelayWindow.PORT) : I18n.fmt("chat.relay_far_note", RelayWindow.PORT));
		state.setText(ChatParts.wrap(text.replace("\n", "<br>"), WIDTH));
	}

	private static String inside() {
		String mine = LinkNet.primaryAddress();
		return (mine.isEmpty() ? InetAddress.getLoopbackAddress().getHostAddress() : mine) + ":" + RelayWindow.PORT;
	}

	/** Asked once, and again every minute while it is not known */
	private String outside() {
		if (host == null && System.currentTimeMillis() - askedAt > 60000) {
			askedAt = System.currentTimeMillis();
			host = publicHost.get();
		}
		return host == null ? null : host + ":" + RelayWindow.PORT;
	}
}
