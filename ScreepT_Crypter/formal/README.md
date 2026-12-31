# SCP2: machine-checked properties

`Scp2.lean` states and proves properties of the design of the SCP2 file format (the Creept of ScreepT). It uses Lean 4 alone, no library.
Checked with Lean 4.37.1 in a couple of seconds:

    lean Scp2.lean

No error, and at the end the axioms each theorem rests on: only the standard ones of Lean (`propext`, `Classical.choice`, `Quot.sound`), never `sorryAx`.

| Theorem | In words |
|---|---|
| `read_write` | what is written is read back |
| `accepted_text_is_original`, `accepted_body_is_original` | an accepted file is the original one: no block cut, swapped, copied or added |
| `released_is_a_true_prefix`, `complete_only_at_the_end` | what comes out before an error is a true beginning of the text, and it is complete only when the end is reached without errors |
| `cascade_inner`, `cascade_outer` | with two layers, one that authenticates is enough |
| `nonce_unique`, `aad_inj` | nonces and associated data never coincide for different blocks, layers or headers |
| `parse_encode`, `encode_inj` | the fields of the header are read back, and different headers have different bytes |
| `two_keys_give_a_collision` | a file accepted with two sets of keys gives a collision of the hash or of the MAC |
| `not_vacuous` | the main hypothesis can be true: the theorems do not speak of nothing |

Assumed, and visible in the statements: without the key nobody makes a new block that opens (what AES-GCM and ChaCha20-Poly1305 are for).

Not covered: confidentiality, the primitives, the strength of passwords, the public key envelopes, the Shuffle layer, the folders, side channels,
and the Java code, which is tied to the model only by its tests.
