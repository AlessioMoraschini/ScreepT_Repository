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
package screept.crypter.link;

import java.io.Closeable;
import java.net.Socket;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

/**
 * Closes a socket that has not finished its first steps in time. The timeout of a socket starts again at every byte: without this,
 * who sends one byte now and then keeps a place for hours.
 */
final class Deadline implements Closeable {

	private static final ScheduledThreadPoolExecutor TIMER = new ScheduledThreadPoolExecutor(1, new ThreadFactory() {
		@Override
		public Thread newThread(Runnable r) {
			Thread t = new Thread(r, "SCPT-Link deadline");
			t.setDaemon(true);
			return t;
		}
	});

	static {
		TIMER.setRemoveOnCancelPolicy(true);
	}

	private final ScheduledFuture<?> closing;

	Deadline(final Socket socket, long millis) {
		closing = TIMER.schedule(new Runnable() {
			@Override
			public void run() {
				LinkListener.closeQuietly(socket);
			}
		}, millis, TimeUnit.MILLISECONDS);
	}

	/** In time: the socket stays open */
	@Override
	public void close() {
		closing.cancel(false);
	}
}
