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
package screept.crypter.link.server;

import java.io.IOException;

/** The server answered with an error: HTTP status and the protocol's error code (e.g. {@code username_taken}) */
public final class ServerException extends IOException {

	private static final long serialVersionUID = 1L;

	private final int status;
	private final String code;

	public ServerException(int status, String code, String message) {
		super(message == null || message.isEmpty() ? code : message);
		this.status = status;
		this.code = code == null ? "" : code;
	}

	public int status() {
		return status;
	}

	/** Protocol error code, empty when the answer was not a protocol answer (a firewall page, a 502...) */
	public String code() {
		return code;
	}
}
