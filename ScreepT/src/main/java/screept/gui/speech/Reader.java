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
package screept.gui.speech;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import multimedia.conversion.speech.SpeechEngine.Clip;

/** Reads the pieces of a text one after the other; while one is heard the next one is prepared, so there is no wait between them */
final class Reader {

	enum State {
		PREPARING, READING, PAUSED, STOPPED
	}

	/** Called from the thread of the reader */
	interface Listener {
		void piece(int index);

		void state(State state);

		void failed(Exception e);
	}

	interface Voice {
		Clip speak(String text) throws Exception;
	}

	/** Where the sound goes: the speakers, or a test */
	interface Output {
		/** Returns when the clip has been heard, or as soon as the signal says to leave it */
		void play(Clip clip, Signal signal) throws Exception;

		void silence(int millis, Signal signal) throws Exception;

		/** @param now false = what is still in the speakers is heard first */
		void close(boolean now);
	}

	/** What the user asked meanwhile */
	interface Signal {
		boolean interrupted();

		boolean paused();
	}

	private final Listener listener;
	private final Output output;
	private final List<String> pieces;
	private volatile Voice voice;
	private volatile int pauseBetween;

	private final Object lock = new Object();
	private final Map<Integer, Future<Clip>> ready = new HashMap<Integer, Future<Clip>>();
	private final ExecutorService preparing = Executors.newSingleThreadExecutor(work -> daemon(work, "speech-prepare"));
	private int current;
	private int jump = -1;
	private boolean paused;
	private boolean stopped;
	private State state;

	private final Signal signal = new Signal() {
		@Override
		public boolean interrupted() {
			synchronized (lock) {
				return stopped || jump >= 0;
			}
		}

		@Override
		public boolean paused() {
			synchronized (lock) {
				return paused;
			}
		}
	};

	Reader(List<String> pieces, int first, Voice voice, int pauseBetween, Output output, Listener listener) {
		this.pieces = pieces;
		this.current = first;
		this.voice = voice;
		this.pauseBetween = pauseBetween;
		this.output = output;
		this.listener = listener;
	}

	private static Thread daemon(Runnable work, String name) {
		Thread thread = new Thread(work, name);
		thread.setDaemon(true);
		return thread;
	}

	void start() {
		daemon(this::run, "speech-read").start();
	}

	private void run() {
		boolean finished = false;
		try {
			while (true) {
				int index;
				synchronized (lock) {
					if (jump >= 0) {
						current = jump;
						jump = -1;
					}
					if (stopped || current >= pieces.size()) {
						finished = !stopped;
						break;
					}
					index = current;
				}
				listener.piece(index);
				Future<Clip> clip = prepare(index);
				if (!clip.isDone()) {
					show(State.PREPARING);
				}
				Clip sound;
				try {
					sound = clip.get();
				} catch (ExecutionException e) {
					if (signal.interrupted()) {
						continue; // the engine was closed, or the voice changed, meanwhile
					}
					throw e.getCause() instanceof Exception ? (Exception) e.getCause() : e;
				} catch (java.util.concurrent.CancellationException e) {
					continue;
				}
				if (signal.interrupted()) {
					continue;
				}
				if (index + 1 < pieces.size()) {
					prepare(index + 1);
				}
				show(signal.paused() ? State.PAUSED : State.READING);
				output.play(sound, signal);
				if (!signal.interrupted() && index + 1 < pieces.size()) {
					output.silence(pauseBetween, signal);
				}
				synchronized (lock) {
					ready.keySet().removeIf(old -> old < index);
					if (jump < 0) {
						current = index + 1;
					}
				}
			}
		} catch (Exception e) {
			boolean wanted;
			synchronized (lock) {
				wanted = stopped;
			}
			if (!wanted) {
				listener.failed(e);
			}
		} finally {
			preparing.shutdownNow();
			output.close(!finished);
			show(State.STOPPED);
		}
	}

	private Future<Clip> prepare(int index) {
		synchronized (lock) {
			return ready.computeIfAbsent(index, i -> {
				Voice now = voice;
				return preparing.submit(() -> now.speak(pieces.get(i)));
			});
		}
	}

	private void show(State now) {
		synchronized (lock) {
			if (state == now) {
				return;
			}
			state = now;
		}
		listener.state(now);
	}

	boolean isPaused() {
		return signal.paused();
	}

	void pause(boolean value) {
		boolean reading;
		synchronized (lock) {
			paused = value;
			reading = state == State.READING || state == State.PAUSED;
		}
		if (reading) {
			show(value ? State.PAUSED : State.READING);
		}
	}

	void skip(int pieceCount) {
		synchronized (lock) {
			int from = jump >= 0 ? jump : current;
			int to = from + pieceCount;
			if (to >= pieces.size()) {
				return;
			}
			jump = Math.max(0, to);
		}
	}

	/** Another voice or speed: the piece being read starts again with it, so that it is heard at once */
	void change(Voice newVoice, int newPause) {
		synchronized (lock) {
			voice = newVoice;
			pauseBetween = newPause;
			for (Future<Clip> old : ready.values()) {
				old.cancel(false);
			}
			ready.clear();
			if (jump < 0) {
				jump = Math.min(current, pieces.size() - 1);
			}
		}
	}

	void stop() {
		synchronized (lock) {
			stopped = true;
		}
	}
}
