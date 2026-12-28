# SCPT-Link v1: specification (draft, experimental)

Peer-to-peer text chat for ScreepT. No account, no central server that sees content. Built only from standard parts
(Noise Protocol Framework, ML-KEM-768, X25519, ChaCha20-Poly1305, SHA-256); nothing here is a new primitive.
**Not audited by third parties and not formally verified.** State it plainly in the UI; make no promises of security.

## 1. Goals and non-goals
- Confidentiality and authentication of text messages between two ScreepT identities, also against an attacker who records
  traffic today and has a quantum computer later.
- Works with a direct TCP connection, or through a relay run by any contact with a reachable address (no VPS needed).
- Non-goals now: files, groups, offline delivery through third parties, hiding IP addresses from the contact or the relay
  (optional SOCKS5 proxy only), anonymity against a global observer.

## 2. Identity and fingerprint
- Identity = the existing hybrid key (`scpt2...`, `Identity`). The handshake uses its **X25519 static key** (first 32 bytes
  of the public key). The ML-KEM half of the identity is *not* used for authentication (see 7).
- Fingerprint = `SHA-256("SCPT-Link/fingerprint/v1" || X25519 static public key)`.
- Safety number = 12 groups of 5 digits from `HKDF(sort(fpA, fpB), "SCPT-Link/safety-number/v1")`, equal on both sides;
  compared by voice or in person. This, not the invite channel, is what authenticates a new contact.

## 3. Invite (`scpt-link:1:<base64url>`)
Binary: flags(1: bit0 = inviter behind NAT) | expiry(4, Unix seconds) | fingerprint(32) | secret(32) | hints(count, then
len+UTF-8 `host:port`, max 8) | checksum(4, SHA-256 of label+body). Short enough for a QR code; the 1.2 KB key travels
in the handshake and is checked against the fingerprint.
- The secret is random, single use, with an expiry. It is the PSK of the first handshake.
- The channel that carries the invite (Telegram, WhatsApp...) is **not secret**: whoever reads it before the invitee can use it
  once. Mitigations: expiry, single use, and the safety number comparison afterwards.
- Behind NAT: the invite says so and lists relays instead of an address. Either the other side answers with an invite
  of their own (they are reachable), or both connect out to the same relay.

## 4. Handshake
Noise revision 34 with the hybrid forward secrecy extension (draft "hfs": tokens `e1`, `ekem1`), suite
`25519+MLKEM768_ChaChaPoly_SHA256`. Prologue `"SCPT-Link/1"`.

First contact (`Noise_XXpsk0+hfs_...`), PSK = invite secret:
```
-> psk, e, e1
<- e, ee, ekem1, s, es
-> s, se
```
Known contact (`Noise_IKpsk0+hfs_...`), PSK = continuity key of the previous session; responder's static key known:
```
<- s                                  (pre-message)
-> psk, e, es, e1, s, ss
<- e, ee, ekem1, se
```
- `psk0` mixes the PSK before anything is sent, so `e1` (the ML-KEM key) is already encrypted: the first message is
  indistinguishable from random bytes except the 32 byte `e`.
- The listener tries each candidate PSK (invites and contacts) on the first message (hashing only) and **closes without a
  byte** if none fits: scanners learn nothing. Handshake timeout 15 s, at most 16 handshakes in parallel.
- The invitee checks, after message 2 and **before sending message 3** (its own key), that the received static key has the
  fingerprint written in the invite; otherwise the link is dead and never writes again. Without this check anyone who read the
  invite could answer first. The inviter cannot check the invitee (it does not know them): it shows the safety number and
  asks to accept the contact.
- An IK responder checks that the static key received is the one stored for that PSK.
- Continuity key = `HKDF(chaining key, "SCPT-Link/continuity/v1")`, taken from the chaining key (it holds every DH and KEM
  secret and the PSK), **not** from the handshake hash: the hash is built from public data and a PSK-derived value, so
  whoever knows the invite and recorded the session could compute it. The responder sends a READY frame first; both
  sides replace the stored PSK only when the session is confirmed (initiator: on receiving READY). If it is lost, a new invite
  is needed.
- Authentication: the first session is authenticated by the invite secret plus the classical X25519 keys (a quantum computer
  plus a leaked invite could impersonate). From the second session the PSK is the continuity key, which depends on the
  ML-KEM secret of the previous session and was never sent, so it holds against a quantum attacker who recorded everything.
  A leaked invite is the weak point of the first contact (section 3).

## 5. Transport
- Handshake and frames travel as `length(2, big endian) | data`. Handshake messages up to 65535 bytes.
- Frame plaintext: `type(1) | length(2) | data | zero padding` to 256, 512, ... 16384 bytes, then ChaCha20-Poly1305 with the
  Noise counter nonce. Types: TEXT 1, PING 2, CLOSE 3, READY 4. Max data 16381 bytes (split longer text in the app).
- Each direction rekeys (Noise REKEY, one way) after every 1000 frames: forward secrecy inside a session. A new connection
  always does a new hybrid handshake (fresh X25519 and ML-KEM keys). No in-session post-quantum ratchet (sessions are short).
- Idle timeout 90 s; the app sends PING every 30 s.

