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

import java.util.function.IntSupplier;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingWorker;

import net.miginfocom.swing.MigLayout;
import screept.gui.chat.ChatFirewall.Answer;
import screept.gui.chat.ChatFirewall.Kind;
import screept.gui.chat.ChatFirewall.Outcome;
import various.common.light.i18n.I18n;
import various.common.light.utility.log.SafeLogger;

/** In the settings of the chat: what the firewall of this PC does with the port, and the buttons to change it */
@SuppressWarnings("serial")
final class FirewallRow extends JPanel {

	private static final SafeLogger logger = new SafeLogger(FirewallRow.class);

	private final IntSupplier port;
	private final JLabel state = new JLabel();
	private final JButton open = ChatParts.button("chat.firewall_open", () -> change(true));
	private final JButton close = ChatParts.button("chat.firewall_close", () -> change(false));
	/** For Linux without a window that asks for the password: to be copied into a terminal */
	private final JTextField command = new JTextField();
	private boolean started;

	/** @param port the one written in the field, below 1 when it is not valid */
	FirewallRow(IntSupplier port) {
		super(new MigLayout("insets 0, hidemode 3", "[][][grow, fill]"));
		this.port = port;
		setOpaque(false);
		command.setEditable(false);
		add(state, "span, growx, wrap");
		add(open);
		add(close, "wrap");
		add(command, "span, growx");
		show("chat.firewall_reading", false, false);
	}

	/** Read when it is on screen: it runs programs of the system */
	@Override
	public void addNotify() {
		super.addNotify();
		if (!started) {
			started = true;
			work(null);
		}
	}

	private void change(boolean toOpen) {
		show("chat.firewall_asking", false, false);
		work(toOpen);
	}

	/** The port in the field was changed */
	void refresh() {
		if (started && port.getAsInt() > 0) {
			work(null);
		}
	}

	private void work(Boolean toOpen) {
		final int wanted = port.getAsInt();
		new SwingWorker<Object[], Void>() {
			@Override
			protected Object[] doInBackground() throws Exception {
				ChatFirewall firewall = ChatFirewall.read();
				Outcome outcome = toOpen == null || wanted < 1 ? null : firewall.change(toOpen, wanted);
				if (outcome == Outcome.DONE) {
					firewall = ChatFirewall.read();
				}
				return new Object[] { firewall, firewall.answer(wanted), outcome };
			}

			@Override
			protected void done() {
				try {
					Object[] result = get();
					show((ChatFirewall) result[0], (Answer) result[1], (Outcome) result[2], toOpen, wanted);
				} catch (Exception e) {
					logger.warn("Firewall not available", e);
					show("chat.firewall_failed", true, true);
				}
			}
		}.execute();
	}

	void show(ChatFirewall firewall, Answer answer, Outcome outcome, Boolean toOpen, int wanted) {
		if (firewall.kind == Kind.UNSUPPORTED) {
			setVisible(false);
			return;
		}
		if (firewall.kind == Kind.NONE) {
			show("chat.firewall_none", false, false);
			return;
		}
		if (!ChatFirewall.canAsk()) {
			show("chat.firewall_command", false, false);
			command.setText(firewall.command(answer != Answer.OPEN, wanted));
			command.setVisible(true);
			return;
		}
		String key = outcome == Outcome.CANCELLED ? "chat.firewall_cancelled" : outcome == Outcome.FAILED ? "chat.firewall_failed"
				: answer == Answer.OPEN ? "chat.firewall_is_open" : answer == Answer.BLOCKED ? "chat.firewall_blocked"
				: answer == Answer.CLOSED ? "chat.firewall_no_rule"
				: outcome == Outcome.DONE ? toOpen ? "chat.firewall_is_open" : "chat.firewall_no_rule" : "chat.firewall_unknown";
		show(key, answer != Answer.OPEN, (answer == Answer.OPEN || answer == Answer.UNKNOWN) && firewall.hasOwnRules());
	}

	private void show(String key, boolean canOpen, boolean canClose) {
		state.setText("<html><body style='width:420px'>" + I18n.fmt(key, String.valueOf(port.getAsInt())) + "</body></html>");
		open.setVisible(canOpen);
		close.setVisible(canClose);
		command.setVisible(false);
		revalidate();
		repaint();
	}

	String stateText() {
		return state.getText();
	}

	boolean canOpen() {
		return open.isVisible();
	}

	boolean canClose() {
		return close.isVisible();
	}
}