## 6. Relay
`SCR1 | token(32)`; token = `SHA-256("SCPT-Link/rendezvous/v1" || invite secret)`. The relay pairs two connections with the same
token (wait 120 s, 256 waiting, 128 pairs; 64 connections and 240 new ones a minute for each address) and copies bytes; the end-to-end handshake runs through it. It sees both addresses,
the token and the volume, never the content. Anyone who knows a token can occupy its slot (denial of service); they cannot
open the chat without the PSK. Any contact with a reachable address can run one; the app can also be pointed at a manual `host:port`.

## 6b. Letters: texts for who is away (optional, through the SCPT Link Server)
- Frame types: MAILBOX 17 (a random 32-byte secret, made by the receiver for this contact and given inside the session; it changes with the sessions),
  NOTE 18 (`id(16) | time(8) | UTF-8 text`), RECEIVED 19 (ids). Capability `CAP_LETTERS = 2` in the second byte of the capabilities.
- `box = SHA-256("SCPT-Link/letter-box/v1|" || secret)`, `key = SHA-256("SCPT-Link/letter-key/v1|" || secret)`; the server is told `SHA-256(box)` by who writes.
- Letter: `kind(1) | time(8) | length(4) | content | zero padding` to 256 ... 32768 bytes, sealed with ChaCha20-Poly1305 under `key` and a random nonce.
  Kinds: TEXTS 1, RECEIVED 2, KNOCK 3 ("I am here: call me").
- A text keeps its id on the line and in letters, so it is shown once. It leaves the queue of the sender only when its id comes back in RECEIVED, which is
  sent after the receiver has it on its disk. A crash at the wrong moment can repeat a text, not lose it.
- Limits: a letter has no forward secrecy of its own until the secret changes: who steals the secret from a device can read the letters still at the server
  made with it. The server sees who leaves a letter, for which box, when, and the padded size.

## 7. Known limits (declare them in the UI)
- Authentication of the *static keys* is classical (X25519); post-quantum authentication comes from the PSK. A static ML-KEM
  authentication (PQNoise style) is not used: it would go beyond citable pieces.
- Hybrid tokens `e1`/`ekem1` follow the draft; there are **no official test vectors** for them. The classical core is checked
  against the cacophony and snow vectors (XX, IK, XXpsk3, IKpsk2, XXpsk0+psk1+psk2+psk3, IKpsk0+psk2); the hybrid part by
  round-trip and tamper tests only.
- `e1` sits after the first DH of the message as the draft says (`IKhfs: -> e, es, e1, s, ss`); the PSK already encrypts it.
- App rules (implemented in `LinkSessionManager`): an invite is consumed atomically when its handshake completes (a second connection with the same secret is closed); the responder stores the new continuity key and keeps the one that opened the session as second candidate, then sends READY first; the initiator stores the new key only on READY; any decryption error closes the link; a TCP close without CLOSE is "connection lost"; PING every 30 s; a new connection of a contact replaces the old one. The inviter sees the safety number and accepts or rejects (rejecting burns the invite). Known contacts behind NAT meet at a relay with token `SHA-256(label || continuity key)` (changes every session); the smaller fingerprint is the initiator. Proven on loopback: relay for first contact and for known contacts, SOCKS5 (a minimal proxy in the test).
- Local state (contacts, continuity keys) is one file sealed with ChaCha20-Poly1305 under `HKDF(private key, "SCPT-Link/store/v1")`, never in the app folder. The conversation is kept in memory only. Chat text is drawn as plain text with bold/italic/code styles, never as HTML.
- IP addresses are visible to the contact and to a relay; metadata (who, when, how much) is visible to relays and the network.
- NATs that block inbound connections need a relay; if neither side is reachable and no relay exists, no connection.
- Offline delivery: section 6b for texts, when both allow the server; otherwise a local queue until the contact is online. Files and groups are not left at the server.
- No formal model (ProVerif/Tamarin) yet: **not done**. No third-party audit.
- The identity's X25519 key is also used to wrap files (Crypter); domain separation comes from the different labels and the
  prologue, but a dedicated link key would be cleaner.

## 7b. Reachability (F3/F4)
- Optional UPnP (`LinkUpnp`, off by default): SSDP discovery, then `AddPortMapping` (TCP, lease 1 h, renewed every 30 min, `DeletePortMapping` on close) and `GetExternalIPAddress` for the public IPv4 (ignored when private or CGNAT). Control URL must be on the router's own host; XML parsed with DTDs off. Tested against a fake router on loopback only; the multicast discovery and real routers are **not tested**.
- IPv6: global addresses of the PC are written into invites automatically. No reachability probe (it would need an outside service).
- `scpt crypt relay [--port N] [--bind ADDR]` runs a relay (default 47651). Relay tokens: invite secret (first contact) or continuity key (known contact, changes every session); no hourly rotation, not needed.

## 8. Code
`screept.crypter.engine`: `Noise` (core, package-private), `SecureLink` (public facade). `screept.crypter.link`: `LinkInvite`,
`LinkConnection`, `LinkListener`, `LinkDialer`, `LinkRelay`. Tests: `NoiseVectorsTest`, `SecureLinkTest`, `LinkLoopbackTest`
(loopback 127.0.0.1 only).
